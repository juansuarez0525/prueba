package com.bancocordillera.transferencias.application.port.out;

import reactor.core.publisher.Mono;

public interface SciPort {
    Mono<SciRespuesta> crearOrden(SciOrden orden);
    Mono<SciRespuesta> consultarOrdenPorReferencia(String referencia);

    record SciOrden(
        String referencia,
        String cuentaOrigen,
        String bancoDestino,
        String cuentaDestino,
        String documentoTitularDestino,
        long valor
    ) {
    }

    record SciRespuesta(
        String ordenId,
        String estado,
        String motivo,
        boolean incierta
    ) {
    }
}
