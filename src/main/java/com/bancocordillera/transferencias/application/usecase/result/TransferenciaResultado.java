package com.bancocordillera.transferencias.application.usecase.result;

import com.bancocordillera.transferencias.domain.model.TransferenciaEstado;
import java.time.OffsetDateTime;
import java.util.UUID;

public record TransferenciaResultado(
    UUID id,
    TransferenciaEstado estado,
    Long valor,
    Long gmf,
    OffsetDateTime fecha,
    String cuentaOrigen,
    String cuentaDestino,
    int statusHttp
) {
}
