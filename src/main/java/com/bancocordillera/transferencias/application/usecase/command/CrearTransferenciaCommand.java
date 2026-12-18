package com.bancocordillera.transferencias.application.usecase.command;

import java.util.UUID;

public record CrearTransferenciaCommand(
    UUID idempotencyKey,
    String cuentaOrigen,
    String cuentaDestino,
    String bancoDestino,
    String documentoTitularDestino,
    Long valor,
    String descripcion,
    String documentoSolicitante
) {
}
