package utez.edu.mx.encuentrame;

import com.jayway.jsonpath.JsonPath;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.flyway.autoconfigure.FlywayMigrationStrategy;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import utez.edu.mx.encuentrame.modules.auth.MailService;

import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestSupport.CleanDatabase.class)
public abstract class TestSupport {

    @TestConfiguration
    static class CleanDatabase {
        @Bean
        FlywayMigrationStrategy cleanMigrate() {
            return flyway -> {
                flyway.clean();
                flyway.migrate();
            };
        }
    }

    @Autowired
    protected MockMvc mvc;

    /** El correo se intercepta para leer el enlace de verificación sin enviar nada. */
    @MockitoBean
    protected MailService mail;

    protected record Session(String token, long userId, String email) {
    }

    protected String lastLinkToken(String email) {
        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(mail, atLeastOnce()).send(eq(email), anyString(), body.capture());
        Matcher m = Pattern.compile("token=([A-Za-z0-9_-]+)").matcher(body.getValue());
        if (!m.find()) throw new IllegalStateException("Sin token en el correo");
        return m.group(1);
    }

    protected Session newUser() throws Exception {
        String email = "u" + UUID.randomUUID().toString().substring(0, 8) + "@test.mx";
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Ana López\",\"email\":\"%s\",\"password\":\"secreto123\"}".formatted(email)));
        mvc.perform(post("/api/auth/verify").contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"%s\"}".formatted(lastLinkToken(email))));
        return login(email, "secreto123");
    }

    protected Session login(String email, String password) throws Exception {
        MvcResult r = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password))).andReturn();
        String json = r.getResponse().getContentAsString();
        return new Session(JsonPath.read(json, "$.data.accessToken"),
                ((Number) JsonPath.read(json, "$.data.user.id")).longValue(), email);
    }

    protected Session admin() throws Exception {
        return login("admin@test.mx", "Admin12345");
    }

    protected long createPost(Session s, String type, String title, String questionsJson) throws Exception {
        MvcResult r = mvc.perform(auth(post("/api/posts"), s).content("""
                {"type":"%s","title":"%s","description":"Descripción pública suficientemente larga",
                 "privateDetails":"Tiene una calcomanía de gato por dentro","categoryId":1,"zoneId":1,
                 "incidentDate":"%s","questions":%s}
                """.formatted(type, title, java.time.LocalDate.now(), questionsJson))).andReturn();
        return ((Number) JsonPath.read(r.getResponse().getContentAsString(), "$.data.id")).longValue();
    }

    protected MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder b, Session s) {
        return b.header("Authorization", "Bearer " + s.token()).contentType(MediaType.APPLICATION_JSON);
    }

    protected static long id(MvcResult r, String path) throws Exception {
        return ((Number) JsonPath.read(r.getResponse().getContentAsString(), path)).longValue();
    }
}
