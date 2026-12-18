CREATE TABLE IF NOT EXISTS cuenta (
    numero VARCHAR(20) PRIMARY KEY,
    documento_titular VARCHAR(20) NOT NULL,
    tipo VARCHAR(20) NOT NULL,
    saldo BIGINT NOT NULL,
    exenta_gmf BOOLEAN NOT NULL,
    estado VARCHAR(20) NOT NULL
);

CREATE TABLE IF NOT EXISTS transferencia (
    id UUID PRIMARY KEY,
    cuenta_origen VARCHAR(20) NOT NULL,
    cuenta_destino VARCHAR(20) NOT NULL,
    banco_destino VARCHAR(3) NOT NULL,
    documento_titular_destino VARCHAR(20) NOT NULL,
    valor BIGINT NOT NULL,
    gmf BIGINT NOT NULL,
    estado VARCHAR(20) NOT NULL,
    fecha TIMESTAMP NOT NULL,
    referencia_sci VARCHAR(20),
    reversal_applied BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE INDEX IF NOT EXISTS idx_transferencia_cuenta_origen_fecha ON transferencia(cuenta_origen, fecha DESC);

CREATE TABLE IF NOT EXISTS movimiento (
    id UUID PRIMARY KEY,
    cuenta VARCHAR(20) NOT NULL,
    tipo VARCHAR(20) NOT NULL,
    concepto VARCHAR(60) NOT NULL,
    valor BIGINT NOT NULL,
    fecha TIMESTAMP NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_movimiento_cuenta_fecha ON movimiento(cuenta, fecha DESC);

CREATE TABLE IF NOT EXISTS acumulado_mensual (
    cuenta VARCHAR(20) NOT NULL,
    periodo VARCHAR(7) NOT NULL,
    valor_debitos BIGINT NOT NULL,
    PRIMARY KEY (cuenta, periodo)
);

CREATE TABLE IF NOT EXISTS idempotency_key (
    llave UUID PRIMARY KEY,
    hash_solicitud VARCHAR(256) NOT NULL,
    transferencia_id UUID,
    estado VARCHAR(20) NOT NULL,
    http_status INT,
    response_body CLOB,
    updated_at TIMESTAMP NOT NULL
);

CREATE TABLE IF NOT EXISTS sci_outbox (
    id UUID PRIMARY KEY,
    transferencia_id UUID NOT NULL,
    referencia VARCHAR(20) NOT NULL UNIQUE,
    cuenta_origen VARCHAR(20) NOT NULL,
    banco_destino VARCHAR(3) NOT NULL,
    cuenta_destino VARCHAR(20) NOT NULL,
    documento_titular_destino VARCHAR(20) NOT NULL,
    valor BIGINT NOT NULL,
    estado VARCHAR(20) NOT NULL,
    intentos INT NOT NULL,
    ultimo_error VARCHAR(250),
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);
