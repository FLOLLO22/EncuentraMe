package utez.edu.mx.encuentrame;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ImageUploadTest extends TestSupport {

    /** JPEG válido con un segmento APP1/EXIF insertado (simula metadatos con GPS). */
    private static byte[] jpegWithExif() throws Exception {
        BufferedImage img = new BufferedImage(40, 30, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "jpg", out);
        byte[] jpg = out.toByteArray();
        byte[] payload = "Exif\0\0GPS-SECRETO-19.4326N".getBytes(StandardCharsets.ISO_8859_1);
        int len = payload.length + 2;
        ByteArrayOutputStream res = new ByteArrayOutputStream();
        res.write(jpg, 0, 2);
        res.write(new byte[]{(byte) 0xFF, (byte) 0xE1, (byte) (len >> 8), (byte) len});
        res.write(payload);
        res.write(jpg, 2, jpg.length - 2);
        return res.toByteArray();
    }

    @Test
    void laImagenSeRecodificaSinMetadatosYSoloLaVenUsuariosAutorizados() throws Exception {
        Session author = newUser();
        long post = createPost(author, "FOUND", "Encontré una sudadera gris", "[]");
        byte[] original = jpegWithExif();
        assertTrue(new String(original, StandardCharsets.ISO_8859_1).contains("GPS-SECRETO"));

        var r = mvc.perform(multipart("/api/posts/" + post + "/images")
                        .file(new MockMultipartFile("file", "foto.jpg", "image/jpeg", original))
                        .header("Authorization", "Bearer " + author.token()))
                .andExpect(status().isCreated()).andReturn();
        long imageId = id(r, "$.data.images[0].id");

        Session viewer = newUser();
        byte[] served = mvc.perform(get("/api/images/" + imageId).header("Authorization", "Bearer " + viewer.token()))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/jpeg"))
                .andReturn().getResponse().getContentAsByteArray();
        String text = new String(served, StandardCharsets.ISO_8859_1);
        assertFalse(text.contains("GPS-SECRETO"), "los metadatos deben eliminarse");
        assertFalse(text.contains("Exif"), "no debe quedar segmento EXIF");

        mvc.perform(get("/api/images/" + imageId)).andExpect(status().isUnauthorized());
    }

    @Test
    void seRechazanArchivosQueNoSonImagenes() throws Exception {
        Session author = newUser();
        long post = createPost(author, "FOUND", "Encontré un cuaderno rojo", "[]");
        mvc.perform(multipart("/api/posts/" + post + "/images")
                        .file(new MockMultipartFile("file", "virus.jpg", "image/jpeg", "<script>alert(1)</script>".getBytes()))
                        .header("Authorization", "Bearer " + author.token()))
                .andExpect(status().isBadRequest());
        Session other = newUser();
        mvc.perform(multipart("/api/posts/" + post + "/images")
                        .file(new MockMultipartFile("file", "a.jpg", "image/jpeg", jpegWithExif()))
                        .header("Authorization", "Bearer " + other.token()))
                .andExpect(status().isNotFound());
    }

    @Test
    void subirSinArchivoResponde400ConMensajeClaro() throws Exception {
        Session author = newUser();
        long post = createPost(author, "FOUND", "Encontré unas llaves", "[]");
        mvc.perform(multipart("/api/posts/" + post + "/images").header("Authorization", "Bearer " + author.token()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Falta un dato obligatorio en la solicitud"));
    }
}
