# API de Gestión de Eventos — Seguridad JWT

API REST en Spring Boot 4.0.5 (Java 25 + Gradle) para gestionar eventos, organizadores y participantes, protegida con autenticación JWT y lista para conectarse desde un cliente Angular.

## 1. Seguridad aplicada

- **Autenticación sin estado (JWT)**: al hacer login se genera un token firmado con `jjwt 0.12.5` que incluye `sub` (usuario), `roles`, `iat`, `exp` y `jti` (identificador único del token).
- **Contraseñas cifradas**: se guardan hasheadas con **BCrypt** (`PasswordEncoder`). Nunca se devuelve el campo `password` en ninguna respuesta.
- **Cierre de sesión (logout)**: al llamar a `POST /auth/logout`, el `jti` del token se guarda en una lista en memoria (`TokenBlacklistService`) hasta que caduque, impidiendo volver a usarlo.
- **Control de acceso por roles**: `PARTICIPANTE` y `ORGANIZADOR`.
- **Errores unificados**: las respuestas `400`, `401`, `403`, `404` y `409` devuelven el formato JSON `ApiError` mediante `ApiExceptionHandler`.

## 2. Cómo arrancar la API y dónde se configura CORS

Desde la carpeta `GestionEventos` (usando el wrapper incluido y JDK 25):

```powershell
# Ejecutar todos los tests
.\gradlew.bat test

# Arrancar en local (perfil dev con H2 en memoria)
.\gradlew.bat bootRun --args='--spring.profiles.active=dev --server.address=127.0.0.1'
```

*(En Linux/macOS sustituye `.\gradlew.bat` por `bash gradlew`.)*

- **Configuración de CORS**: está en `src/main/java/daw2a/gestioneventos/seguridad/SecurityConfig.java` (`corsConfigurationSource`) y el origen permitido se define en `src/main/resources/application.properties` con `app.cors.allowed-origins` (por defecto `http://localhost:4200` para Angular). Permite métodos `GET, POST, PUT, DELETE, OPTIONS` y cabeceras `Authorization` y `Content-Type`.

## 3. Cómo usar el token JWT

En cualquier ruta protegida hay que enviar el token recibido en el login en la cabecera HTTP:

```http
Authorization: Bearer <token>
```

## 4. Roles y rutas públicas / protegidas

| Ruta | Método | Acceso requerido |
|------|--------|------------------|
| `/auth/register`, `/auth/login` | `POST` | Público |
| `/api-docs/**` | `GET` | Público (contrato OpenAPI) |
| `/auth/me` | `GET` | Autenticado (`PARTICIPANTE` u `ORGANIZADOR`) |
| `/auth/logout` | `POST` | Autenticado (`PARTICIPANTE` u `ORGANIZADOR`) |
| `/api/v1/eventos/**`, `/api/v1/organizadores/**`, `/api/v1/participantes/**` | `GET` | Autenticado (`PARTICIPANTE` u `ORGANIZADOR`) |
| `/api/v1/eventos/**`, `/api/v1/organizadores/**` | `POST`, `PUT`, `DELETE` | Solo `ORGANIZADOR` |
| Resto de rutas | Cualquiera | Autenticado |

## 5. Endpoints de autenticación

### `POST /auth/register`
Da de alta un usuario. Si no se indica `rol`, se asigna `PARTICIPANTE` por defecto.

Petición:
```json
{
  "username": "ana_user",
  "email": "ana@ejemplo.local",
  "password": "<tu-password>",
  "rol": "PARTICIPANTE"
}
```
Respuesta (`201 Created`):
```json
{
  "id": 3,
  "username": "ana_user",
  "email": "ana@ejemplo.local",
  "rol": "PARTICIPANTE"
}
```

### `POST /auth/login`
Valida usuario (o email) y contraseña y devuelve el JWT.

Petición:
```json
{
  "username": "ana_user",
  "password": "<tu-password>"
}
```
Respuesta (`200 OK`):
```json
{
  "token": "<jwt-firmado>",
  "type": "Bearer",
  "usuario": {
    "id": 3,
    "username": "ana_user",
    "email": "ana@ejemplo.local",
    "rol": "PARTICIPANTE"
  }
}
```

### `GET /auth/me`
Requiere cabecera `Authorization: Bearer <token>`. Devuelve los datos del usuario autenticado sin contraseña (`200 OK`):
```json
{
  "id": 3,
  "username": "ana_user",
  "email": "ana@ejemplo.local",
  "rol": "PARTICIPANTE"
}
```

### `POST /auth/logout`
Requiere cabecera `Authorization: Bearer <token>`. Revoca el `jti` en memoria hasta su expiración (`200 OK`):
```json
{
  "message": "Sesión cerrada correctamente"
}
```

## 6. Persistencia con Flyway y contrato OpenAPI

- **Migraciones Flyway** (`src/main/resources/db/migration/`):
  - `V1__esquema_inicial.sql`: crea las tablas y secuencias de `organizador`, `evento` y `participante`.
  - `V2__tabla_usuarios.sql`: añade la tabla `usuario` y su secuencia `usuario_seq`.
  - En todos los perfiles (`dev`, `test` y `prod`) Hibernate usa `spring.jpa.hibernate.ddl-auto=validate` para no crear ni alterar tablas automáticamente.
- **Contrato OpenAPI**: versionado en `src/main/resources/static/api-docs/gestioneventos-v1.yaml` y comprobado junto a los endpoints en `AuthYSeguridadMockMvcTest`.
- **Evidencias y declaración de IA**: disponibles en `EVIDENCIAS.md` y `DECLARACION-IA.md`.

## 7. Notas sobre apartados opcionales

Esta entrega cubre todos los requisitos mínimos del ejercicio. No se incluyen los apartados opcionales/recomendados (blacklist persistente en base de datos, refresh tokens, HTTPS local ni Swagger UI/Actuator).
