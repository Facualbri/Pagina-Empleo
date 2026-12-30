package com.empleosvm.empleovm;

import com.empleosvm.empleovm.config.DatosDemo;
import com.empleosvm.empleovm.model.entity.Empleo;
import com.empleosvm.empleovm.model.entity.Favorito;
import com.empleosvm.empleovm.repository.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:${random.uuid}")
@AutoConfigureMockMvc
@ActiveProfiles("demo")
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_EACH_TEST_METHOD)
class PortalDemoTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired EmpleoRepository empleos;
    @Autowired FavoritoRepository favoritos;
    @Autowired PostulacionRepository postulaciones;
    @Autowired UsuarioRepository usuarios;

    private JsonNode ingresar(String email) throws Exception {
        String respuesta = mvc.perform(post("/api/usuarios/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + DatosDemo.CLAVE + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return json.readTree(respuesta);
    }

    private String token(String email) throws Exception {
        return "Bearer " + ingresar(email).get("token").asText();
    }

    private Empleo avisoConPostulante() {
        return postulaciones.findAll().get(0).getEmpleo();
    }

    @Test
    void elDuenoEliminaUnAvisoConPostulantesYFavoritos() throws Exception {
        Empleo aviso = avisoConPostulante();
        Favorito favorito = new Favorito();
        favorito.setEmpleo(aviso);
        favorito.setUsuario(usuarios.findByEmail("vecina@demo.local").orElseThrow());
        favoritos.save(favorito);

        mvc.perform(delete("/api/empleos/" + aviso.getId()).header("Authorization", token("comercio@demo.local")))
                .andExpect(status().isOk());

        assertFalse(empleos.existsById(aviso.getId()));
        assertEquals(0, postulaciones.count());
        assertEquals(0, favoritos.count());
    }

    @Test
    void nadieEliminaUnAvisoAjeno() throws Exception {
        Empleo aviso = avisoConPostulante();
        mvc.perform(delete("/api/empleos/" + aviso.getId()).header("Authorization", token("vecino@demo.local")))
                .andExpect(status().isForbidden());
        assertTrue(empleos.existsById(aviso.getId()));
    }

    @Test
    void unParticularPublicaConVencimiento() throws Exception {
        JsonNode vecino = ingresar("vecino@demo.local");
        mvc.perform(multipart("/api/empleos/con-foto").header("Authorization", "Bearer " + vecino.get("token").asText())
                        .param("titulo", "Arreglo bicicletas").param("descripcion", "Reparaciones a domicilio.")
                        .param("ubicacion", "Centro").param("empresa", "Lucas")
                        .param("idUsuario", vecino.get("id").asText()).param("tipoAviso", "OFRECE")
                        .param("contacto", "ejemplo").param("fechaVencimiento", "2099-01-31"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipoAviso").value("OFRECE"))
                .andExpect(jsonPath("$.fechaVencimiento").value("2099-01-31T00:00:00"));
    }
}
