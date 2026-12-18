package com.bancocordillera.transferencias.application.port.out;

import java.time.OffsetDateTime;
import java.util.UUID;
import reactor.core.publisher.Mono;

public interface IdempotencyPort {
    Mono<IdempotencyRecord> buscar(UUID llave);
    Mono<Boolean> crear(UUID llave, String hashSolicitud, OffsetDateTime updatedAt);
    Mono<Void> guardarResultado(UUID llave, UUID transferenciaId, String estado, int httpStatus, String responseBody, OffsetDateTime updatedAt);

    record IdempotencyRecord(
        UUID llave,
        String hashSolicitud,
        UUID transferenciaId,
        String estado,
        Integer httpStatus,
        String responseBody
    ) {
    }
}
