package com.bancocordillera.transferencias.application.port.out;

import com.bancocordillera.transferencias.domain.model.Movimiento;
import java.time.OffsetDateTime;
import java.util.List;
import reactor.core.publisher.Mono;

public interface MovimientoPort {
    Mono<Void> guardar(Movimiento movimiento);
    Mono<List<Movimiento>> listarPorCuentaYPeriodo(String cuenta, OffsetDateTime inicio, OffsetDateTime fin, int offset, int tamano);
    Mono<Long> contarPorCuentaYPeriodo(String cuenta, OffsetDateTime inicio, OffsetDateTime fin);
}
