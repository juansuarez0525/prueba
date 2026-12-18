package com.bancocordillera.transferencias.infrastructure.adapter.out.persistence;

import com.bancocordillera.transferencias.application.port.out.AcumuladoMensualPort;
import com.bancocordillera.transferencias.application.port.out.CuentaPort;
import com.bancocordillera.transferencias.application.port.out.IdempotencyPort;
import com.bancocordillera.transferencias.application.port.out.MovimientoPort;
import com.bancocordillera.transferencias.application.port.out.SciOutboxPort;
import com.bancocordillera.transferencias.application.port.out.TransferenciaPort;
import com.bancocordillera.transferencias.domain.model.Cuenta;
import com.bancocordillera.transferencias.domain.model.CuentaEstado;
import com.bancocordillera.transferencias.domain.model.Movimiento;
import com.bancocordillera.transferencias.domain.model.MovimientoTipo;
import com.bancocordillera.transferencias.domain.model.Transferencia;
import com.bancocordillera.transferencias.domain.model.TransferenciaEstado;
import io.r2dbc.spi.Row;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.r2dbc.core.DatabaseClient.GenericExecuteSpec;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
public class R2dbcBankingAdapter implements CuentaPort, TransferenciaPort, MovimientoPort, AcumuladoMensualPort, IdempotencyPort, SciOutboxPort {

    private final DatabaseClient databaseClient;

    public R2dbcBankingAdapter(DatabaseClient databaseClient) {
        this.databaseClient = databaseClient;
    }

    @Override
    public Mono<Cuenta> buscarPorNumero(String numero) {
        return databaseClient.sql("SELECT numero, documento_titular, tipo, saldo, exenta_gmf, estado FROM cuenta WHERE numero = :numero")
            .bind("numero", numero)
            .map((row, metadata) -> mapCuenta(row))
            .one();
    }

    @Override
    public Mono<Boolean> debitarSiSaldoSuficiente(String numero, long valor) {
        return databaseClient.sql("UPDATE cuenta SET saldo = saldo - :valor WHERE numero = :numero AND estado = 'ACTIVA' AND saldo >= :valor")
            .bind("valor", valor)
            .bind("numero", numero)
            .fetch()
            .rowsUpdated()
            .map(updated -> updated == 1);
    }

    @Override
    public Mono<Boolean> acreditar(String numero, long valor) {
        return databaseClient.sql("UPDATE cuenta SET saldo = saldo + :valor WHERE numero = :numero AND estado = 'ACTIVA'")
            .bind("valor", valor)
            .bind("numero", numero)
            .fetch()
            .rowsUpdated()
            .map(updated -> updated == 1);
    }

    @Override
    public Mono<Transferencia> guardar(Transferencia transferencia) {
        GenericExecuteSpec spec = databaseClient.sql("""
                INSERT INTO transferencia(id, cuenta_origen, cuenta_destino, banco_destino, documento_titular_destino, valor, gmf, estado, fecha, referencia_sci, reversal_applied)
                VALUES (:id, :cuentaOrigen, :cuentaDestino, :bancoDestino, :documentoTitularDestino, :valor, :gmf, :estado, :fecha, :referenciaSci, FALSE)
                """)
            .bind("id", transferencia.id())
            .bind("cuentaOrigen", transferencia.cuentaOrigen())
            .bind("cuentaDestino", transferencia.cuentaDestino())
            .bind("bancoDestino", transferencia.bancoDestino())
            .bind("documentoTitularDestino", transferencia.documentoTitularDestino())
            .bind("valor", transferencia.valor())
            .bind("gmf", transferencia.gmf())
            .bind("estado", transferencia.estado().name())
            .bind("fecha", transferencia.fecha().toLocalDateTime());
        spec = transferencia.referenciaSci() == null
            ? spec.bindNull("referenciaSci", String.class)
            : spec.bind("referenciaSci", transferencia.referenciaSci());
        return spec.fetch()
            .rowsUpdated()
            .thenReturn(transferencia);
    }

    @Override
    public Mono<Transferencia> buscarPorId(UUID id) {
        return databaseClient.sql("""
                SELECT id, cuenta_origen, cuenta_destino, banco_destino, documento_titular_destino, valor, gmf, estado, fecha, referencia_sci
                FROM transferencia WHERE id = :id
                """)
            .bind("id", id)
            .map((row, metadata) -> new Transferencia(
                row.get("id", UUID.class),
                row.get("cuenta_origen", String.class),
                row.get("cuenta_destino", String.class),
                row.get("banco_destino", String.class),
                row.get("documento_titular_destino", String.class),
                row.get("valor", Long.class),
                row.get("gmf", Long.class),
                TransferenciaEstado.valueOf(row.get("estado", String.class)),
                OffsetDateTime.ofInstant(row.get("fecha", java.time.LocalDateTime.class).toInstant(ZoneOffset.UTC), ZoneOffset.UTC),
                row.get("referencia_sci", String.class)
            ))
            .one();
    }

    @Override
    public Mono<Boolean> actualizarEstado(UUID id, TransferenciaEstado estado, String referenciaSci) {
        GenericExecuteSpec spec = databaseClient.sql("UPDATE transferencia SET estado = :estado, referencia_sci = COALESCE(:referenciaSci, referencia_sci) WHERE id = :id")
            .bind("estado", estado.name())
            .bind("id", id);
        spec = referenciaSci == null ? spec.bindNull("referenciaSci", String.class) : spec.bind("referenciaSci", referenciaSci);
        return spec.fetch()
            .rowsUpdated()
            .map(updated -> updated == 1);
    }

    @Override
    public Mono<Boolean> marcarReversionAplicada(UUID id) {
        return databaseClient.sql("UPDATE transferencia SET reversal_applied = TRUE WHERE id = :id AND reversal_applied = FALSE")
            .bind("id", id)
            .fetch()
            .rowsUpdated()
            .map(updated -> updated == 1);
    }

    @Override
    public Mono<Void> guardar(Movimiento movimiento) {
        return databaseClient.sql("""
                INSERT INTO movimiento(id, cuenta, tipo, concepto, valor, fecha)
                VALUES (:id, :cuenta, :tipo, :concepto, :valor, :fecha)
                """)
            .bind("id", movimiento.id())
            .bind("cuenta", movimiento.cuenta())
            .bind("tipo", movimiento.tipo().name())
            .bind("concepto", movimiento.concepto())
            .bind("valor", movimiento.valor())
            .bind("fecha", movimiento.fecha().toLocalDateTime())
            .fetch()
            .rowsUpdated()
            .then();
    }

    @Override
    public Mono<List<Movimiento>> listarPorCuentaYPeriodo(String cuenta, OffsetDateTime inicio, OffsetDateTime fin, int offset, int tamano) {
        return databaseClient.sql("""
                SELECT id, cuenta, tipo, concepto, valor, fecha FROM movimiento
                WHERE cuenta = :cuenta AND fecha >= :inicio AND fecha < :fin
                ORDER BY fecha DESC
                LIMIT :tamano OFFSET :offset
                """)
            .bind("cuenta", cuenta)
            .bind("inicio", inicio.toLocalDateTime())
            .bind("fin", fin.toLocalDateTime())
            .bind("tamano", tamano)
            .bind("offset", offset)
            .map((row, metadata) -> new Movimiento(
                row.get("id", UUID.class),
                row.get("cuenta", String.class),
                MovimientoTipo.valueOf(row.get("tipo", String.class)),
                row.get("concepto", String.class),
                row.get("valor", Long.class),
                OffsetDateTime.ofInstant(row.get("fecha", java.time.LocalDateTime.class).toInstant(ZoneOffset.UTC), ZoneOffset.UTC)
            ))
            .all()
            .collectList();
    }

    @Override
    public Mono<Long> contarPorCuentaYPeriodo(String cuenta, OffsetDateTime inicio, OffsetDateTime fin) {
        return databaseClient.sql("""
                SELECT COUNT(*) AS total FROM movimiento
                WHERE cuenta = :cuenta AND fecha >= :inicio AND fecha < :fin
                """)
            .bind("cuenta", cuenta)
            .bind("inicio", inicio.toLocalDateTime())
            .bind("fin", fin.toLocalDateTime())
            .map((row, metadata) -> row.get("total", Long.class))
            .one()
            .defaultIfEmpty(0L);
    }

    @Override
    public Mono<Long> obtenerDebitos(String cuenta, String periodo) {
        return databaseClient.sql("SELECT valor_debitos FROM acumulado_mensual WHERE cuenta = :cuenta AND periodo = :periodo")
            .bind("cuenta", cuenta)
            .bind("periodo", periodo)
            .map((row, metadata) -> row.get("valor_debitos", Long.class))
            .one();
    }

    @Override
    public Mono<Void> incrementarDebitos(String cuenta, String periodo, long valor) {
        return databaseClient.sql("""
                MERGE INTO acumulado_mensual(cuenta, periodo, valor_debitos) KEY(cuenta, periodo)
                VALUES (:cuenta, :periodo,
                    COALESCE((SELECT valor_debitos FROM acumulado_mensual WHERE cuenta = :cuenta AND periodo = :periodo), 0) + :valor)
                """)
            .bind("cuenta", cuenta)
            .bind("periodo", periodo)
            .bind("valor", valor)
            .fetch()
            .rowsUpdated()
            .then();
    }

    @Override
    public Mono<Void> decrementarDebitos(String cuenta, String periodo, long valor) {
        return databaseClient.sql("""
                UPDATE acumulado_mensual
                SET valor_debitos = CASE WHEN valor_debitos >= :valor THEN valor_debitos - :valor ELSE 0 END
                WHERE cuenta = :cuenta AND periodo = :periodo
                """)
            .bind("cuenta", cuenta)
            .bind("periodo", periodo)
            .bind("valor", valor)
            .fetch()
            .rowsUpdated()
            .then();
    }

    @Override
    public Mono<IdempotencyRecord> buscar(UUID llave) {
        return databaseClient.sql("""
                SELECT llave, hash_solicitud, transferencia_id, estado, http_status, response_body
                FROM idempotency_key WHERE llave = :llave
                """)
            .bind("llave", llave)
            .map((row, metadata) -> new IdempotencyRecord(
                row.get("llave", UUID.class),
                row.get("hash_solicitud", String.class),
                row.get("transferencia_id", UUID.class),
                row.get("estado", String.class),
                row.get("http_status", Integer.class),
                row.get("response_body", String.class)
            ))
            .one();
    }

    @Override
    public Mono<Boolean> crear(UUID llave, String hashSolicitud, OffsetDateTime updatedAt) {
        return databaseClient.sql("""
                INSERT INTO idempotency_key(llave, hash_solicitud, estado, updated_at)
                VALUES (:llave, :hash, 'IN_PROGRESS', :updatedAt)
                """)
            .bind("llave", llave)
            .bind("hash", hashSolicitud)
            .bind("updatedAt", updatedAt.toLocalDateTime())
            .fetch()
            .rowsUpdated()
            .map(r -> r == 1)
            .onErrorResume(DuplicateKeyException.class, ex -> Mono.just(false))
            .onErrorResume(ex -> esDuplicado(ex) ? Mono.just(false) : Mono.error(ex));
    }

    @Override
    public Mono<Void> guardarResultado(UUID llave, UUID transferenciaId, String estado, int httpStatus, String responseBody, OffsetDateTime updatedAt) {
        return databaseClient.sql("""
                UPDATE idempotency_key
                SET transferencia_id = :transferenciaId, estado = :estado, http_status = :httpStatus, response_body = :responseBody, updated_at = :updatedAt
                WHERE llave = :llave
                """)
            .bind("transferenciaId", transferenciaId)
            .bind("estado", estado)
            .bind("httpStatus", httpStatus)
            .bind("responseBody", responseBody)
            .bind("updatedAt", updatedAt.toLocalDateTime())
            .bind("llave", llave)
            .fetch()
            .rowsUpdated()
            .then();
    }

    @Override
    public Mono<Void> crearPendiente(SciOutboxItem item) {
        return databaseClient.sql("""
                INSERT INTO sci_outbox(id, transferencia_id, referencia, cuenta_origen, banco_destino, cuenta_destino, documento_titular_destino, valor, estado, intentos, created_at, updated_at)
                VALUES (:id, :transferenciaId, :referencia, :cuentaOrigen, :bancoDestino, :cuentaDestino, :documentoTitularDestino, :valor, :estado, :intentos, :now, :now)
                """)
            .bind("id", item.id())
            .bind("transferenciaId", item.transferenciaId())
            .bind("referencia", item.referencia())
            .bind("cuentaOrigen", item.cuentaOrigen())
            .bind("bancoDestino", item.bancoDestino())
            .bind("cuentaDestino", item.cuentaDestino())
            .bind("documentoTitularDestino", item.documentoTitularDestino())
            .bind("valor", item.valor())
            .bind("estado", "PENDIENTE")
            .bind("intentos", item.intentos())
            .bind("now", OffsetDateTime.now().toLocalDateTime())
            .fetch()
            .rowsUpdated()
            .then();
    }

    @Override
    public Mono<List<SciOutboxItem>> listarPendientes(int limite) {
        return databaseClient.sql("""
                SELECT id, transferencia_id, referencia, cuenta_origen, banco_destino, cuenta_destino, documento_titular_destino, valor, estado, intentos
                FROM sci_outbox WHERE estado IN ('PENDIENTE', 'PROCESANDO')
                ORDER BY updated_at ASC
                LIMIT :limite
                """)
            .bind("limite", limite)
            .map((row, metadata) -> new SciOutboxItem(
                row.get("id", UUID.class),
                row.get("transferencia_id", UUID.class),
                row.get("referencia", String.class),
                row.get("cuenta_origen", String.class),
                row.get("banco_destino", String.class),
                row.get("cuenta_destino", String.class),
                row.get("documento_titular_destino", String.class),
                row.get("valor", Long.class),
                row.get("estado", String.class),
                row.get("intentos", Integer.class)
            ))
            .all()
            .collectList();
    }

    @Override
    public Mono<Boolean> marcarProcesando(UUID id, OffsetDateTime updatedAt) {
        return databaseClient.sql("""
                UPDATE sci_outbox
                SET estado = 'PROCESANDO', intentos = intentos + 1, updated_at = :updatedAt
                WHERE id = :id AND estado = 'PENDIENTE'
                """)
            .bind("updatedAt", updatedAt.toLocalDateTime())
            .bind("id", id)
            .fetch()
            .rowsUpdated()
            .map(v -> v == 1);
    }

    @Override
    public Mono<Void> marcarCompletado(UUID id, OffsetDateTime updatedAt) {
        return databaseClient.sql("UPDATE sci_outbox SET estado = 'COMPLETADO', updated_at = :updatedAt WHERE id = :id")
            .bind("updatedAt", updatedAt.toLocalDateTime())
            .bind("id", id)
            .fetch()
            .rowsUpdated()
            .then();
    }

    @Override
    public Mono<Void> marcarPendiente(UUID id, String error, OffsetDateTime updatedAt) {
        return databaseClient.sql("UPDATE sci_outbox SET estado = 'PENDIENTE', ultimo_error = :error, updated_at = :updatedAt WHERE id = :id")
            .bind("error", error)
            .bind("updatedAt", updatedAt.toLocalDateTime())
            .bind("id", id)
            .fetch()
            .rowsUpdated()
            .then();
    }

    @Override
    public Mono<Void> marcarRechazado(UUID id, String error, OffsetDateTime updatedAt) {
        return databaseClient.sql("UPDATE sci_outbox SET estado = 'RECHAZADO', ultimo_error = :error, updated_at = :updatedAt WHERE id = :id")
            .bind("error", error)
            .bind("updatedAt", updatedAt.toLocalDateTime())
            .bind("id", id)
            .fetch()
            .rowsUpdated()
            .then();
    }

    private Cuenta mapCuenta(Row row) {
        return new Cuenta(
            row.get("numero", String.class),
            row.get("documento_titular", String.class),
            row.get("tipo", String.class),
            row.get("saldo", Long.class),
            Boolean.TRUE.equals(row.get("exenta_gmf", Boolean.class)),
            CuentaEstado.valueOf(row.get("estado", String.class))
        );
    }

    private boolean esDuplicado(Throwable ex) {
        String message = ex.getMessage();
        return message != null && message.toLowerCase().contains("unique");
    }
}
