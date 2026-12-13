# Evidencias de funcionamiento

Todas las pruebas de este documento se ejecutaron en local contra la aplicación arrancada con perfil `dev` (Java 25, Spring Boot 4.0.5) y mediante `.\gradlew.bat test`.

## 1. Suite de tests (`.\gradlew.bat test`)

Resultado real de la ejecución completa (22 tests base adaptados + 6 tests nuevos de Flyway y seguridad MockMvc):

- `GestionEventosApplicationTests` (contexto completo con Flyway + Security): **OK**
- `EventoRepoTest`, `OrganizadorRepoTest`, `ParticipanteRepoTest`: **OK**
- `EventoServicioTest`, `OrganizadorServiceTest`, `ParticipanteServiceTest`: **OK**
- `EventoControladorTest`, `OrganizadorControladorTest`, `ParticipanteControladorTest`: **OK**
- `FlywayLabTest` (laboratorio de historial y checksum): **OK**
- `FlywayMigracionRealTest` (upgrade V1 -> V2 conservando datos y validación de perfil `prod`): **OK**
- `AuthYSeguridadMockMvcTest` (register, login, me, logout/jti, roles 200/201/403, 401, `@Valid` 400, CORS Angular y contrato OpenAPI): **OK**

Salida final: `BUILD SUCCESSFUL` (28 tests ejecutados, 0 fallos).

## 2. Pruebas reales contra la API arrancada (`dev`)

### 2.1 Acceso sin token -> `401 Unauthorized`
`GET /api/v1/eventos` (sin cabecera `Authorization`):
```json
{
  "timestamp": "2026-12-13T22:09:05.4769485",
  "status": 401,
  "error": "Unauthorized",
  "message": "No autenticado o credenciales inválidas",
  "path": "/api/v1/eventos"
}
```

### 2.2 Login como `ORGANIZADOR` -> `200 OK`
`POST /auth/login`:
```json
{
  "token": "eyJhbGciOiJIUzM4NCJ9.eyJqdGkiOiJkNmUwNzY3My0wYmQ3LTRjOGYtYmJmMC1jODg4MzE5NWY5MmYiLCJzdWIiOiJvcmdhbml6YWRvciIsInJvbGVzIjpbIlJPTEVfT1JHQU5JWkFET1IiXSwiaWF0IjoxNzk3MTk2MTQ1LCJleHAiOjE3OTcxOTk3NDV9...",
  "type": "Bearer",
  "usuario": {
    "id": 1,
    "username": "organizador",
    "email": "organizador@eventos.local",
    "rol": "ORGANIZADOR"
  }
}
```

### 2.3 Consulta del perfil propio (`GET /auth/me`) -> `200 OK`
Con cabecera `Authorization: Bearer <token_organizador>`:
```json
{
  "id": 1,
  "username": "organizador",
  "email": "organizador@eventos.local",
  "rol": "ORGANIZADOR"
}
```

### 2.4 CRUD de organizadores y eventos con token de `ORGANIZADOR`

- **Crear organizador** — `POST /api/v1/organizadores` -> `201 Created`:
```json
{"id": 9, "nombre": "Club Informatica IES", "eventos": null}
```

- **Crear evento** — `POST /api/v1/eventos` -> `201 Created`:
```json
{
  "id": 17,
  "nombre": "Jornada Ciberseguridad",
  "fechaInicio": "2027-03-10T10:00",
  "fechaFin": "2027-03-10T14:00",
  "organizadorId": 9
}
```

- **Editar evento** — `PUT /api/v1/eventos/17` -> `200 OK`:
```json
{
  "id": 17,
  "nombre": "Jornada Ciberseguridad 2027",
  "fechaInicio": "2027-03-10T10:00",
  "fechaFin": "2027-03-10T15:00",
  "organizadorId": 9
}
```

- **Borrar evento** — `DELETE /api/v1/eventos/17` -> `204 No Content`.

### 2.5 Registro y login de `PARTICIPANTE` + consulta permitida (`200 OK`) y escritura denegada (`403 Forbidden`)

- **Registro** — `POST /auth/register` -> `201 Created`:
```json
{"id": 3, "username": "lucia2bach", "email": "lucia@eventos.local", "rol": "PARTICIPANTE"}
```

- **Login** — `POST /auth/login` -> `200 OK` (devuelve JWT con `roles: ["ROLE_PARTICIPANTE"]`).

- **Consultar eventos** — `GET /api/v1/eventos?page=0&size=2` con token de `PARTICIPANTE` -> `200 OK` (devuelve página con 2 eventos de los 16 generados en `dev`).

- **Intentar crear evento como `PARTICIPANTE`** — `POST /api/v1/eventos` -> `403 Forbidden`:
```json
{
  "timestamp": "2026-12-13T22:09:06.1514942",
  "status": 403,
  "error": "Forbidden",
  "message": "No tienes permisos suficientes para esta operación",
  "path": "/api/v1/eventos"
}
```

### 2.6 Logout y bloqueo de token revocado -> `401 Unauthorized`

- **Cerrar sesión** — `POST /auth/logout` con token de `PARTICIPANTE` -> `200 OK`:
```json
{"message": "Sesión cerrada correctamente"}
```

- **Reutilizar el mismo token** — `GET /auth/me` -> `401 Unauthorized`:
```json
{
  "timestamp": "2026-12-13T22:09:06.1685532",
  "status": 401,
  "error": "Unauthorized",
  "message": "No autenticado o credenciales inválidas",
  "path": "/auth/me"
}
```
