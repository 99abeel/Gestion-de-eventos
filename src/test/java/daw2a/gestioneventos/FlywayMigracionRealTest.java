package daw2a.gestioneventos;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.ClassPathResource;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FlywayMigracionRealTest {

    @TempDir
    Path tempDir;

    @Test
    void upgradeDeV1AV2ConservaDatosYValidaRestricciones() throws Exception {
        Path dbFile = tempDir.resolve("gestioneventos_upgrade");
        String url = "jdbc:h2:file:" + dbFile.toAbsolutePath();

        // 1. Aplicar solo V1 en base limpia
        Flyway soloV1 = Flyway.configure()
                .dataSource(url, "sa", "")
                .locations("classpath:db/migration")
                .target("1")
                .load();
        var resV1 = soloV1.migrate();
        assertEquals(1, resV1.migrationsExecuted);

        // 2. Guardar datos reales en el esquema V1
        try (var conn = DriverManager.getConnection(url, "sa", "");
             var st = conn.createStatement()) {
            st.executeUpdate("INSERT INTO organizador (id, nombre) VALUES (1, 'Org Inicial')");
            st.executeUpdate("INSERT INTO evento (id, nombre, descripcion, organizador_id, tipo) " +
                    "VALUES (1, 'Congreso Java', 'Evento de prueba', 1, 'CONGRESO')");
            st.executeUpdate("INSERT INTO participante (id, nombre, usuario, contrasenia, evento_id) " +
                    "VALUES (1, 'Ana Perez', 'anaperez', 'hash-demo', 1)");
        }

        // 3. Migrar a V2 sobre la misma base ya poblada
        Flyway hastaV2 = Flyway.configure()
                .dataSource(url, "sa", "")
                .locations("classpath:db/migration")
                .load();
        var resV2 = hastaV2.migrate();
        assertEquals(1, resV2.migrationsExecuted);

        // 4. Comprobar que los datos de V1 siguen intactos y la tabla usuario funciona
        try (var conn = DriverManager.getConnection(url, "sa", "");
             var st = conn.createStatement()) {
            try (var rs = st.executeQuery("SELECT nombre FROM evento WHERE id = 1")) {
                assertTrue(rs.next());
                assertEquals("Congreso Java", rs.getString("nombre"));
            }

            st.executeUpdate("INSERT INTO usuario (id, username, email, password, rol) " +
                    "VALUES (1, 'admin1', 'admin1@test.local', '$2a$10$hashdemo', 'ORGANIZADOR')");

            assertThrows(SQLException.class, () ->
                    st.executeUpdate("INSERT INTO usuario (id, username, email, password, rol) " +
                            "VALUES (2, 'admin1', 'otro@test.local', '$2a$10$hashdemo', 'PARTICIPANTE')"));
        }

        List<String> aplicadas = Arrays.stream(hastaV2.info().applied())
                .map(m -> m.getVersion().getVersion())
                .toList();
        assertEquals(List.of("1", "2"), aplicadas);
    }

    @Test
    void perfilProduccionNoCreaNiActualizaEsquemaConHibernate() throws Exception {
        var prodProps = new ClassPathResource("application-prod.properties");
        String content = new String(prodProps.getInputStream().readAllBytes(), StandardCharsets.UTF_8);

        assertFalse(content.contains("ddl-auto=create"));
        assertFalse(content.contains("ddl-auto=create-drop"));
        assertFalse(content.contains("ddl-auto=update"));
        assertTrue(content.contains("ddl-auto=validate") || content.contains("ddl-auto=none"));
    }
}
