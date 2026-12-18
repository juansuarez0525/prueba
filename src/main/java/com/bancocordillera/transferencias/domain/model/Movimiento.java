package com.bancocordillera.transferencias.domain.model;

import java.time.OffsetDateTime;
import java.util.UUID;

public record Movimiento(
    UUID id,
    String cuenta,
    MovimientoTipo tipo,
    String concepto,
    Long valor,
    OffsetDateTime fecha
) {
}
