# Análisis del incidente de dispersión de nómina

## Alcance del análisis

El enunciado recibido no incluyó el archivo con las 40 líneas originales de log. Por consistencia, este análisis se limita a la evidencia textual disponible y a los patrones operativos que sí se pueden contrastar con la solución implementada.

## Síntomas observados

- Interrupción de 38 minutos durante proceso masivo.
- Saturación operativa al combinar dispersión, consultas repetitivas y dependencia externa.
- Riesgo de duplicación al reintentar operaciones externas sin idempotencia garantizada por el proveedor.

## Causa raíz probable

La causa raíz no se modela como un único cuello de botella de conexiones, sino como una combinación de:

1. Consultas de alto costo repetidas en ruta crítica de cada transferencia.
2. Contención por operaciones de débito/crédito sin control de concurrencia atómico suficiente.
3. Acoplamiento temporal con servicio externo SCI en momentos de alta carga.
4. Estrategia de reintento insegura sobre operaciones no idempotentes.

## Evidencia técnica que respalda la hipótesis

- El propio enunciado exige evitar `SUM` masivos por transferencia, señal de presión por consultas agregadas costosas.
- El enunciado exige no realizar reintentos ciegos de `POST /sci/v2/ordenes`, señal explícita de riesgo de doble movimiento de dinero.
- Se exige outbox transaccional, indicador de necesidad de desacoplar operación financiera local de la confirmación externa.

## Efecto de escalar solo conexiones

- Aumentar conexiones sin reducir costo por consulta tiende a incrementar competencia por CPU/IO y puede degradar latencia p95/p99.
- Se mejora throughput marginalmente al inicio, pero la degradación reaparece bajo pico sostenido.

## Efecto de aumentar instancias

- Mejora la capacidad de entrada HTTP.
- No elimina cuellos en base de datos ni resuelve duplicación SCI si no existe idempotencia durable y reconciliación por referencia.

## Riesgo de duplicación SCI

- Cada `POST` aceptado puede mover dinero.
- Timeout del cliente no implica fallo del SCI.
- Reenviar sin verificar referencia puede generar doble dispersión.

## Prevención implementada en esta solución

- Idempotencia durable en tabla `idempotency_key`.
- Acumulador mensual persistente `acumulado_mensual` para GMF.
- Débito condicional atómico para evitar saldos negativos.
- Outbox transaccional durable `sci_outbox`.
- Resiliencia acotada al adaptador SCI con Circuit Breaker, Bulkhead y timeout.
- Reconciliación por referencia SCI tras timeout para evitar segundo POST ciego.
