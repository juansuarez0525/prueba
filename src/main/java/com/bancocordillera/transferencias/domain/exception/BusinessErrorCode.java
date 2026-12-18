package com.bancocordillera.transferencias.domain.exception;

public enum BusinessErrorCode {
    FONDOS_INSUFICIENTES,
    CUENTA_NO_ACTIVA,
    CUENTA_NO_EXISTE,
    TRANSFERENCIA_NO_EXISTE,
    OPERACION_NO_AUTORIZADA,
    IDEMPOTENCY_CONFLICT,
    SOLICITUD_INVALIDA,
    ERROR_SCI,
    ERROR_INFRAESTRUCTURA
}
