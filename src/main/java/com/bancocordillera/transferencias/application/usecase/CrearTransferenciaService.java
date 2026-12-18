package com.bancocordillera.transferencias.application.usecase;

import com.bancocordillera.transferencias.application.port.in.CrearTransferenciaUseCase;
import com.bancocordillera.transferencias.application.port.out.AcumuladoMensualPort;
import com.bancocordillera.transferencias.application.port.out.CuentaPort;
import com.bancocordillera.transferencias.application.port.out.IdempotencyPort;
import com.bancocordillera.transferencias.application.port.out.MovimientoPort;
import com.bancocordillera.transferencias.application.port.out.SciOutboxPort;
import com.bancocordillera.transferencias.application.port.out.TransferenciaPort;
import com.bancocordillera.transferencias.application.usecase.command.CrearTransferenciaCommand;
import com.bancocordillera.transferencias.application.usecase.result.TransferenciaResultado;
import com.bancocordillera.transferencias.domain.exception.BusinessErrorCode;
import com.bancocordillera.transferencias.domain.exception.BusinessException;
import com.bancocordillera.transferencias.domain.model.Cuenta;
import com.bancocordillera.transferencias.domain.model.CuentaEstado;
import com.bancocordillera.transferencias.domain.model.Movimiento;
import com.bancocordillera.transferencias.domain.model.MovimientoTipo;
import com.bancocordillera.transferencias.domain.model.Transferencia;
import com.bancocordillera.transferencias.domain.model.TransferenciaEstado;
import com.bancocordillera.transferencias.domain.service.GmfCalculator;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Mono;

@Service
public class CrearTransferenciaService implements CrearTransferenciaUseCase {

    private static final String BANCO_INTERNO = "001";
    private final CuentaPort cuentaPort;
    private final TransferenciaPort transferenciaPort;
    private final MovimientoPort movimientoPort;
    private final AcumuladoMensualPort acumuladoMensualPort;
    private final IdempotencyPort idempotencyPort;
    private final SciOutboxPort sciOutboxPort;
    private final TransactionalOperator transactionalOperator;
    private final GmfCalculator gmfCalculator;

    public CrearTransferenciaService(
        CuentaPort cuentaPort,
        TransferenciaPort transferenciaPort,
        MovimientoPort movimientoPort,
        AcumuladoMensualPort acumuladoMensualPort,
        IdempotencyPort idempotencyPort,
        SciOutboxPort sciOutboxPort,
        TransactionalOperator transactionalOperator
    ) {
        this.cuentaPort = cuentaPort;
        this.transferenciaPort = transferenciaPort;
        this.movimientoPort = movimientoPort;
        this.acumuladoMensualPort = acumuladoMensualPort;
        this.idempotencyPort = idempotencyPort;
        this.sciOutboxPort = sciOutboxPort;
        this.transactionalOperator = transactionalOperator;
        this.gmfCalculator = new GmfCalculator();
    }

    @Override
    public Mono<TransferenciaResultado> ejecutar(CrearTransferenciaCommand command) {
        if (command.documentoSolicitante() == null || command.documentoSolicitante().isBlank()) {
            return Mono.error(new BusinessException(BusinessErrorCode.OPERACION_NO_AUTORIZADA, "No autorizado"));
        }
        String hash = calcularHashCanonico(command);
        return idempotencyPort.buscar(command.idempotencyKey())
            .flatMap(actual -> resolverIdempotenciaExistente(actual, hash))
            .switchIfEmpty(intentarCrearYProcesar(command, hash));
    }

    private Mono<TransferenciaResultado> intentarCrearYProcesar(CrearTransferenciaCommand command, String hash) {
        OffsetDateTime now = OffsetDateTime.now();
        return idempotencyPort.crear(command.idempotencyKey(), hash, now)
            .flatMap(creado -> {
                if (!creado) {
                    return idempotencyPort.buscar(command.idempotencyKey())
                        .switchIfEmpty(Mono.error(new BusinessException(BusinessErrorCode.ERROR_INFRAESTRUCTURA, "Fallo en idempotencia")))
                        .flatMap(existing -> resolverIdempotenciaExistente(existing, hash));
                }
                return procesarTransferencia(command)
                    .flatMap(resultado -> idempotencyPort.guardarResultado(
                            command.idempotencyKey(),
                            resultado.id(),
                            resultado.estado().name(),
                            resultado.statusHttp(),
                            serializarResultado(resultado),
                            OffsetDateTime.now()
                        )
                        .thenReturn(resultado)
                    );
            });
    }

    private Mono<TransferenciaResultado> resolverIdempotenciaExistente(IdempotencyPort.IdempotencyRecord actual, String hash) {
        if (!actual.hashSolicitud().equals(hash)) {
            return Mono.error(new BusinessException(BusinessErrorCode.IDEMPOTENCY_CONFLICT, "Misma llave con cuerpo diferente"));
        }
        if (actual.transferenciaId() == null) {
            return Mono.just(new TransferenciaResultado(null, TransferenciaEstado.EN_PROCESO, null, null, OffsetDateTime.now(), null, null, 202));
        }
        return transferenciaPort.buscarPorId(actual.transferenciaId())
            .switchIfEmpty(Mono.error(new BusinessException(BusinessErrorCode.TRANSFERENCIA_NO_EXISTE, "Transferencia no encontrada")))
            .map(this::mapearResultadoPorEstado);
    }

    private Mono<TransferenciaResultado> procesarTransferencia(CrearTransferenciaCommand command) {
        YearMonth periodo = YearMonth.now();
        Mono<Cuenta> origenMono = cuentaPort.buscarPorNumero(command.cuentaOrigen())
            .switchIfEmpty(Mono.error(new BusinessException(BusinessErrorCode.CUENTA_NO_EXISTE, "La cuenta origen no existe")));
        Mono<Cuenta> destinoMono = command.bancoDestino().equals(BANCO_INTERNO)
            ? cuentaPort.buscarPorNumero(command.cuentaDestino())
                .switchIfEmpty(Mono.error(new BusinessException(BusinessErrorCode.CUENTA_NO_EXISTE, "La cuenta destino no existe")))
            : Mono.just(new Cuenta(command.cuentaDestino(), command.documentoTitularDestino(), "EXTERNA", 0L, false, CuentaEstado.ACTIVA));

        return Mono.zip(origenMono, destinoMono)
            .flatMap(tuple -> {
                Cuenta origen = tuple.getT1();
                Cuenta destino = tuple.getT2();
                if (!origen.documentoTitular().equals(command.documentoSolicitante())) {
                    return Mono.error(new BusinessException(BusinessErrorCode.OPERACION_NO_AUTORIZADA, "No autorizado"));
                }
                validarCuentaActiva(origen, "origen");
                validarCuentaActiva(destino, "destino");
                return acumuladoMensualPort.obtenerDebitos(origen.numero(), periodo.toString())
                    .defaultIfEmpty(0L)
                    .flatMap(acumulado -> construirYAplicar(command, origen, destino, acumulado, periodo.toString()));
            });
    }

    private Mono<TransferenciaResultado> construirYAplicar(
        CrearTransferenciaCommand command,
        Cuenta origen,
        Cuenta destino,
        long acumulado,
        String periodo
    ) {
        long gmf = gmfCalculator.calcular(command.valor(), origen.exentaGmf(), acumulado);
        long totalDebito = command.valor() + gmf;
        UUID transferenciaId = UUID.randomUUID();
        OffsetDateTime fecha = OffsetDateTime.now();
        String referenciaSci = construirReferencia(transferenciaId);
        TransferenciaEstado estadoInicial = command.bancoDestino().equals(BANCO_INTERNO) ? TransferenciaEstado.COMPLETADA : TransferenciaEstado.EN_PROCESO;
        Transferencia transferencia = new Transferencia(
            transferenciaId,
            command.cuentaOrigen(),
            command.cuentaDestino(),
            command.bancoDestino(),
            command.documentoTitularDestino(),
            command.valor(),
            gmf,
            estadoInicial,
            fecha,
            command.bancoDestino().equals(BANCO_INTERNO) ? null : referenciaSci
        );

        Mono<Void> flujo = cuentaPort.debitarSiSaldoSuficiente(origen.numero(), totalDebito)
            .flatMap(debito -> debito
                ? Mono.empty()
                : Mono.error(new BusinessException(BusinessErrorCode.FONDOS_INSUFICIENTES, "La cuenta no tiene fondos suficientes"))
            )
            .then(transferenciaPort.guardar(transferencia).then())
            .then(movimientoPort.guardar(new Movimiento(UUID.randomUUID(), origen.numero(), MovimientoTipo.DEBITO, "TRANSFERENCIA", command.valor(), fecha)))
            .then(gmf > 0
                ? movimientoPort.guardar(new Movimiento(UUID.randomUUID(), origen.numero(), MovimientoTipo.DEBITO, "GMF", gmf, fecha))
                : Mono.empty()
            )
            .then(acumuladoMensualPort.incrementarDebitos(origen.numero(), periodo, command.valor()))
            .then(command.bancoDestino().equals(BANCO_INTERNO)
                ? cuentaPort.acreditar(destino.numero(), command.valor())
                    .flatMap(credito -> credito
                        ? movimientoPort.guardar(new Movimiento(UUID.randomUUID(), destino.numero(), MovimientoTipo.CREDITO, "TRANSFERENCIA_RECIBIDA", command.valor(), fecha))
                        : Mono.error(new BusinessException(BusinessErrorCode.CUENTA_NO_EXISTE, "No fue posible acreditar cuenta destino"))
                    )
                : sciOutboxPort.crearPendiente(new SciOutboxPort.SciOutboxItem(
                    UUID.randomUUID(),
                    transferencia.id(),
                    referenciaSci,
                    transferencia.cuentaOrigen(),
                    transferencia.bancoDestino(),
                    transferencia.cuentaDestino(),
                    transferencia.documentoTitularDestino(),
                    transferencia.valor(),
                    "PENDIENTE",
                    0
                ))
            );

        return transactionalOperator.transactional(flujo)
            .thenReturn(mapearResultadoPorEstado(transferencia));
    }

    private TransferenciaResultado mapearResultadoPorEstado(Transferencia transferencia) {
        int status = transferencia.estado() == TransferenciaEstado.EN_PROCESO ? 202 : 201;
        return new TransferenciaResultado(
            transferencia.id(),
            transferencia.estado(),
            transferencia.valor(),
            transferencia.gmf(),
            transferencia.fecha(),
            enmascararCuenta(transferencia.cuentaOrigen()),
            enmascararCuenta(transferencia.cuentaDestino()),
            status
        );
    }

    private String serializarResultado(TransferenciaResultado resultado) {
        return resultado.id() + "|" + resultado.estado() + "|" + resultado.valor() + "|" + resultado.gmf() + "|" + resultado.fecha();
    }

    private String calcularHashCanonico(CrearTransferenciaCommand command) {
        String canonical = command.cuentaOrigen() + "|" + command.cuentaDestino() + "|" + command.bancoDestino() + "|" + command.documentoTitularDestino() + "|" + command.valor() + "|" + command.descripcion();
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new BusinessException(BusinessErrorCode.ERROR_INFRAESTRUCTURA, "No fue posible calcular hash de idempotencia");
        }
    }

    private void validarCuentaActiva(Cuenta cuenta, String tipoCuenta) {
        if (cuenta.estado() != CuentaEstado.ACTIVA) {
            throw new BusinessException(BusinessErrorCode.CUENTA_NO_ACTIVA, "La cuenta " + tipoCuenta + " no está activa");
        }
    }

    private String construirReferencia(UUID transferenciaId) {
        String raw = "BC" + transferenciaId.toString().replace("-", "");
        return raw.substring(0, Math.min(20, raw.length()));
    }

    private String enmascararCuenta(String cuenta) {
        if (cuenta == null || cuenta.length() <= 4) {
            return "****" + cuenta;
        }
        return "****" + cuenta.substring(cuenta.length() - 4);
    }
}
