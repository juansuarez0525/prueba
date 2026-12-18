package com.bancocordillera.transferencias.infrastructure.adapter.in.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;

@Schema(name = "ErrorResponse")
public record ErrorResponse(
    String codigo,
    String mensaje,
    OffsetDateTime fecha,
    String traceId
) {
}
