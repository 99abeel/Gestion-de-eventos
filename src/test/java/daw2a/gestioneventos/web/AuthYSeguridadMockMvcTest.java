package daw2a.gestioneventos.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import daw2a.gestioneventos.dominio.Organizador;
import daw2a.gestioneventos.dominio.Rol;
import daw2a.gestioneventos.dominio.Usuario;
import daw2a.gestioneventos.dto.LoginRequestDTO;
import daw2a.gestioneventos.dto.RegisterRequestDTO;
import daw2a.gestioneventos.repo.EventoRepo;
import daw2a.gestioneventos.repo.OrganizadorRepo;
import daw2a.gestioneventos.repo.UsuarioRepo;
import daw2a.gestioneventos.seguridad.JwtService;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class AuthYSeguridadMockMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepo usuarioRepo;

    @Autowired
    private EventoRepo eventoRepo;

    @Autowired
    private OrganizadorRepo organizadorRepo;

    @Autowired
    private JwtService jwtService;

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @BeforeEach
    void limpiarDatos() {
        eventoRepo.deleteAll();
        organizadorRepo.deleteAll();
        usuarioRepo.deleteAll();
    }

    @Test
    void flujoCompletoRegisterLoginMeYLogoutConRevocacionJti() throws Exception {
        // 1. Registro por defecto como PARTICIPANTE sin exponer password
        RegisterRequestDTO reg = new RegisterRequestDTO("carlos01", "carlos@test.local", "secreta123", null);
        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reg)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.username").value("carlos01"))
                .andExpect(jsonPath("$.email").value("carlos@test.local"))
                .andExpect(jsonPath("$.rol").value("PARTICIPANTE"))
                .andExpect(jsonPath("$.password").doesNotExist());

        Usuario guardado = usuarioRepo.findByUsername("carlos01").orElseThrow();
        assertThat(guardado.getPassword()).startsWith("$2");
        assertThat(guardado.getPassword()).isNotEqualTo("secreta123");

        // 2. Registro duplicado -> 409 Conflict con ApiError
        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reg)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.path").value("/auth/register"));

        // 3. Login correcto -> JWT con sub, roles, exp, jti
        LoginRequestDTO login = new LoginRequestDTO("carlos01", "secreta123");
        MvcResult loginResult = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(login)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("Bearer"))
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.usuario.username").value("carlos01"))
                .andExpect(jsonPath("$.usuario.password").doesNotExist())
                .andReturn();

        JsonNode body = objectMapper.readTree(loginResult.getResponse().getContentAsString());
        String token = body.get("token").asText();

        Claims claims = jwtService.extraerClaims(token);
        assertThat(claims.getSubject()).isEqualTo("carlos01");
        assertThat(claims.getId()).isNotBlank();
        assertThat(claims.getExpiration()).isNotNull();
        assertThat(claims.get("roles").toString()).contains("ROLE_PARTICIPANTE");

        // 4. GET /auth/me con token válido -> 200 OK
        mockMvc.perform(get("/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("carlos01"))
                .andExpect(jsonPath("$.rol").value("PARTICIPANTE"))
                .andExpect(jsonPath("$.password").doesNotExist());

        // 5. POST /auth/logout revoca el jti en memoria
        mockMvc.perform(post("/auth/logout")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").isNotEmpty());

        // 6. Reutilizar el token revocado -> 401 Unauthorized
        mockMvc.perform(get("/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.path").value("/auth/me"));
    }

    @Test
    void autorizacionPorRolesOrganizadorYParticipante() throws Exception {
        String tokenParticipante = registrarYLoguear("part01", "part01@test.local", "clave1234", Rol.PARTICIPANTE);
        String tokenOrganizador = registrarYLoguear("org01", "org01@test.local", "clave1234", Rol.ORGANIZADOR);

        // Sin token -> 401
        mockMvc.perform(get("/api/v1/eventos"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        // PARTICIPANTE puede consultar eventos -> 200
        mockMvc.perform(get("/api/v1/eventos")
                        .header("Authorization", "Bearer " + tokenParticipante))
                .andExpect(status().isOk());

        // PARTICIPANTE NO puede crear organizadores -> 403
        Organizador nuevoOrg = Organizador.builder().nombre("Asociacion Tech").build();
        mockMvc.perform(post("/api/v1/organizadores")
                        .header("Authorization", "Bearer " + tokenParticipante)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(nuevoOrg)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.path").value("/api/v1/organizadores"));

        // ORGANIZADOR SÍ puede crear organizador -> 201
        MvcResult orgRes = mockMvc.perform(post("/api/v1/organizadores")
                        .header("Authorization", "Bearer " + tokenOrganizador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(nuevoOrg)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andReturn();
        Long orgId = objectMapper.readTree(orgRes.getResponse().getContentAsString()).get("id").asLong();

        // PARTICIPANTE NO puede crear eventos -> 403
        String fechaInicio = LocalDateTime.now().plusDays(10).withNano(0).toString();
        String fechaFin = LocalDateTime.now().plusDays(11).withNano(0).toString();
        String eventoJson = """
                {
                  "nombre": "Feria Spring",
                  "descripcion": "Evento anual de Spring Boot",
                  "fechaInicio": "%s",
                  "fechaFin": "%s",
                  "organizadorId": %d
                }
                """.formatted(fechaInicio, fechaFin, orgId);

        mockMvc.perform(post("/api/v1/eventos")
                        .header("Authorization", "Bearer " + tokenParticipante)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(eventoJson))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        // ORGANIZADOR SÍ puede crear, editar y borrar eventos -> 201, 200, 204
        MvcResult evRes = mockMvc.perform(post("/api/v1/eventos")
                        .header("Authorization", "Bearer " + tokenOrganizador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(eventoJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombre").value("Feria Spring"))
                .andReturn();
        Long eventoId = objectMapper.readTree(evRes.getResponse().getContentAsString()).get("id").asLong();

        String eventoEditadoJson = eventoJson.replace("Feria Spring", "Feria Spring Editada");
        mockMvc.perform(put("/api/v1/eventos/" + eventoId)
                        .header("Authorization", "Bearer " + tokenOrganizador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(eventoEditadoJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Feria Spring Editada"));

        mockMvc.perform(delete("/api/v1/eventos/" + eventoId)
                        .header("Authorization", "Bearer " + tokenOrganizador))
                .andExpect(status().isNoContent());
    }

    @Test
    void validacionErroresCorsYConformidadConContratoOpenApi() throws Exception {
        // 1. Validación @Valid -> 400 Bad Request con ApiError
        RegisterRequestDTO invalido = new RegisterRequestDTO("", "no-es-email", "123", null);
        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalido)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").isNotEmpty())
                .andExpect(jsonPath("$.path").value("/auth/register"));

        // 2. Credenciales incorrectas -> 401 Unauthorized con ApiError
        LoginRequestDTO malLogin = new LoginRequestDTO("inexistente", "malapass");
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(malLogin)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.path").value("/auth/login"));

        // 3. CORS preflight desde Angular (http://localhost:4200)
        mockMvc.perform(options("/api/v1/eventos")
                        .header("Origin", "http://localhost:4200")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "Authorization, Content-Type"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:4200"))
                .andExpect(header().string("Access-Control-Allow-Methods", org.hamcrest.Matchers.containsString("POST")))
                .andExpect(header().string("Access-Control-Allow-Headers", org.hamcrest.Matchers.containsString("Authorization")));

        // 4. Contraste del contrato OpenAPI versionado
        var contrato = new ClassPathResource("static/api-docs/gestioneventos-v1.yaml");
        assertThat(contrato.exists()).isTrue();
        String yaml = new String(contrato.getInputStream().readAllBytes(), StandardCharsets.UTF_8);

        assertThat(yaml).contains("openapi: 3.1.0");
        assertThat(yaml).contains("bearerAuth:");
        assertThat(yaml).contains("/auth/register:");
        assertThat(yaml).contains("/auth/login:");
        assertThat(yaml).contains("/auth/me:");
        assertThat(yaml).contains("/auth/logout:");
        assertThat(yaml).contains("/api/v1/eventos:");
        assertThat(yaml).contains("/api/v1/organizadores:");
        assertThat(yaml).contains("ApiError:");
        assertThat(yaml).contains("'400':");
        assertThat(yaml).contains("'401':");
        assertThat(yaml).contains("'403':");
        assertThat(yaml).contains("'409':");
    }

    private String registrarYLoguear(String username, String email, String password, Rol rol) throws Exception {
        RegisterRequestDTO reg = new RegisterRequestDTO(username, email, password, rol);
        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reg)))
                .andExpect(status().isCreated());

        LoginRequestDTO login = new LoginRequestDTO(username, password);
        MvcResult res = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(login)))
                .andExpect(status().isOk())
                .andReturn();

        return objectMapper.readTree(res.getResponse().getContentAsString()).get("token").asText();
    }
}
