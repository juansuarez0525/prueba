package com.bancocordillera.transferencias.application.usecase;

import com.bancocordillera.transferencias.application.port.out.AcumuladoMensualPort;
import com.bancocordillera.transferencias.application.port.out.CuentaPort;
import com.bancocordillera.transferencias.application.port.out.MovimientoPort;
import com.bancocordillera.transferencias.application.port.out.SciOutboxPort;
import com.bancocordillera.transferencias.application.port.out.SciPort;
import com.bancocordillera.transferencias.application.port.out.TransferenciaPort;
import com.bancocordillera.transferencias.domain.model.Movimiento;
import com.bancocordillera.transferencias.domain.model.MovimientoTipo;
import com.bancocordillera.transferencias.domain.model.Transferencia;
import com.bancocordillera.transferencias.domain.model.TransferenciaEstado;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Service
public class ProcesarOutboxSciService {

    private final SciOutboxPort sciOutboxPort;
    private final SciPort sciPort;
    private final TransferenciaPort transferenciaPort;
    private final CuentaPort cuentaPort;
    private final MovimientoPort movimientoPort;
    private final AcumuladoMensualPort acumuladoMensualPort;
    private final TransactionalOperator transactionalOperator;
    private final int batchSize;

    public ProcesarOutboxSciService(
        SciOutboxPort sciOutboxPort,
        SciPort sciPort,
        TransferenciaPort transferenciaPort,
        CuentaPort cuentaPort,
        MovimientoPort movimientoPort,
        AcumuladoMensualPort acumuladoMensualPort,
        TransactionalOperator transactionalOperator,
        @Value("${sci.outbox.batch-size:30}") int batchSize
    ) {
        this.sciOutboxPort = sciOutboxPort;
        this.sciPort = sciPort;
        this.transferenciaPort = transferenciaPort;
        this.cuentaPort = cuentaPort;
        this.movimientoPort = movimientoPort;
        this.acumuladoMensualPort = acumuladoMensualPort;
        this.transactionalOperator = transactionalOperator;
        this.batchSize = batchSize;
    }

    @Scheduled(fixedDelayString = "${sci.outbox.delay-ms:1200}")
    public void procesarPendientes() {
        sciOutboxPort.listarPendientes(batchSize)
            .flatMapMany(Flux::fromIterable)
            .concatMap(this::procesarItem)
            .onErrorContinue((ex, obj) -> {
            })
            .subscribe();
    }

    private Mono<Void> procesarItem(SciOutboxPort.SciOutboxItem item) {
        OffsetDateTime now = OffsetDateTime.now();
        return sciOutboxPort.marcarProcesando(item.id(), now)
            .flatMap(marcado -> marcado ? enviarOrden(item) : Mono.empty());
    }

    private Mono<Void> enviarOrden(SciOutboxPort.SciOutboxItem item) {
        SciPort.SciOrden orden = new SciPort.SciOrden(
            item.referencia(),
            item.cuentaOrigen(),
            item.bancoDestino(),
            item.cuentaDestino(),
            item.documentoTitularDestino(),
            item.valor()
        );
        return sciPort.crearOrden(orden)
            .flatMap(resp -> manejarRespuestaSci(item, resp))
            .onErrorResume(ex -> sciOutboxPort.marcarPendiente(item.id(), acotarError(ex.getMessage()), OffsetDateTime.now()));
    }

    private Mono<Void> manejarRespuestaSci(SciOutboxPort.SciOutboxItem item, SciPort.SciRespuesta respuesta) {
        if (respuesta.incierta()) {
            return sciOutboxPort.marcarPendiente(item.id(), "RESPUESTA_INCIERTA", OffsetDateTime.now());
        }
        if ("ACEPTADA".equalsIgnoreCase(respuesta.estado())) {
            return transferenciaPort.actualizarEstado(item.transferenciaId(), TransferenciaEstado.COMPLETADA, respuesta.ordenId())
                .then(sciOutboxPort.marcarCompletado(item.id(), OffsetDateTime.now()));
        }
        return revertirTransferenciaExterna(item.transferenciaId())
            .then(sciOutboxPort.marcarRechazado(item.id(), respuesta.motivo() == null ? "RECHAZADA" : respuesta.motivo(), OffsetDateTime.now()));
    }

    private Mono<Void> revertirTransferenciaExterna(UUID transferenciaId) {
        return transferenciaPort.buscarPorId(transferenciaId)
            .flatMap(transferencia -> transferenciaPort.marcarReversionAplicada(transferenciaId)
                .flatMap(aplico -> aplico ? aplicarReversion(transferencia) : Mono.empty())
            );
    }

    private Mono<Void> aplicarReversion(Transferencia transferencia) {
        OffsetDateTime ahora = OffsetDateTime.now();
        String periodo = YearMonth.from(ahora).toString();
        long devolver = transferencia.valor() + transferencia.gmf();
        return transactionalOperator.transactional(
                cuentaPort.acreditar(transferencia.cuentaOrigen(), devolver)
                    .then(movimientoPort.guardar(new Movimiento(UUID.randomUUID(), transferencia.cuentaOrigen(), MovimientoTipo.CREDITO, "REVERSO_TRANSFERENCIA", transferencia.valor(), ahora)))
                    .then(transferencia.gmf() > 0
                        ? movimientoPort.guardar(new Movimiento(UUID.randomUUID(), transferencia.cuentaOrigen(), MovimientoTipo.CREDITO, "REVERSO_GMF", transferencia.gmf(), ahora))
                        : Mono.empty()
                    )
                    .then(acumuladoMensualPort.decrementarDebitos(transferencia.cuentaOrigen(), periodo, transferencia.valor()))
                    .then(transferenciaPort.actualizarEstado(transferencia.id(), TransferenciaEstado.RECHAZADA, transferencia.referenciaSci()))
                    .then()
            )
            .then();
    }

    private String acotarError(String message) {
        if (message == null) {
            return "ERROR_SIN_DETALLE";
        }
        return message.length() > 240 ? message.substring(0, 240) : message;
    }
}
