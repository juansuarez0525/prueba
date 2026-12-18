# Matriz de riesgos

| Riesgo | Probabilidad | Impacto | Mitigación | Riesgo residual |
|---|---|---|---|---|
| Duplicación de orden SCI por timeout | Media | Alto | Outbox durable, reconciliación por referencia, no reintento ciego de POST | Medio |
| Saldo negativo por concurrencia | Media | Alto | Débito condicional atómico + transacción reactiva | Bajo |
| Degradación por consulta agregada masiva de GMF | Alta | Alto | Acumulador mensual persistente | Bajo |
| Acceso no autorizado a cuenta ajena | Media | Alto | JWT + validación documento titular en casos de uso | Bajo |
| Exposición de datos sensibles en respuestas | Media | Alto | Enmascaramiento de cuentas y errores seguros | Bajo |
| Dependencia SCI no disponible | Alta | Medio | Circuit Breaker, Bulkhead, timeout y outbox | Medio |
| Inconsistencia por reversión incompleta | Baja | Alto | Reversión transaccional e idempotente por bandera `reversal_applied` | Bajo |
