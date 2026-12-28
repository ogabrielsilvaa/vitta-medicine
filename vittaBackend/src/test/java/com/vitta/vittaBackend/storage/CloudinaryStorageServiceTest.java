package com.vitta.vittaBackend.storage;

import com.cloudinary.Cloudinary;
import com.cloudinary.Uploader;
import com.vitta.vittaBackend.errorlog.ErrorLogService;
import com.vitta.vittaBackend.errorlog.enums.ErrorSource;
import com.vitta.vittaBackend.exception.BusinessRuleException;
import com.vitta.vittaBackend.exception.UnsupportedFileTypeException;
import com.vitta.vittaBackend.storage.enums.ImageFolder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class CloudinaryStorageServiceTest {

    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10};
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0, 0};
    private static final byte[] WEBP = "RIFF\0\0\0\0WEBPVP8 ".getBytes(StandardCharsets.US_ASCII);

    private Cloudinary cloudinary;
    private Uploader uploader;
    private ErrorLogService errorLogService;
    private CloudinaryStorageService storageService;

    @BeforeEach
    void setUp() {
        cloudinary = spy(new Cloudinary("cloudinary://123456:segredo@nuvem-teste"));
        cloudinary.config.secure = true;
        cloudinary.config.analytics = false;
        uploader = mock(Uploader.class);
        doReturn(uploader).when(cloudinary).uploader();
        errorLogService = mock(ErrorLogService.class);
        storageService = new CloudinaryStorageService(cloudinary, "vitta/dev", errorLogService);
    }

    private static MockMultipartFile file(byte[] content) {
        return new MockMultipartFile("foto", "minha-foto.jpg", "image/jpeg", content);
    }

    @Test
    @DisplayName("Envia a imagem como privada, com public_id aleatório na pasta do ambiente, e devolve o public_id")
    void shouldUploadAsAuthenticated() throws IOException {
        when(uploader.upload(any(), anyMap())).thenReturn(Map.of("public_id", "vitta/dev/users/abc"));

        String publicId = storageService.uploadImage(file(JPEG), ImageFolder.USERS);

        assertEquals("vitta/dev/users/abc", publicId);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> opcoes = ArgumentCaptor.forClass(Map.class);
        verify(uploader).upload(eq(JPEG), opcoes.capture());
        assertEquals("authenticated", opcoes.getValue().get("type"));
        assertEquals("image", opcoes.getValue().get("resource_type"));
        assertEquals("vitta/dev/users", opcoes.getValue().get("asset_folder"));
        String publicIdGerado = (String) opcoes.getValue().get("public_id");
        assertTrue(publicIdGerado.matches("vitta/dev/users/[0-9a-f-]{36}"));
        assertFalse(publicIdGerado.contains("minha-foto"));
    }

    @Test
    @DisplayName("Aceita PNG e WebP")
    void shouldAcceptPngAndWebp() throws IOException {
        when(uploader.upload(any(), anyMap())).thenReturn(Map.of("public_id", "id"));

        assertDoesNotThrow(() -> storageService.uploadImage(file(PNG), ImageFolder.MEDICATIONS));
        assertDoesNotThrow(() -> storageService.uploadImage(file(WEBP), ImageFolder.MEDICATIONS));
        verify(uploader, times(2)).upload(any(), anyMap());
    }

    @Test
    @DisplayName("Recusa arquivo que não é JPG, PNG ou WebP, mesmo com extensão e Content-Type de imagem")
    void shouldRejectUnsupportedFormat() {
        MockMultipartFile pdf = file("%PDF-1.7 conteudo".getBytes(StandardCharsets.US_ASCII));

        UnsupportedFileTypeException ex = assertThrows(UnsupportedFileTypeException.class,
                () -> storageService.uploadImage(pdf, ImageFolder.USERS));

        assertEquals("Envie uma foto no formato JPG, PNG ou WebP.", ex.getMessage());
        verifyNoInteractions(uploader);
    }

    @Test
    @DisplayName("Recusa arquivo vazio")
    void shouldRejectEmptyFile() {
        assertThrows(BusinessRuleException.class,
                () -> storageService.uploadImage(file(new byte[0]), ImageFolder.USERS));
        verifyNoInteractions(uploader);
    }

    @Test
    @DisplayName("Falha do Cloudinary no envio vira IllegalStateException (500 genérico)")
    void shouldWrapUploadFailure() throws IOException {
        when(uploader.upload(any(), anyMap())).thenThrow(new IOException("timeout"));

        assertThrows(IllegalStateException.class,
                () -> storageService.uploadImage(file(JPEG), ImageFolder.USERS));
    }

    @Test
    @DisplayName("Gera URL https assinada, do tipo authenticated e redimensionada")
    void shouldGenerateSignedUrl() {
        String url = storageService.displayUrl("vitta/dev/users/abc");

        assertTrue(url.startsWith("https://res.cloudinary.com/nuvem-teste/image/authenticated/s--"), url);
        assertTrue(url.contains("c_limit,f_auto,h_800,q_auto,w_800"), url);
        assertTrue(url.endsWith("/vitta/dev/users/abc"), url);
    }

    @Test
    @DisplayName("Exclui a imagem como authenticated e invalida o cache do CDN")
    void shouldDeleteAsAuthenticated() throws IOException {
        when(uploader.destroy(any(), anyMap())).thenReturn(Map.of("result", "ok"));

        storageService.deleteImage("vitta/dev/users/abc");

        verify(uploader).destroy(eq("vitta/dev/users/abc"),
                eq(Map.of("type", "authenticated", "resource_type", "image", "invalidate", true)));
    }

    @Test
    @DisplayName("Falha do Cloudinary na exclusão vira IllegalStateException")
    void shouldWrapDeleteFailure() throws IOException {
        when(uploader.destroy(any(), anyMap())).thenThrow(new IOException("timeout"));

        assertThrows(IllegalStateException.class, () -> storageService.deleteImage("id"));
    }

    @Test
    @DisplayName("Na exclusão silenciosa, a falha do Cloudinary só gera aviso e não derruba a requisição")
    void shouldSwallowFailureWhenDeletingQuietly() throws IOException {
        when(uploader.destroy(any(), anyMap())).thenThrow(new IOException("timeout"));

        assertDoesNotThrow(() -> storageService.deleteImageQuietly("id"));
        verify(uploader).destroy(eq("id"), anyMap());
        verify(errorLogService).record(eq(ErrorSource.PHOTO_DELETE), any(IllegalStateException.class));
    }
}
