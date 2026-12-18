package com.bancocordillera.transferencias.infrastructure.adapter.in.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(name = "MovimientoPaginaResponse")
public record MovimientoPaginaResponse(
    List<MovimientoResponse> movimientos,
    int pagina,
    int tamano,
    long total
) {
}
