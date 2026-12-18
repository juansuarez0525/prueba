# Banco Cordillera - API de Transferencias

Servicio reactivo para transferencias internas e interbancarias con arquitectura hexagonal, cálculo de GMF, idempotencia durable, seguridad JWT y resiliencia para integración SCI.

## Arquitectura

- **domain**: entidades, reglas y excepciones de negocio.
- **application**: casos de uso y puertos de entrada/salida.
- **infrastructure**: controladores WebFlux, persistencia R2DBC, cliente SCI, seguridad, configuración y manejo global de errores.

## Stack

- Java 21
- Spring Boot 3.3.6
- Spring WebFlux
- Spring Data R2DBC + H2 embebida
- Spring Security (OAuth2 Resource Server JWT)
- Resilience4j (CircuitBreaker + TimeLimiter + Bulkhead)
- Springdoc OpenAPI + Swagger UI
- JUnit 5 + WebTestClient + Reactor Test + WireMock
- Gradle

## Requisitos

- JDK 21
- Variable de entorno `SCI_API_KEY` para integración SCI
- Opcional: `SCI_BASE_URL` y `JWT_SECRET`

## Ejecución

```bash
./gradlew bootRun
```

En Windows:

```powershell
.\gradlew.bat bootRun
```

## Variables de entorno

- `SCI_API_KEY` (obligatoria en despliegue real)
- `SCI_BASE_URL` (default: `http://localhost:8089`)
- `JWT_SECRET` (default de desarrollo)

## Swagger y OpenAPI

- Swagger UI: `http://localhost:8080/swagger-ui.html`
- OpenAPI JSON: `http://localhost:8080/v3/api-docs`

## Endpoints obligatorios

- `POST /transferencias`
  - Header: `Idempotency-Key: <UUID>`
- `GET /transferencias/{id}`
- `GET /cuentas/{numero}/movimientos?periodo=AAAA-MM&pagina=1&tamano=50`

## Ejemplos

```http
POST /transferencias
Idempotency-Key: dc4b9771-f996-4908-a24a-f12f2f1174db
Authorization: Bearer <jwt>
Content-Type: application/json

{
  "cuentaOrigen": "1002003001",
  "cuentaDestino": "1002003003",
  "bancoDestino": "001",
  "documentoTitularDestino": "22222222",
  "valor": 100000,
  "descripcion": "Transferencia"
}
```

## Generar un JWT de prueba

El servicio valida tokens HS256 firmados con `JWT_SECRET` (default `dev-secret-please-change-dev-secret-123456`). El claim `documento` debe coincidir con el titular de la cuenta origen. Solo para desarrollo local.

Cuentas de prueba: `1002003001` y `1002003002` pertenecen al documento `11111111`; `1002003003` al `22222222`; `1002003005` está BLOQUEADA.

PowerShell:

```powershell
function B64($b){[Convert]::ToBase64String($b).TrimEnd('=').Replace('+','-').Replace('/','_')}
$secret='dev-secret-please-change-dev-secret-123456'
$exp=[DateTimeOffset]::UtcNow.AddDays(30).ToUnixTimeSeconds()
$h=B64([Text.Encoding]::UTF8.GetBytes('{"alg":"HS256","typ":"JWT"}'))
$p=B64([Text.Encoding]::UTF8.GetBytes("{`"sub`":`"cliente`",`"documento`":`"11111111`",`"exp`":$exp}"))
$hmac=New-Object Security.Cryptography.HMACSHA256(,[Text.Encoding]::UTF8.GetBytes($secret))
$s=B64($hmac.ComputeHash([Text.Encoding]::UTF8.GetBytes("$h.$p")))
"$h.$p.$s"
```

Alternativa: https://jwt.io con algoritmo HS256, payload `{"sub":"cliente","documento":"11111111","exp":1893456000}` y el secreto anterior.

En Swagger pulsa **Authorize** y pega solo el token, sin `Bearer`.

## Requests de prueba

Todos requieren `Authorization: Bearer <token>`. El `Idempotency-Key` lo genera el cliente (un UUID nuevo por operación; el mismo UUID para reintentar la misma operación).

Transferencia interna (201):

```http
POST http://localhost:8080/transferencias
Idempotency-Key: <UUID nuevo>
Content-Type: application/json

{
  "cuentaOrigen": "1002003001",
  "cuentaDestino": "1002003003",
  "bancoDestino": "001",
  "documentoTitularDestino": "22222222",
  "valor": 100000,
  "descripcion": "Prueba interna"
}
```

Transferencia externa (202, queda EN_PROCESO y se envía al SCI desde el outbox):

```http
POST http://localhost:8080/transferencias
Idempotency-Key: <UUID nuevo>
Content-Type: application/json

{
  "cuentaOrigen": "1002003001",
  "cuentaDestino": "9876543210",
  "bancoDestino": "007",
  "documentoTitularDestino": "99999999",
  "valor": 200000,
  "descripcion": "Prueba externa"
}
```

Consultar transferencia (usar el `id` del cuerpo de la respuesta del POST, no el `Idempotency-Key`):

```http
GET http://localhost:8080/transferencias/{id}
```

Movimientos de una cuenta:

```http
GET http://localhost:8080/cuentas/1002003001/movimientos?periodo=2026-12&pagina=1&tamano=50
```

Casos de error: repetir el mismo `Idempotency-Key` con el mismo cuerpo devuelve el mismo resultado sin debitar de nuevo; con otro cuerpo devuelve 409; cuenta destino `1002003005` (bloqueada) devuelve 422; sin token devuelve 401.

Ejemplo con curl en PowerShell (cuerpo en archivo para evitar problemas de comillas):

```powershell
curl.exe -X POST http://localhost:8080/transferencias -H "Authorization: Bearer $token" -H "Idempotency-Key: $([guid]::NewGuid())" -H "Content-Type: application/json" --data "@body.json"
```

## Pruebas automatizadas

```bash
./gradlew test
```

En Windows:

```powershell
.\gradlew.bat test
```

## Rendimiento k6

Script: `perf\k6-transferencias.js`

Comando:

```bash
k6 run perf/k6-transferencias.js
```

Resultados medidos:

- Pendiente de ejecución en entorno con k6 instalado y SCI disponible.
- No se reportan métricas inventadas.

## Limitaciones conocidas

- Sin el enunciado original con las 40 líneas de incidente y dataset oficial completo, se cargó un dataset base ejecutable de 6 cuentas para permitir validación técnica.
- La consistencia ante timeout SCI prioriza no reenviar POST ciegos; se mantiene outbox durable y reconciliación por referencia.
