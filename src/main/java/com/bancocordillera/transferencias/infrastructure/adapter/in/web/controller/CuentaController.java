package com.bancocordillera.transferencias.infrastructure.adapter.in.web.controller;

import com.bancocordillera.transferencias.application.port.in.ConsultarMovimientosUseCase;
import com.bancocordillera.transferencias.infrastructure.adapter.in.web.dto.MovimientoPaginaResponse;
import com.bancocordillera.transferencias.infrastructure.adapter.in.web.dto.MovimientoResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.YearMonth;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@Tag(name = "Cuentas")
@RestController
@RequestMapping("/cuentas")
public class CuentaController {

    private final ConsultarMovimientosUseCase consultarMovimientosUseCase;

    public CuentaController(ConsultarMovimientosUseCase consultarMovimientosUseCase) {
        this.consultarMovimientosUseCase = consultarMovimientosUseCase;
    }

    @Operation(summary = "Consultar movimientos por periodo")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Consulta exitosa"),
        @ApiResponse(responseCode = "400", description = "Parámetros inválidos")
    })
    @GetMapping("/{numero}/movimientos")
    public Mono<MovimientoPaginaResponse> movimientos(
        @PathVariable String numero,
        @Parameter(description = "Periodo AAAA-MM", example = "2026-12")
        @RequestParam("periodo") @DateTimeFormat(pattern = "yyyy-MM") YearMonth periodo,
        @RequestParam(name = "pagina", defaultValue = "1") int pagina,
        @RequestParam(name = "tamano", defaultValue = "50") int tamano,
        @AuthenticationPrincipal Jwt jwt
    ) {
        return consultarMovimientosUseCase.consultar(numero, periodo, pagina, tamano, jwt == null ? null : jwt.getClaimAsString("documento"))
            .map(page -> new MovimientoPaginaResponse(
                page.movimientos().stream()
                    .map(m -> new MovimientoResponse(m.id(), enmascararCuenta(m.cuenta()), m.tipo(), m.concepto(), m.valor(), m.fecha()))
                    .toList(),
                page.pagina(),
                page.tamano(),
                page.total()
            ));
    }

    private String enmascararCuenta(String cuenta) {
        if (cuenta == null || cuenta.length() <= 4) {
            return "****" + cuenta;
        }
        return "****" + cuenta.substring(cuenta.length() - 4);
    }
}
