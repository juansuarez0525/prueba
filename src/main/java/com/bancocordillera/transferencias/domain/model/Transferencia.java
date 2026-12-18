package com.bancocordillera.transferencias.domain.model;

import java.time.OffsetDateTime;
import java.util.UUID;

public record Transferencia(
    UUID id,
    String cuentaOrigen,
    String cuentaDestino,
    String bancoDestino,
    String documentoTitularDestino,
    Long valor,
    Long gmf,
    TransferenciaEstado estado,
    OffsetDateTime fecha,
    String referenciaSci
) {
}
