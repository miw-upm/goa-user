# Guia de estilo y arquitectura - GOA User (v4)

Documento normativo para contribuir en `goa-user`.
Esta version refleja el estado real del codigo (auditoria: 2026-12-05).

## Niveles de regla

- `DEBE`: obligatorio.
- `DEBERIA`: recomendado, salvo razon tecnica explicita.
- `PUEDE`: opcional.

## Responsabilidades arquitectónicas

Antes de editar, sigue la operación desde el consumidor hasta la persistencia. Identifica el microservicio dueño de la regla y reutiliza el caso de uso existente. Una regla debe tener una única implementación de referencia para todas las entradas. Angular presenta, recoge datos y puede anticipar errores. El servidor debe decidir y validar aunque se invoque directamente la API.

- **Resource y DTO** reciben la petición, aplican la seguridad HTTP, validan estructura y formato, convierten los datos y devuelven la respuesta. Delega el caso de uso. Mantén fuera de esta capa los cálculos, las decisiones de estado y la persistencia.
- **Service** coordina el caso de uso. Obtiene el actor y el estado vigente, comprueba los permisos sobre el recurso, invoca el modelo y coordina escrituras e integraciones. Si hay varios efectos, define cómo se manejan los fallos parciales y los reintentos.
- **Reglas del dominio**. En esta arquitectura de tres capas, encapsula cálculos, invariantes y transiciones en métodos o políticas de la capa de negocio. Usa las entidades según la convención local. Mantén las decisiones independientes del transporte y de MongoDB.

### Aplicación en goa-user

- Conserva las tres capas de este repositorio. Los contratos de salida se apoyan en data.daos e infrastructure.clients. Sus implementaciones se ocupan de consultas, almacenamiento y comunicación externa. No introduzcas una segunda estructura de paquetes para renombrar estas responsabilidades.
- La capa de negocio es la autoridad para roles asignables, cambios de perfil, consentimientos y uso de enlaces. Comprueba el rol persistido y el solicitado. Prueba también el consumo de enlaces caducados o agotados sin depender de controles de Angular.

## Comprobación antes de entregar

1. Comprueba que ninguna pantalla, DTO, plantilla o integración tenga que reproducir la regla. Reutiliza contratos compatibles. Justifica cualquier cambio de API o persistencia por una necesidad del caso de uso.
2. Para cambios de comportamiento, prueba la regla aislada y el caso de uso sin Angular. Cubre éxito, rechazo y límites relevantes. En actualizaciones, contrasta los datos recibidos con el estado guardado. Verifica que un rechazo no deje efectos indebidos.
3. Ejecuta las pruebas pertinentes del repositorio y revisa el diff. Informa de la capa responsable, la cobertura y las comprobaciones pendientes. Evita refactorizaciones o migraciones ajenas al encargo.

## Arquitectura general

Sistema de microservicios con Eureka + API Gateway + servicios Spring Boot.

```text
Cliente HTTP -> API Gateway -> microservicio de destino

API Gateway    -> Eureka (consulta de instancias)
Microservicios -> Eureka (registro de instancias)
```

El gateway usa el registro de Eureka para localizar el destino y le envia directamente la peticion HTTP.
Los microservicios incorporan `goa-commons` como dependencia Maven.

### Arquitectura de tres capas

`goa-user` se utiliza en el máster como ejemplo de arquitectura de tres capas:

- **Presentación** (`resources`): recibe las peticiones HTTP, valida los DTO de entrada, delega en los servicios y construye la respuesta.
- **Negocio** (`services`): aplica las reglas de cada operación y coordina su ejecución. Por ejemplo, al actualizar una cuenta, comprueba los permisos sobre el rol actual y el solicitado.
- **Persistencia** (`data.daos` y `data.entities`): los repositorios consultan y guardan en MongoDB los documentos representados por las entidades.

## Flujos principales

1. **Login y JWT.** Angular inicia el flujo OAuth2 Authorization Code con PKCE a traves del gateway.
   El gateway quita `/api/goa-user` al enrutar y comunica ese prefijo mediante `X-Forwarded-Prefix`.
   `goa-user` lo usa para que la redireccion al login conserve la ruta publica `/api/goa-user/login`.
   Tras el login, Angular canjea el codigo en `/oauth2/token` a traves del gateway.
   `goa-user` emite el JWT como servidor de autorizacion y lo valida como servidor de recursos en sus endpoints protegidos.

2. **Llamadas a goa-support.** `FeignConfig` reenvia el JWT de la peticion en la cabecera `Authorization`.
   Si el contexto carece de JWT, `TokenManager` proporciona un token de servicio obtenido con `client_credentials`.
   `CompanyProfileService` lee el perfil de empresa bajo demanda y lo guarda en memoria durante 24 horas.
   La primera consulta tras ese plazo intenta renovarlo. Si la renovacion falla, devuelve la ultima copia disponible.

3. **Enlaces de acceso.** El cliente puede abrir un enlace sin iniciar sesion. Al crearlo, `goa-user` entrega
   el token al solicitante y guarda su hash en MongoDB. Al consumirlo, `AccessLinkService` localiza el enlace
   por `urlId`, verifica el token y comprueba el proposito (`scope`), la caducidad y los usos restantes.
   Cada consumo aceptado descuenta un uso y registra la fecha. El token de la URL autoriza la operacion del enlace;
   el JWT de servicio autentica la llamada interna entre microservicios.

## Estructura real del microservicio

```text
es.upm.api/
  configurations/
  data/
    daos/
    entities/
  exceptions/
  infrastructure/
    support/
    clients/
      support/
  resources/
    dtos/
    httperrors/
  services/
    criteria/
```

Notas:
- No existe paquete `integrations/`; los clientes externos se ubican en `infrastructure.clients`.
- `infrastructure.support` contiene utilidades tecnicas reutilizables por servicios.

## Recursos (HTTP)

- DEBE usar `@RestController` y sufijo `Resource`.
- DEBE delegar logica de negocio al servicio.
- DEBE usar rutas base como constantes (`public static final String ...`).
- DEBE usar inyeccion por constructor (`@RequiredArgsConstructor`).
- DEBE proteger metodos con `@PreAuthorize` usando constantes de `es.upm.miw.security.Security`.
- NO DEBE usar SpEL literal en `@PreAuthorize`.
- DEBERIA validar entrada con `@Valid` y regex de `Validations`.

## DTOs

- DEBE ubicarse en `resources.dtos`.
- DEBE seguir esta convencion:
  - `XxxResponseDto`: solo salida.
  - `XxxCreationDto`: solo entrada de creacion.
  - `XxxUpdatingDto`: solo entrada de actualizacion.
  - `XxxDto`: entrada/salida, marcando asimetrias con
    `@JsonProperty(access = Access.READ_ONLY)` y
    `@JsonProperty(access = Access.WRITE_ONLY)`.
- DEBE mantener conversion DTO <-> entidad en capa `resources.dtos` (constructores y `toDomain()`).
- NO DEBE mover DTOs a capa `services`.

DTOs actuales:
- `UserDto`
- `UserAndConsentUpdatingDto`
- `DataProcessingConsentCreationDto`
- `DataProcessingConsentResponseDto`
- `AccessLinkCreationDto`
- `AccessLinkResponseDto`
- `ProvincesResponseDto`

`GET /consents/policy` devuelve el record `infrastructure.support.LegalPolicy`, compartido con
`LegalPolicyService`. Sus tres campos son `information`, `acceptance` y `promotions`.

## Criterios

- DEBE vivir en `services.criteria`.
- DEBE usar sufijo `FindCriteria`.
- DEBERIA recibirse en resources via `@ModelAttribute`.
- NO DEBE contener anotaciones de serializacion HTTP.

## Servicios

- DEBE usar `@Service` y sufijo `Service`.
- DEBE trabajar con entidades (no con DTOs).
- DEBERIA mantener nombres consistentes: `create`, `read`, `update`, `delete`, `find`.
- DEBE lanzar `NotFoundException` en `read/update/delete` cuando no exista recurso.
- DEBERIA encapsular invariantes en metodos privados (`assertXxx`, `validateXxx`, etc.).

- En la busqueda de enlaces, un filtro de cliente con texto y sin coincidencias devuelve una lista vacia.

## Persistencia (Mongo)

- DEBE usar `MongoRepository` + `RepositoryCustom` + `RepositoryCustomImpl` en el mismo paquete.
- DEBERIA usar `MongoTemplate` + `Criteria` para consultas complejas.
- DEBE usar convenciones Spring Data en metodos simples (`findByX`, `existsByX`, etc.).

- `spring.mongodb.representation.uuid=java-legacy` conserva la lectura de los UUID historicos de usuarios.
- `findUnexpiredByUserIdsAndScope` selecciona enlaces por fecha de caducidad; puede incluir enlaces sin usar o con los usos agotados.

## Entidades

- DEBE ser `@Document` sin sufijo.
- DEBE marcar id con `@Id`.
- DEBERIA usar `@Indexed(unique = true)` en campos unicos.
- PUEDE usar `@DBRef` si la relacion lo requiere.

Entidades de coleccion actuales:
- `User`
- `AccessLink`
- `DataProcessingConsent`

Enums de dominio:
- `Role`
- `Province`

## Infrastructure support

- DEBE contener utilidades tecnicas internas reutilizables.
- NO DEBE contener logica de negocio.
- Servicios actuales:
  - `EncryptionService`
  - `HashService`
  - `CompanyProfileService`
  - `LegalPolicyService`
  - `ProfileUpdatedEmailTemplateService`
- `CurrentUser` es un componente inyectable que consulta el contexto de Spring Security para obtener el rol y el movil de quien hace la peticion.

## Infrastructure clients

- DEBE contener clientes/adaptadores de salida a otros microservicios.
- DEBE aislar detalles de protocolo/integracion (Feign, headers, etc.).
- Cliente actual:
  - `infrastructure.clients.support.GoaSupportClient` consulta el perfil de empresa y solicita el envio de correo HTML a `goa-support` mediante Feign.

## Seguridad

- DEBE proteger endpoints con `@PreAuthorize`.
- DEBE usar constantes de `Security`.
- DEBE mantener visible la regla de autorizacion en cada metodo sensible.
- DEBERIA mantener coherencia entre:
  - reglas de `@PreAuthorize` en resources
  - reglas de permitidos en `ResourceServerConfig`.

- En la actualizacion administrativa, `UserService.update` comprueba que quien edita puede gestionar tanto el rol actual de la cuenta como el rol solicitado.
- `LoggingFilter` se activa solo en `dev`. En el perfil `prod`, el logger `es.upm.api` tiene nivel `WARN`.
- Si falla la comparacion de un token, `HashService.assertMatches` lanza `UnauthorizedException` con un mensaje que omite el token y su hash.

## Excepciones y errores

- DEBE usar excepciones de dominio de `es.upm.miw.exception` y excepciones locales de `es.upm.api.exceptions` cuando aplique.
- DEBE centralizar mapeo HTTP en `resources.httperrors.ApiExceptionHandler`.
- NO DEBE declarar excepciones en paquetes de entidades.

## Inicializadores y seeders

- DEBE implementarse con `ApplicationRunner`.
- DEBE ejecutar logica en `run(...)`.
- `SeederForDev` DEBE limitarse a perfiles `dev` y `test`.
- DEBERIA usar ids fijos cuando los tests dependan de esos ids.

## Tests

Convencion actual:
- Unitarios: `*Test`.
- Integracion: `*IT`.
- Funcionales HTTP: `*FT` (`RANDOM_PORT` + `TestRestTemplate`).

Reglas:
- DEBE cubrir casos felices y de error (autorizacion incluida).
- DEBE restaurar estado cuando el test muta datos compartidos.
- DEBERIA usar `@WithMockUser` en pruebas de servicio que dependan de rol.

## Tecnologia y build

- Java objetivo del proyecto: **21**.
- Spring Boot: `4.2.0`.
- Spring Cloud: `2026.0.0`.
- `goa-commons`: `1.14.0`, definida en `goa-commons.version`.
- Lombok: `@Data`, `@Builder`, `@RequiredArgsConstructor`, `@Log4j2`.
- Conversion DTO <-> entidad con `BeanUtils.copyProperties` y builders.

Regla de entorno:
- DEBE compilarse con JDK 21 para evitar problemas de annotation processing.
- Si se usa JDK 23+, DEBERIA activarse annotation processing de forma explicita (ejemplo CLI: `-Dmaven.compiler.proc=full`) o configurar processors en `maven-compiler-plugin`.

## Antipatrones prohibidos

- DTOs en capa `services`.
- Exponer entidades directamente desde resources.
- SpEL literal en `@PreAuthorize`.
- Logica de negocio en constructores de beans.
- Mezclar utilidades internas (`support`) con clientes externos (`clients`) en el mismo paquete.
