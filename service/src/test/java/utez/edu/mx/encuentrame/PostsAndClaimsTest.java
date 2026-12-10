package utez.edu.mx.encuentrame;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class PostsAndClaimsTest extends TestSupport {

    @Test
    void crearBuscarYFiltrarPublicaciones() throws Exception {
        Session u = newUser();
        createPost(u, "LOST", "Perdí mi cartera café zzbusqueda", "[]");
        createPost(u, "FOUND", "Encontré unas llaves zzbusqueda", "[\"¿De qué color es el llavero?\"]");
        mvc.perform(auth(get("/api/posts?q=zzbusqueda"), u)).andExpect(jsonPath("$.data.totalItems").value(2));
        mvc.perform(auth(get("/api/posts?q=zzbusqueda&type=FOUND"), u))
                .andExpect(jsonPath("$.data.totalItems").value(1))
                .andExpect(jsonPath("$.data.items[0].type").value("FOUND"));
        // La búsqueda pública no expone correo ni detalles privados.
        mvc.perform(auth(get("/api/posts?q=zzbusqueda"), u))
                .andExpect(content().string(not(containsString(u.email()))))
                .andExpect(content().string(not(containsString("calcomanía"))));
    }

    @Test
    void lasPreguntasSoloAplicanAObjetosEncontrados() throws Exception {
        Session u = newUser();
        mvc.perform(auth(post("/api/posts"), u).content("""
                        {"type":"LOST","title":"Perdí algo","description":"Descripción larga suficiente","categoryId":1,"zoneId":1,
                         "incidentDate":"2026-11-01","questions":["¿Color?"]}"""))
                .andExpect(status().isBadRequest());
    }

    @Test
    void nadieEditaPublicacionesAjenasNiVeDetallesPrivados() throws Exception {
        Session author = newUser();
        Session other = newUser();
        long post = createPost(author, "FOUND", "Encontré un termo azul", "[]");
        mvc.perform(auth(get("/api/posts/" + post), other))
                .andExpect(jsonPath("$.data.privateDetails").doesNotExist())
                .andExpect(jsonPath("$.data.authorName").value("Ana L."));
        mvc.perform(auth(get("/api/posts/" + post), author)).andExpect(jsonPath("$.data.privateDetails").exists());
        mvc.perform(auth(put("/api/posts/" + post), other).content("""
                {"type":"FOUND","title":"Hackeado","description":"Descripción larga suficiente","categoryId":1,"zoneId":1,"incidentDate":"2026-11-01","questions":[]}"""))
                .andExpect(status().isNotFound());
        mvc.perform(auth(post("/api/posts/" + post + "/close"), other)).andExpect(status().isNotFound());
    }

    @Test
    void flujoCompletoDeRecuperacion() throws Exception {
        Session finder = newUser();
        Session owner = newUser();
        Session impostor = newUser();
        Session outsider = newUser();
        long post = createPost(finder, "FOUND", "Encontré una mochila negra", "[\"¿Qué llevaba dentro?\"]");
        MvcResult detail = mvc.perform(auth(get("/api/posts/" + post), owner)).andReturn();
        long q = id(detail, "$.data.questions[0].id");

        // Sin responder las preguntas no se acepta la solicitud.
        mvc.perform(auth(post("/api/posts/" + post + "/claims"), owner)
                .content("{\"statement\":\"Es mía, la perdí el lunes en la biblioteca\",\"answers\":[]}"))
                .andExpect(status().isBadRequest());

        long claim = id(mvc.perform(auth(post("/api/posts/" + post + "/claims"), owner).content("""
                {"statement":"Es mía, la perdí el lunes en la biblioteca","answers":[{"questionId":%d,"answer":"Una calculadora y un gato de peluche"}]}
                """.formatted(q))).andExpect(status().isCreated()).andReturn(), "$.data.id");
        long fake = id(mvc.perform(auth(post("/api/posts/" + post + "/claims"), impostor).content("""
                {"statement":"Creo que es mía, es igual a la que tenía","answers":[{"questionId":%d,"answer":"Libros"}]}
                """.formatted(q))).andExpect(status().isCreated()).andReturn(), "$.data.id");

        // Mismo usuario no puede duplicar solicitud activa; el autor no puede reclamar lo suyo.
        mvc.perform(auth(post("/api/posts/" + post + "/claims"), owner).content("""
                {"statement":"Otra vez la misma solicitud duplicada","answers":[{"questionId":%d,"answer":"x"}]}""".formatted(q)))
                .andExpect(status().isConflict());
        mvc.perform(auth(get("/api/posts/" + post), owner)).andExpect(jsonPath("$.data.status").value("IN_REVIEW"));

        // Privacidad de la solicitud.
        mvc.perform(auth(get("/api/claims/" + claim), outsider)).andExpect(status().isNotFound());
        mvc.perform(auth(get("/api/claims/" + claim + "/messages"), outsider)).andExpect(status().isNotFound());
        mvc.perform(auth(get("/api/claims/" + claim), owner)).andExpect(jsonPath("$.data.postPrivateDetails").doesNotExist());
        mvc.perform(auth(get("/api/claims/" + claim), finder))
                .andExpect(jsonPath("$.data.postPrivateDetails").exists())
                .andExpect(jsonPath("$.data.answers[0].answer").value(containsString("gato")));
        mvc.perform(auth(get("/api/posts/" + post + "/claims"), impostor)).andExpect(status().isNotFound());

        // El solicitante no puede aprobarse a sí mismo.
        mvc.perform(auth(post("/api/claims/" + claim + "/accept"), owner)).andExpect(status().isForbidden());

        mvc.perform(auth(post("/api/claims/" + claim + "/accept"), finder).content("{\"note\":\"Coincide la descripción\"}"))
                .andExpect(jsonPath("$.data.status").value("ACCEPTED"));
        mvc.perform(auth(post("/api/claims/" + fake + "/accept"), finder)).andExpect(status().isConflict());

        mvc.perform(auth(post("/api/claims/" + claim + "/messages"), owner).content("{\"body\":\"¿Nos vemos en la cafetería a las 2?\"}"))
                .andExpect(status().isCreated());
        mvc.perform(auth(get("/api/claims/" + claim + "/messages"), finder))
                .andExpect(jsonPath("$.data[0].senderRole").value("CLAIMANT"));

        mvc.perform(auth(post("/api/claims/" + claim + "/complete"), finder)).andExpect(jsonPath("$.data.status").value("COMPLETED"));
        mvc.perform(auth(get("/api/posts/" + post), finder)).andExpect(jsonPath("$.data.status").value("RESOLVED"));
        mvc.perform(auth(get("/api/claims/" + fake), impostor)).andExpect(jsonPath("$.data.status").value("REJECTED"));
        mvc.perform(auth(post("/api/claims/" + claim + "/messages"), owner).content("{\"body\":\"hola\"}"))
                .andExpect(status().isConflict());
        mvc.perform(auth(get("/api/notifications/unread-count"), owner)).andExpect(jsonPath("$.data.count").value(greaterThan(0)));
    }

    @Test
    void reportesOcultanAutomaticamenteYModeracionRestaura() throws Exception {
        Session author = newUser();
        long post = createPost(author, "LOST", "Publicación sospechosa zzreport", "[]");
        for (int i = 0; i < 3; i++) {
            Session r = newUser();
            mvc.perform(auth(post("/api/posts/" + post + "/reports"), r).content("{\"reason\":\"SPAM\"}")).andExpect(status().isCreated());
        }
        Session viewer = newUser();
        mvc.perform(auth(get("/api/posts?q=zzreport"), viewer)).andExpect(jsonPath("$.data.totalItems").value(0));
        mvc.perform(auth(get("/api/posts/" + post), viewer)).andExpect(status().isNotFound());

        Session admin = admin();
        mvc.perform(auth(get("/api/moderation/hidden-posts"), admin)).andExpect(jsonPath("$.data.items[*].id", hasItem((int) post)));
        mvc.perform(auth(post("/api/moderation/posts/" + post + "/restore"), admin).content("{\"reason\":\"Revisado, es legítima\"}"))
                .andExpect(status().isOk());
        mvc.perform(auth(get("/api/posts?q=zzreport"), viewer)).andExpect(jsonPath("$.data.totalItems").value(1));
        mvc.perform(auth(get("/api/moderation/actions"), admin))
                .andExpect(jsonPath("$.data.items[*].action", hasItems("POST_AUTO_HIDDEN", "POST_RESTORED")));
    }

    @Test
    void moderadorRetiraPublicacionYSeCancelanSolicitudes() throws Exception {
        Session author = newUser();
        Session claimant = newUser();
        long post = createPost(author, "LOST", "Perdí audífonos blancos", "[]");
        long claim = id(mvc.perform(auth(post("/api/posts/" + post + "/claims"), claimant)
                .content("{\"statement\":\"Los encontré en el salón 3, están conmigo\"}")).andReturn(), "$.data.id");
        Session admin = admin();
        mvc.perform(auth(post("/api/moderation/posts/" + post + "/remove"), admin).content("{\"reason\":\"Contenido falso\"}"))
                .andExpect(status().isOk());
        mvc.perform(auth(get("/api/claims/" + claim), claimant)).andExpect(jsonPath("$.data.status").value("CANCELLED"));
        mvc.perform(auth(get("/api/posts/" + post), claimant)).andExpect(status().isNotFound());
    }
}
