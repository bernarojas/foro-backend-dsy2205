#set( $symbol_dollar = '$' )
package ${package}.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import ${package}.Datos;
import ${package}.security.JwtService;

/**
 * Plantilla de prueba de un controlador con MockMvc: rutas, JSON, códigos HTTP y token.
 * Las pruebas de los controladores del negocio siguen este mismo modelo, con
 * {@code @MockBean} para el servicio que usan.
 */
@WebMvcTest(controllers = EstadoController.class)
@Import(JwtService.class)
class EstadoControllerTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void estadoEsPublico() throws Exception {
        mvc.perform(get("/api/estado"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("${symbol_dollar}.servicio").value("${artifactId}"))
                .andExpect(jsonPath("${symbol_dollar}.hora").exists());
    }

    @Test
    void estadoTambienRespondeConSesion() throws Exception {
        mvc.perform(get("/api/estado").header("Authorization", Datos.bearer(Datos.USUARIO)))
                .andExpect(status().isOk());
    }

    @Test
    void tokenInvalidoResponde401EnJson() throws Exception {
        mvc.perform(get("/api/estado").header("Authorization", "Bearer token-falso"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("${symbol_dollar}.status").value(401))
                .andExpect(jsonPath("${symbol_dollar}.mensaje").value("El token de sesión no es válido"))
                .andExpect(jsonPath("${symbol_dollar}.ruta").value("/api/estado"));
    }

    @Test
    void rutaInexistenteResponde404() throws Exception {
        mvc.perform(get("/api/no-existe"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("${symbol_dollar}.mensaje").value("La ruta no existe"));
    }

    @Test
    void metodoNoPermitidoResponde405() throws Exception {
        mvc.perform(post("/api/estado"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("${symbol_dollar}.mensaje").value("El método POST no está permitido en esta ruta"));
    }
}
