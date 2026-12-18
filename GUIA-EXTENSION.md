# Guía de extensión: GET /cuentas/{numero}/saldo

## 1) Puerto de entrada

Crear en `application/port/in`:

- `ConsultarSaldoUseCase` con método `Mono<SaldoResultado> consultar(String cuenta, String documentoSolicitante)`.

## 2) Caso de uso

Crear en `application/usecase`:

- `ConsultarSaldoService` que implemente `ConsultarSaldoUseCase`.
- Reutilizar `CuentaPort.buscarPorNumero`.
- Validar titularidad con `documentoSolicitante`.

## 3) Puerto de salida

No es necesario crear uno nuevo si ya se usa `CuentaPort`.

Si se requiere optimización futura:

- Crear `SaldoPort` con lectura mínima (`numero`, `saldo`, `estado`).

## 4) DTO de salida

Crear en `infrastructure/adapter/in/web/dto`:

- `SaldoResponse` con `cuentaEnmascarada`, `saldo`, `estado`.

## 5) Controlador

Modificar `CuentaController`:

- Agregar `GET /cuentas/{numero}/saldo`.
- Obtener claim `documento` de JWT.
- Invocar `ConsultarSaldoUseCase`.

## 6) Seguridad

No abrir permisos globales.

- Mantener endpoint autenticado.
- Validar propiedad de cuenta en caso de uso, no solo en controlador.

## 7) Persistencia / adaptador

Reutilizar `R2dbcBankingAdapter.buscarPorNumero`.

Si se crea `SaldoPort`, implementar consulta SQL específica.

## 8) Swagger

Documentar en `CuentaController` con:

- `@Operation`
- `@ApiResponses`
- `@Schema` para `SaldoResponse`

## 9) Pruebas unitarias

Crear:

- `ConsultarSaldoServiceTest`.
- Casos: cuenta existente titular, cuenta ajena, cuenta inexistente.

## 10) Pruebas de integración

Agregar en prueba web:

- 200 para titular.
- 403 para cuenta ajena.
- 422 para cuenta inexistente.

## 11) Archivos a crear/modificar

- Crear:
  - `application/port/in/ConsultarSaldoUseCase.java`
  - `application/usecase/ConsultarSaldoService.java`
  - `application/usecase/result/SaldoResultado.java`
  - `infrastructure/adapter/in/web/dto/SaldoResponse.java`
  - pruebas unitarias e integración de saldo
- Modificar:
  - `CuentaController.java`
  - `README.md` (documentar endpoint)
  - OpenAPI generado por anotaciones
