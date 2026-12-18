package com.bancocordillera.transferencias.infrastructure.adapter.in.web.controller;

import com.bancocordillera.transferencias.application.port.in.ConsultarTransferenciaUseCase;
import com.bancocordillera.transferencias.application.port.in.CrearTransferenciaUseCase;
import com.bancocordillera.transferencias.application.usecase.command.CrearTransferenciaCommand;
import com.bancocordillera.transferencias.application.usecase.result.TransferenciaResultado;
import com.bancocordillera.transferencias.infrastructure.adapter.in.web.dto.CrearTransferenciaRequest;
import com.bancocordillera.transferencias.infrastructure.adapter.in.web.dto.ErrorResponse;
import com.bancocordillera.transferencias.infrastructure.adapter.in.web.dto.TransferenciaResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@Tag(name = "Transferencias")
@RestController
@RequestMapping("/transferencias")
public class TransferenciaController {

    private final CrearTransferenciaUseCase crearTransferenciaUseCase;
    private final ConsultarTransferenciaUseCase consultarTransferenciaUseCase;

    public TransferenciaController(CrearTransferenciaUseCase crearTransferenciaUseCase, ConsultarTransferenciaUseCase consultarTransferenciaUseCase) {
        this.crearTransferenciaUseCase = crearTransferenciaUseCase;
        this.consultarTransferenciaUseCase = consultarTransferenciaUseCase;
    }

    @Operation(summary = "Crear transferencia interna o externa")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "201", description = "Transferencia interna completada", content = @Content(schema = @Schema(implementation = TransferenciaResponse.class))),
        @ApiResponse(responseCode = "202", description = "Transferencia externa en proceso", content = @Content(schema = @Schema(implementation = TransferenciaResponse.class))),
        @ApiResponse(responseCode = "400", description = "Datos inválidos", content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
        @ApiResponse(responseCode = "409", description = "Misma llave con cuerpo diferente", content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
        @ApiResponse(responseCode = "422", description = "Error de negocio", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PostMapping
    public Mono<ResponseEntity<TransferenciaResponse>> crear(
        @Parameter(description = "Llave UUID de idempotencia", required = true, examples = @ExampleObject(value = "dc4b9771-f996-4908-a24a-f12f2f1174db"))
        @RequestHeader("Idempotency-Key") UUID idempotencyKey,
        @Valid @RequestBody CrearTransferenciaRequest request,
        @AuthenticationPrincipal Jwt jwt
    ) {
        CrearTransferenciaCommand command = new CrearTransferenciaCommand(
            idempotencyKey,
            request.cuentaOrigen(),
            request.cuentaDestino(),
            request.bancoDestino(),
            request.documentoTitularDestino(),
            request.valor(),
            request.descripcion(),
            jwt == null ? null : jwt.getClaimAsString("documento")
        );
        return crearTransferenciaUseCase.ejecutar(command)
            .map(this::responseFromResult);
    }

    @Operation(summary = "Consultar estado de transferencia")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Consulta exitosa"),
        @ApiResponse(responseCode = "404", description = "No encontrada", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping("/{id}")
    public Mono<TransferenciaResponse> consultar(
        @PathVariable UUID id,
        @AuthenticationPrincipal Jwt jwt
    ) {
        return consultarTransferenciaUseCase.consultar(id, jwt == null ? null : jwt.getClaimAsString("documento"))
            .map(this::toResponse);
    }

    private ResponseEntity<TransferenciaResponse> responseFromResult(TransferenciaResultado result) {
        TransferenciaResponse body = toResponse(result);
        HttpStatus status = result.statusHttp() == 201 ? HttpStatus.CREATED : HttpStatus.ACCEPTED;
        return ResponseEntity.status(status).body(body);
    }

    private TransferenciaResponse toResponse(TransferenciaResultado result) {
        return new TransferenciaResponse(
            result.id(),
            result.estado(),
            result.valor(),
            result.gmf(),
            result.fecha(),
            result.cuentaOrigen(),
            result.cuentaDestino()
        );
    }
}
