package com.bancocordillera.transferencias.infrastructure.adapter.out.sci.dto;

public record SciOrdenRequest(
    String referencia,
    String cuentaOrigen,
    String bancoDestino,
    String cuentaDestino,
    String documentoTitularDestino,
    long valor
) {
}
