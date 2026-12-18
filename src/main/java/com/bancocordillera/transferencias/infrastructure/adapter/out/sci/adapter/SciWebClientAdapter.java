package com.bancocordillera.transferencias.infrastructure.adapter.out.sci.adapter;

import com.bancocordillera.transferencias.application.port.out.SciPort;
import com.bancocordillera.transferencias.infrastructure.adapter.out.sci.dto.SciOrdenRequest;
import com.bancocordillera.transferencias.infrastructure.adapter.out.sci.dto.SciOrdenResponse;
import io.github.resilience4j.bulkhead.Bulkhead;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.reactor.circuitbreaker.operator.CircuitBreakerOperator;
import io.github.resilience4j.reactor.bulkhead.operator.BulkheadOperator;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

@Component
public class SciWebClientAdapter implements SciPort {

    private final WebClient webClient;
    private final String apiKey;
    private final CircuitBreaker circuitBreaker;
    private final Bulkhead bulkhead;
    private final Duration timeout;

    public SciWebClientAdapter(
        WebClient.Builder webClientBuilder,
        @Value("${sci.base-url}") String baseUrl,
        @Value("${sci.api-key}") String apiKey,
        @Value("${resilience4j.timelimiter.instances.sciClient.timeout-duration:3s}") Duration timeout,
        CircuitBreaker sciCircuitBreaker,
        Bulkhead sciBulkhead
    ) {
        this.webClient = webClientBuilder.baseUrl(baseUrl).build();
        this.apiKey = apiKey;
        this.timeout = timeout;
        this.circuitBreaker = sciCircuitBreaker;
        this.bulkhead = sciBulkhead;
    }

    @Override
    public Mono<SciRespuesta> crearOrden(SciOrden orden) {
        SciOrdenRequest body = new SciOrdenRequest(
            orden.referencia(),
            orden.cuentaOrigen(),
            orden.bancoDestino(),
            orden.cuentaDestino(),
            orden.documentoTitularDestino(),
            orden.valor()
        );
        return webClient.post()
            .uri("/sci/v2/ordenes")
            .header("X-Api-Key", apiKey)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(body)
            .retrieve()
            .bodyToMono(SciOrdenResponse.class)
            .map(resp -> new SciRespuesta(resp.ordenId(), resp.estado(), resp.motivo(), false))
            .transformDeferred(CircuitBreakerOperator.of(circuitBreaker))
            .transformDeferred(BulkheadOperator.of(bulkhead))
            .timeout(timeout)
            .onErrorResume(ex -> consultarOrdenPorReferencia(orden.referencia())
                .defaultIfEmpty(new SciRespuesta(null, "INCIERTA", ex.getMessage(), true))
            );
    }

    @Override
    public Mono<SciRespuesta> consultarOrdenPorReferencia(String referencia) {
        return webClient.get()
            .uri(uriBuilder -> uriBuilder.path("/sci/v2/ordenes").queryParam("referencia", referencia).build())
            .header("X-Api-Key", apiKey)
            .retrieve()
            .bodyToMono(SciOrdenResponse.class)
            .map(resp -> new SciRespuesta(resp.ordenId(), resp.estado(), resp.motivo(), false))
            .onErrorResume(ex -> Mono.empty());
    }
}
