# DECISIONES ARQUITECTÓNICAS

## Registro de tiempo

- Hora de inicio: 2026-12-18T13:13:40-05:00
- Hora de finalización Parte 1: 2026-12-18T13:25:09-05:00
- Hora final: 2026-12-18T13:33:26-05:00

## Decisión 1: WebFlux + R2DBC para flujo no bloqueante

- **Contexto**: se requiere resiliencia y escalabilidad ante picos de transferencias.
- **Alternativas**: Spring MVC + JDBC, WebFlux + R2DBC.
- **Decisión**: WebFlux + R2DBC.
- **Justificación**: evita bloqueo de hilos en API y capa de datos.
- **Trade-offs**: mayor complejidad de depuración reactiva.
- **Archivos relacionados**: `application.yml`, `R2dbcBankingAdapter`, casos de uso.

## Decisión 2: Idempotencia durable en base de datos

- **Contexto**: evitar débitos duplicados en reintentos y concurrencia.
- **Alternativas**: cache en memoria, tabla persistente.
- **Decisión**: tabla `idempotency_key`.
- **Justificación**: sobrevive reinicios y soporta simultaneidad.
- **Trade-offs**: una escritura adicional por solicitud.
- **Archivos relacionados**: `schema.sql`, `R2dbcBankingAdapter`, `CrearTransferenciaService`.

## Decisión 3: Acumulador mensual persistente para GMF

- **Contexto**: evitar `SUM` costoso por transferencia sobre tabla de movimientos.
- **Alternativas**: cálculo dinámico por consulta, acumulado mensual.
- **Decisión**: tabla `acumulado_mensual`.
- **Justificación**: costo estable por operación.
- **Trade-offs**: lógica de actualización/reversión en transacción.
- **Archivos relacionados**: `schema.sql`, `GmfCalculator`, `CrearTransferenciaService`.

## Decisión 4: Outbox transaccional para SCI

- **Contexto**: SCI externo no idempotente y con fallos/timeout.
- **Alternativas**: llamada sincrónica directa, outbox durable.
- **Decisión**: `sci_outbox` + proceso programado.
- **Justificación**: evita reenviar POST ciegos y desacopla respuesta 202.
- **Trade-offs**: latencia eventual en confirmación externa.
- **Archivos relacionados**: `sci_outbox` en `schema.sql`, `ProcesarOutboxSciService`.

## Decisión 5: Seguridad JWT Resource Server

- **Contexto**: control de acceso por titularidad de cuenta.
- **Alternativas**: sesión local, JWT.
- **Decisión**: JWT con claim `documento`.
- **Justificación**: desacopla autenticación y permite autorización por dueño.
- **Trade-offs**: gestión de secreto y emisión de tokens fuera del servicio.
- **Archivos relacionados**: `SecurityConfig`, controladores, casos de uso.
