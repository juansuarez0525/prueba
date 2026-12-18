package com.bancocordillera.transferencias.infrastructure.adapter.in.web.dto;

import com.bancocordillera.transferencias.domain.model.MovimientoTipo;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;
import java.util.UUID;

@Schema(name = "MovimientoResponse")
public record MovimientoResponse(
    UUID id,
    String cuenta,
    MovimientoTipo tipo,
    String concepto,
    Long valor,
    OffsetDateTime fecha
) {
}
