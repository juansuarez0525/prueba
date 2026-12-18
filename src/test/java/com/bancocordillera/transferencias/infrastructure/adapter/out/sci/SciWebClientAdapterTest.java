package com.bancocordillera.transferencias.infrastructure.adapter.out.sci;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.assertj.core.api.Assertions.assertThat;

import com.bancocordillera.transferencias.application.port.out.SciPort;
import com.bancocordillera.transferencias.infrastructure.adapter.out.sci.adapter.SciWebClientAdapter;
import com.github.tomakehurst.wiremock.WireMockServer;
import io.github.resilience4j.bulkhead.Bulkhead;
import io.github.resilience4j.bulkhead.BulkheadConfig;
import io.github.resilience4j.bulkhead.BulkheadRegistry;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.reactive.function.client.WebClient;

class SciWebClientAdapterTest {

    private WireMockServer wireMockServer;
    private SciWebClientAdapter adapter;

    @BeforeEach
    void setUp() {
        wireMockServer = new WireMockServer(0);
        wireMockServer.start();
        CircuitBreaker cb = CircuitBreakerRegistry.of(CircuitBreakerConfig.ofDefaults()).circuitBreaker("sciClient");
        Bulkhead bh = BulkheadRegistry.of(BulkheadConfig.ofDefaults()).bulkhead("sciClient");
        adapter = new SciWebClientAdapter(
            WebClient.builder(),
            "http://localhost:" + wireMockServer.port(),
            "test-key",
            Duration.ofSeconds(2),
            cb,
            bh
        );
    }

    @AfterEach
    void tearDown() {
        if (wireMockServer != null) {
            wireMockServer.stop();
        }
    }

    @Test
    void shouldSendContractWithApiKey() {
        wireMockServer.stubFor(post(urlEqualTo("/sci/v2/ordenes"))
            .withHeader("X-Api-Key", equalTo("test-key"))
            .willReturn(aResponse().withStatus(200).withHeader("Content-Type", "application/json")
                .withBody("""
                    {"ordenId":"ord-1","estado":"ACEPTADA","motivo":null}
                    """)));

        SciPort.SciRespuesta response = adapter.crearOrden(new SciPort.SciOrden("REF123", "1002003001", "999", "123", "900", 100000L)).block();
        assertThat(response).isNotNull();
        assertThat(response.estado()).isEqualTo("ACEPTADA");
        assertThat(response.ordenId()).isEqualTo("ord-1");
    }
}
