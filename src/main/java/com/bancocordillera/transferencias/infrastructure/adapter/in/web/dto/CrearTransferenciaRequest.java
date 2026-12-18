package com.bancocordillera.transferencias.infrastructure.adapter.in.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

@Schema(name = "CrearTransferenciaRequest")
public record CrearTransferenciaRequest(
    @NotBlank
    @Schema(example = "1002003001")
    String cuentaOrigen,
    @NotBlank
    @Schema(example = "1002003003")
    String cuentaDestino,
    @NotBlank
    @Pattern(regexp = "^\\d{3}$")
    @Schema(example = "001")
    String bancoDestino,
    @NotBlank
    @Schema(example = "22222222")
    String documentoTitularDestino,
    @NotNull
    @Positive
    @Schema(example = "100000")
    Long valor,
    @NotBlank
    @Size(max = 80)
    @Schema(example = "Transferencia")
    String descripcion
) {
}
