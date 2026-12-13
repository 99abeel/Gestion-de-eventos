# Declaración de uso de Inteligencia Artificial

## 1. Datos generales
- **Ejercicio**: Ejercicio 03 — Seguridad JWT en API de Gestión de Eventos
- **Herramienta(s) utilizada(s)**: Gemini
- **Finalidad**: Resolución de dudas puntuales sobre Spring Security, JWT, CORS, Flyway y depuración de fallos en los tests.

## 2. Consultas concretas realizadas y verificación

| Tema / Problema | Qué se consultó | Cómo se aplicó y verificó |
|-----------------|------------------|---------------------------|
| **SecurityFilterChain sin estado** | Cómo configurar `SecurityFilterChain` en modo `STATELESS` sin sesiones HTTP y desactivar CSRF en una API REST con JWT. | Se configuró en `SecurityConfig.java` junto al filtro `JwtAuthenticationFilter` antes de `UsernamePasswordAuthenticationFilter`. Verificado con `AuthYSeguridadMockMvcTest`. |
| **Validación de `jti` en el filtro JWT** | Cómo añadir un `jti` único con `jjwt 0.12.5` y comprobar en cada petición si ese token ya fue revocado en memoria tras hacer logout. | Se implementó `TokenBlacklistService` con un `ConcurrentHashMap<String, Instant>` que limpia tokens caducados y se comprobó en `JwtService.esValido()` que un token revocado devuelve `401`. |
| **Errores 401 y 403 en `@ControllerAdvice`** | Por qué las excepciones de autenticación (`401`) y permisos (`403`) no llegaban a `ApiExceptionHandler` y devolvían respuestas vacías. | Se consultó cómo usar `HandlerExceptionResolver` desde `authenticationEntryPoint` y `accessDeniedHandler` para que ambos errores pasen por `ApiExceptionHandler` y devuelvan siempre el JSON `ApiError`. |
| **CORS para Angular** | Cómo configurar `CorsConfigurationSource` para permitir peticiones desde `http://localhost:4200` con las cabeceras `Authorization` y `Content-Type` sin abrir todos los orígenes (`*`). | Se definió el bean `corsConfigurationSource()` leyendo `app.cors.allowed-origins` y se validó con una petición preflight `OPTIONS` en `AuthYSeguridadMockMvcTest`. |
| **Secuencias Flyway y tests en Spring Boot 4** | Cómo cuadrar los nombres e incrementos de las secuencias de Hibernate (`evento_seq`, `organizador_seq`, `sequence_participante`) con `ddl-auto=validate`, y por qué `@WithMockUser` devolvía `401` en `@WebMvcTest`. | Se ajustaron las secuencias en `V1__esquema_inicial.sql` y se añadió `spring-boot-starter-security-test` en `build.gradle`. Se comprobó ejecutando `.\gradlew.bat test` (28 tests en verde) y probando todos los endpoints en local. |

## 3. Compromiso de autoría
Todo el código integrado ha sido revisado, probado manualmente y con tests automatizados (`.\gradlew.bat test`), comprendiendo el flujo completo de registro, login, validación de firma/expiración/`jti`, autorización por roles y migraciones Flyway para poder explicarlo en la defensa oral.
