package com.bancocordillera.transferencias.application.port.in;

import com.bancocordillera.transferencias.application.usecase.result.TransferenciaResultado;
import java.util.UUID;
import reactor.core.publisher.Mono;

public interface ConsultarTransferenciaUseCase {
    Mono<TransferenciaResultado> consultar(UUID transferenciaId, String documentoSolicitante);
}
