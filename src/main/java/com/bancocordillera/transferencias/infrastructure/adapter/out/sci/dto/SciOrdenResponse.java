package com.bancocordillera.transferencias.infrastructure.adapter.out.sci.dto;

public record SciOrdenResponse(
    String ordenId,
    String estado,
    String motivo
) {
}
