package com.vitta.vittaBackend.storage;

import com.vitta.vittaBackend.storage.enums.ImageFolder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PhotoServiceTest {

    private static final MockMultipartFile PHOTO = new MockMultipartFile("photo", "foto.jpg", "image/jpeg", new byte[]{1});

    @Mock
    private StorageService storageService;

    @Mock
    private Consumer<String> save;

    @InjectMocks
    private PhotoService photoService;

    @Test
    @DisplayName("Troca: envia, salva e só depois apaga a antiga")
    void shouldUploadSaveAndThenDeleteOld() {
        when(storageService.uploadImage(PHOTO, ImageFolder.USERS)).thenReturn("nova");

        photoService.replace(PHOTO, ImageFolder.USERS, "antiga", save);

        var order = inOrder(storageService, save);
        order.verify(storageService).uploadImage(PHOTO, ImageFolder.USERS);
        order.verify(save).accept("nova");
        order.verify(storageService).deleteImageQuietly("antiga");
    }

    @Test
    @DisplayName("Primeira foto: não apaga nada")
    void shouldNotDeleteWhenThereWasNoPhoto() {
        when(storageService.uploadImage(PHOTO, ImageFolder.MEDICATIONS)).thenReturn("nova");

        photoService.replace(PHOTO, ImageFolder.MEDICATIONS, null, save);

        verify(save).accept("nova");
        verifyNoMoreInteractions(storageService);
    }

    @Test
    @DisplayName("Falha ao salvar apaga a foto recém-enviada, mantém a antiga e repassa o erro")
    void shouldDeleteUploadedPhotoWhenSaveFails() {
        RuntimeException failure = new RuntimeException("banco fora do ar");
        when(storageService.uploadImage(PHOTO, ImageFolder.USERS)).thenReturn("nova");
        doThrow(failure).when(save).accept("nova");

        RuntimeException thrown = assertThrows(RuntimeException.class,
                () -> photoService.replace(PHOTO, ImageFolder.USERS, "antiga", save));

        assertSame(failure, thrown);
        verify(storageService).deleteImageQuietly("nova");
        verify(storageService, never()).deleteImageQuietly("antiga");
    }

    @Test
    @DisplayName("Remoção: salva sem foto e só depois apaga")
    void shouldSaveNullAndThenDelete() {
        assertTrue(photoService.remove("atual", save));

        var order = inOrder(storageService, save);
        order.verify(save).accept(null);
        order.verify(storageService).deleteImageQuietly("atual");
    }

    @Test
    @DisplayName("Sem foto: a remoção não faz nada e a URL é nula")
    void shouldDoNothingWithoutPhoto() {
        assertFalse(photoService.remove(null, save));
        assertNull(photoService.url(null));

        verifyNoInteractions(storageService, save);
    }
}
