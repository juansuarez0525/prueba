package com.bancocordillera.transferencias.application.port.out;

import com.bancocordillera.transferencias.domain.model.Cuenta;
import reactor.core.publisher.Mono;

public interface CuentaPort {
    Mono<Cuenta> buscarPorNumero(String numero);
    Mono<Boolean> debitarSiSaldoSuficiente(String numero, long valor);
    Mono<Boolean> acreditar(String numero, long valor);
}
