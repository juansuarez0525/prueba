package com.bancocordillera.transferencias.application.port.out;

import reactor.core.publisher.Mono;

public interface AcumuladoMensualPort {
    Mono<Long> obtenerDebitos(String cuenta, String periodo);
    Mono<Void> incrementarDebitos(String cuenta, String periodo, long valor);
    Mono<Void> decrementarDebitos(String cuenta, String periodo, long valor);
}
