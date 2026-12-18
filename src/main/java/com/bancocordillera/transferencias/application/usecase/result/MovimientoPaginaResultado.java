package com.bancocordillera.transferencias.application.usecase.result;

import com.bancocordillera.transferencias.domain.model.Movimiento;
import java.util.List;

public record MovimientoPaginaResultado(
    List<Movimiento> movimientos,
    int pagina,
    int tamano,
    long total
) {
}
