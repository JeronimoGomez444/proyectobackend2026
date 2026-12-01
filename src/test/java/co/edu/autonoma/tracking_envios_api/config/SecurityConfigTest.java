package co.edu.autonoma.tracking_envios_api.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import co.edu.autonoma.tracking_envios_api.controller.EnvioController;
import co.edu.autonoma.tracking_envios_api.controller.EstadoController;
import co.edu.autonoma.tracking_envios_api.controller.NovedadController;
import co.edu.autonoma.tracking_envios_api.controller.UsuarioController;
import co.edu.autonoma.tracking_envios_api.dto.EstadoResponse;
import co.edu.autonoma.tracking_envios_api.service.EnvioService;
import co.edu.autonoma.tracking_envios_api.service.EstadoService;
import co.edu.autonoma.tracking_envios_api.service.NovedadService;
import co.edu.autonoma.tracking_envios_api.service.UsuarioService;

/**
 * Verifica las reglas de autenticación (401), autorización (403) y acceso
 * permitido (200/201/204) configuradas en {@link SecurityConfig}.
 */
@WebMvcTest(controllers = {
        EnvioController.class,
        EstadoController.class,
        NovedadController.class,
        UsuarioController.class
})
@Import(SecurityConfig.class)
class SecurityConfigTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private EnvioService envioService;

    @MockitoBean
    private EstadoService estadoService;

    @MockitoBean
    private NovedadService novedadService;

    @MockitoBean
    private UsuarioService usuarioService;

    private static String basicAuth(String usuario, String contrasena) {
        String credenciales = usuario + ":" + contrasena;
        return "Basic " + Base64.getEncoder().encodeToString(credenciales.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void bcryptGeneraHashesDistintosConSalParaLaMismaContrasena() {
        String hash1 = passwordEncoder.encode("ana123");
        String hash2 = passwordEncoder.encode("ana123");

        assertThat(hash1).isNotEqualTo(hash2);
        assertThat(hash1).startsWith("$2");
        assertThat(passwordEncoder.matches("ana123", hash1)).isTrue();
        assertThat(passwordEncoder.matches("ana123", hash2)).isTrue();
        assertThat(passwordEncoder.matches("ana999", hash1)).isFalse();
    }

    @Test
    void rutasPublicasResponden200SinCredenciales() throws Exception {
        when(estadoService.consultar()).thenReturn(new EstadoResponse("tracking-envios-api", "OK"));
        when(envioService.listar()).thenReturn(List.of());
        when(envioService.historial(1)).thenReturn(List.of());

        mockMvc.perform(get("/api/estado"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/envios"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/envios/1/historial"))
                .andExpect(status().isOk());
    }

    @Test
    void rutasProtegidasResponden401SinCredencialesOConClaveIncorrecta() throws Exception {
        mockMvc.perform(get("/api/usuarios"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/envios")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/envios")
                        .header(HttpHeaders.AUTHORIZATION, basicAuth("operador", "claveIncorrecta"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(delete("/api/novedades/1"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void usuariosRequiereAutenticacionYCualquierRolAutenticadoAccede() throws Exception {
        when(usuarioService.listar()).thenReturn(List.of());

        mockMvc.perform(get("/api/usuarios")
                        .header(HttpHeaders.AUTHORIZATION, basicAuth("ana", "ana123")))
                .andExpect(status().isOk());
    }

    @Test
    void crearEnvioYActualizarPaqueteRequierenOperadorOAdmin() throws Exception {
        when(envioService.crear(any())).thenReturn(null);
        when(envioService.actualizarPaquete(anyInt(), any())).thenReturn(null);

        mockMvc.perform(post("/api/envios")
                        .header(HttpHeaders.AUTHORIZATION, basicAuth("ana", "ana123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/envios")
                        .header(HttpHeaders.AUTHORIZATION, basicAuth("repartidor", "repartidor123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/envios")
                        .header(HttpHeaders.AUTHORIZATION, basicAuth("operador", "operador123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isCreated());

        mockMvc.perform(put("/api/envios/9/paquete")
                        .header(HttpHeaders.AUTHORIZATION, basicAuth("repartidor", "repartidor123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/envios/9/paquete")
                        .header(HttpHeaders.AUTHORIZATION, basicAuth("operador", "operador123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());
    }

    @Test
    void cambiarEstadoDeEnvioPermiteOperadorRepartidorYAdminPeroBloqueaUsuario() throws Exception {
        when(envioService.actualizarEstado(anyInt(), any())).thenReturn(null);

        mockMvc.perform(patch("/api/envios/1/estado")
                        .header(HttpHeaders.AUTHORIZATION, basicAuth("ana", "ana123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/envios/1/estado")
                        .header(HttpHeaders.AUTHORIZATION, basicAuth("operador", "operador123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/envios/1/estado")
                        .header(HttpHeaders.AUTHORIZATION, basicAuth("repartidor", "repartidor123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());
    }

    @Test
    void crearNovedadYActualizarEstadoPorNovedadRequierenRepartidorOAdmin() throws Exception {
        when(envioService.crearNovedad(anyInt(), any())).thenReturn(null);
        when(novedadService.actualizarEstado(anyInt(), any())).thenReturn(null);

        mockMvc.perform(post("/api/envios/2/novedades")
                        .header(HttpHeaders.AUTHORIZATION, basicAuth("operador", "operador123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/envios/2/novedades")
                        .header(HttpHeaders.AUTHORIZATION, basicAuth("repartidor", "repartidor123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isCreated());

        mockMvc.perform(patch("/api/novedades/4/estado")
                        .header(HttpHeaders.AUTHORIZATION, basicAuth("ana", "ana123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\":\"ENTREGADO\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/novedades/4/estado")
                        .header(HttpHeaders.AUTHORIZATION, basicAuth("repartidor", "repartidor123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\":\"ENTREGADO\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void eliminarNovedadYConsultarAuditoriaSonSoloParaAdmin() throws Exception {
        doNothing().when(novedadService).eliminar(anyInt());
        when(envioService.auditoriaNovedades(anyInt())).thenReturn(List.of());

        mockMvc.perform(delete("/api/novedades/1")
                        .header(HttpHeaders.AUTHORIZATION, basicAuth("ana", "ana123")))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/novedades/1")
                        .header(HttpHeaders.AUTHORIZATION, basicAuth("operador", "operador123")))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/novedades/1")
                        .header(HttpHeaders.AUTHORIZATION, basicAuth("repartidor", "repartidor123")))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/novedades/1")
                        .header(HttpHeaders.AUTHORIZATION, basicAuth("admin", "admin123")))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/envios/1/auditoria-novedades"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/envios/1/auditoria-novedades")
                        .header(HttpHeaders.AUTHORIZATION, basicAuth("ana", "ana123")))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/envios/1/auditoria-novedades")
                        .header(HttpHeaders.AUTHORIZATION, basicAuth("admin", "admin123")))
                .andExpect(status().isOk());
    }
}
