package com.bancocordillera.transferencias.application.port.in;

import com.bancocordillera.transferencias.application.usecase.command.CrearTransferenciaCommand;
import com.bancocordillera.transferencias.application.usecase.result.TransferenciaResultado;
import reactor.core.publisher.Mono;

public interface CrearTransferenciaUseCase {
    Mono<TransferenciaResultado> ejecutar(CrearTransferenciaCommand command);
}
