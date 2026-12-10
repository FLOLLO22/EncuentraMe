package utez.edu.mx.encuentrame;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AuthFlowTest extends TestSupport {

    @Test
    void noSePuedeEntrarSinVerificarElCorreo() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Beto\",\"email\":\"beto@test.mx\",\"password\":\"secreto123\"}"))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"beto@test.mx\",\"password\":\"secreto123\"}"))
                .andExpect(status().isForbidden());
        String token = lastLinkToken("beto@test.mx");
        mvc.perform(post("/api/auth/verify").contentType(MediaType.APPLICATION_JSON).content("{\"token\":\"%s\"}".formatted(token)))
                .andExpect(status().isOk());
        // El enlace es de un solo uso.
        mvc.perform(post("/api/auth/verify").contentType(MediaType.APPLICATION_JSON).content("{\"token\":\"%s\"}".formatted(token)))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"beto@test.mx\",\"password\":\"secreto123\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void soloSeAceptanCorreosDelDominioConfigurado() throws Exception {
        Session admin = admin();
        mvc.perform(auth(put("/api/community/settings"), admin)
                        .content("{\"name\":\"UTEZ\",\"allowedDomains\":[\"utez.edu.mx\"],\"autoHideThreshold\":3}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"X\",\"email\":\"x@gmail.com\",\"password\":\"secreto123\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"X\",\"email\":\"x@utez.edu.mx\",\"password\":\"secreto123\"}"))
                .andExpect(status().isCreated());
        mvc.perform(auth(put("/api/community/settings"), admin)
                .content("{\"name\":\"UTEZ\",\"allowedDomains\":[],\"autoHideThreshold\":3}")).andExpect(status().isOk());
    }

    @Test
    void restablecerContrasenaConEnlaceDeUnSoloUso() throws Exception {
        Session u = newUser();
        mvc.perform(post("/api/auth/forgot-password").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\"}".formatted(u.email()))).andExpect(status().isOk());
        String token = lastLinkToken(u.email());
        mvc.perform(post("/api/auth/reset-password").contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"%s\",\"password\":\"nueva12345\"}".formatted(token))).andExpect(status().isOk());
        login(u.email(), "nueva12345");
        mvc.perform(post("/api/auth/reset-password").contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"%s\",\"password\":\"otra123456\"}".formatted(token))).andExpect(status().isBadRequest());
    }

    @Test
    void forgotPasswordNoRevelaSiElCorreoExiste() throws Exception {
        mvc.perform(post("/api/auth/forgot-password").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"noexiste@test.mx\"}")).andExpect(status().isOk());
    }

    @Test
    void usuarioComunNoAccedeAModeracionNiAdministracion() throws Exception {
        Session u = newUser();
        mvc.perform(auth(get("/api/moderation/reports"), u)).andExpect(status().isForbidden());
        mvc.perform(auth(get("/api/admin/users"), u)).andExpect(status().isForbidden());
        mvc.perform(auth(post("/api/categories"), u).content("{\"name\":\"X\",\"active\":true}")).andExpect(status().isForbidden());
    }
}
