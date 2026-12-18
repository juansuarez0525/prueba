package com.bancocordillera.transferencias.infrastructure.adapter.in.web.dto;

import com.bancocordillera.transferencias.domain.model.TransferenciaEstado;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;
import java.util.UUID;

@Schema(name = "TransferenciaResponse")
public record TransferenciaResponse(
    UUID id,
    TransferenciaEstado estado,
    Long valor,
    Long gmf,
    OffsetDateTime fecha,
    String cuentaOrigen,
    String cuentaDestino
) {
}
