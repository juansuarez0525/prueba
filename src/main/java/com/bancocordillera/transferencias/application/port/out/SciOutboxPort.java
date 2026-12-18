package com.bancocordillera.transferencias.application.port.out;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import reactor.core.publisher.Mono;

public interface SciOutboxPort {
    Mono<Void> crearPendiente(SciOutboxItem item);
    Mono<List<SciOutboxItem>> listarPendientes(int limite);
    Mono<Boolean> marcarProcesando(UUID id, OffsetDateTime updatedAt);
    Mono<Void> marcarCompletado(UUID id, OffsetDateTime updatedAt);
    Mono<Void> marcarPendiente(UUID id, String error, OffsetDateTime updatedAt);
    Mono<Void> marcarRechazado(UUID id, String error, OffsetDateTime updatedAt);

    record SciOutboxItem(
        UUID id,
        UUID transferenciaId,
        String referencia,
        String cuentaOrigen,
        String bancoDestino,
        String cuentaDestino,
        String documentoTitularDestino,
        long valor,
        String estado,
        int intentos
    ) {
    }
}
