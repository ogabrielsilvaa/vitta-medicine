package com.vitta.vittaBackend.storage;

import com.vitta.vittaBackend.errorlog.ErrorLogService;
import com.vitta.vittaBackend.storage.enums.ImageFolder;

import com.cloudinary.Cloudinary;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.mockito.Mockito.mock;

/**
 * Usa a conta real do Cloudinary. Só roda quando CLOUDINARY_URL está definida (variável de ambiente ou .env).
 */
@Tag("integracao")
class CloudinaryStorageServiceIntegrationTest {

    private static Cloudinary cloudinary;
    private static CloudinaryStorageService storageService;
    private final HttpClient http = HttpClient.newHttpClient();

    @BeforeAll
    static void setUp() throws IOException {
        Optional<String> url = lerCloudinaryUrl();
        assumeTrue(url.isPresent(), "CLOUDINARY_URL não definida; teste de integração ignorado");
        cloudinary = new Cloudinary(url.get());
        cloudinary.config.secure = true;
        cloudinary.config.analytics = false;
        storageService = new CloudinaryStorageService(cloudinary, "vitta/test", mock(ErrorLogService.class));
    }

    @Test
    @DisplayName("Envia, exibe só pela URL assinada e exclui uma imagem no Cloudinary real")
    void shouldUploadDisplayAndDelete() throws Exception {
        String publicId = storageService.uploadImage(
                new MockMultipartFile("foto", "foto.png", "image/png", gerarPng()), ImageFolder.USERS);
        try {
            assertTrue(publicId.startsWith("vitta/test/users/"));

            assertEquals(200, status(storageService.displayUrl(publicId)));

            String urlSemAssinatura = cloudinary.url().secure(true).type("authenticated").generate(publicId);
            assertNotEquals(200, status(urlSemAssinatura));

            String urlPublica = cloudinary.url().secure(true).type("upload").generate(publicId);
            assertNotEquals(200, status(urlPublica));
        } finally {
            storageService.deleteImage(publicId);
        }
    }

    private int status(String url) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url)).GET().build();
        return http.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    private static byte[] gerarPng() throws IOException {
        BufferedImage imagem = new BufferedImage(20, 20, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        ImageIO.write(imagem, "png", saida);
        return saida.toByteArray();
    }

    private static Optional<String> lerCloudinaryUrl() throws IOException {
        String doAmbiente = System.getenv("CLOUDINARY_URL");
        if (doAmbiente != null && !doAmbiente.isBlank()) {
            return Optional.of(doAmbiente.trim());
        }
        Path env = Path.of(".env");
        if (!Files.exists(env)) {
            return Optional.empty();
        }
        return Files.readAllLines(env).stream()
                .map(String::trim)
                .filter(linha -> linha.startsWith("CLOUDINARY_URL="))
                .map(linha -> linha.substring("CLOUDINARY_URL=".length()).trim())
                .filter(valor -> !valor.isBlank())
                .findFirst();
    }
}
