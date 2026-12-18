package com.bancocordillera.transferencias.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt;

import com.bancocordillera.transferencias.infrastructure.adapter.in.web.dto.CrearTransferenciaRequest;
import com.bancocordillera.transferencias.infrastructure.adapter.in.web.dto.TransferenciaResponse;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.reactive.server.WebTestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class TransferenciaIntegrationTest {

    @Autowired
    private WebTestClient webTestClient;

    @Test
    void shouldCreateInternalTransferAndReplayByIdempotencyKey() {
        UUID idem = UUID.randomUUID();
        CrearTransferenciaRequest request = new CrearTransferenciaRequest(
            "1002003001",
            "1002003003",
            "001",
            "22222222",
            100_000L,
            "Transferencia interna"
        );

        TransferenciaResponse first = webTestClient.mutateWith(mockJwt().jwt(jwt -> jwt.claim("documento", "11111111")))
            .post()
            .uri("/transferencias")
            .header("Idempotency-Key", idem.toString())
            .bodyValue(request)
            .exchange()
            .expectStatus().isCreated()
            .expectBody(TransferenciaResponse.class)
            .returnResult()
            .getResponseBody();

        assertThat(first).isNotNull();

        TransferenciaResponse replay = webTestClient.mutateWith(mockJwt().jwt(jwt -> jwt.claim("documento", "11111111")))
            .post()
            .uri("/transferencias")
            .header("Idempotency-Key", idem.toString())
            .bodyValue(request)
            .exchange()
            .expectStatus().isCreated()
            .expectBody(TransferenciaResponse.class)
            .returnResult()
            .getResponseBody();

        assertThat(replay).isNotNull();
        assertThat(replay.id()).isEqualTo(first.id());
    }

    @Test
    void shouldRejectSameIdempotencyKeyWithDifferentBody() {
        UUID idem = UUID.randomUUID();
        CrearTransferenciaRequest original = new CrearTransferenciaRequest(
            "1002003001",
            "1002003003",
            "001",
            "22222222",
            50_000L,
            "Transferencia A"
        );
        CrearTransferenciaRequest changed = new CrearTransferenciaRequest(
            "1002003001",
            "1002003003",
            "001",
            "22222222",
            60_000L,
            "Transferencia B"
        );

        webTestClient.mutateWith(mockJwt().jwt(jwt -> jwt.claim("documento", "11111111")))
            .post()
            .uri("/transferencias")
            .header("Idempotency-Key", idem.toString())
            .bodyValue(original)
            .exchange()
            .expectStatus().isCreated();

        webTestClient.mutateWith(mockJwt().jwt(jwt -> jwt.claim("documento", "11111111")))
            .post()
            .uri("/transferencias")
            .header("Idempotency-Key", idem.toString())
            .bodyValue(changed)
            .exchange()
            .expectStatus().isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void shouldNotDebitWhenDestinationDoesNotExist() {
        UUID idem = UUID.randomUUID();
        CrearTransferenciaRequest request = new CrearTransferenciaRequest(
            "1002003001",
            "9999999999",
            "001",
            "99999999",
            100_000L,
            "Transferencia invalida"
        );

        webTestClient.mutateWith(mockJwt().jwt(jwt -> jwt.claim("documento", "11111111")))
            .post()
            .uri("/transferencias")
            .header("Idempotency-Key", idem.toString())
            .bodyValue(request)
            .exchange()
            .expectStatus().isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    }
}
