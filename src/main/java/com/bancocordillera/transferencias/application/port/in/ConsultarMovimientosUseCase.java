package com.bancocordillera.transferencias.application.port.in;

import com.bancocordillera.transferencias.application.usecase.result.MovimientoPaginaResultado;
import java.time.YearMonth;
import reactor.core.publisher.Mono;

public interface ConsultarMovimientosUseCase {
    Mono<MovimientoPaginaResultado> consultar(String cuenta, YearMonth periodo, int pagina, int tamano, String documentoSolicitante);
}
