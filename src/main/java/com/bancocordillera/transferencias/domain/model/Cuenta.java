package com.bancocordillera.transferencias.domain.model;

public record Cuenta(
    String numero,
    String documentoTitular,
    String tipo,
    Long saldo,
    boolean exentaGmf,
    CuentaEstado estado
) {
}
