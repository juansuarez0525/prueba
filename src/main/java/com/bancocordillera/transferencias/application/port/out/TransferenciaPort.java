package com.bancocordillera.transferencias.application.port.out;

import com.bancocordillera.transferencias.domain.model.Transferencia;
import com.bancocordillera.transferencias.domain.model.TransferenciaEstado;
import java.util.UUID;
import reactor.core.publisher.Mono;

public interface TransferenciaPort {
    Mono<Transferencia> guardar(Transferencia transferencia);
    Mono<Transferencia> buscarPorId(UUID id);
    Mono<Boolean> actualizarEstado(UUID id, TransferenciaEstado estado, String referenciaSci);
    Mono<Boolean> marcarReversionAplicada(UUID id);
}
