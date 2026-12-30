package com.vitta.vittaBackend.storage;

import com.vitta.vittaBackend.storage.enums.ImageFolder;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.function.Consumer;

/** Fluxo da foto de uma entidade (usuário ou medicamento), mantendo o banco e o Cloudinary coerentes. */
@Service
public class PhotoService {

    private final StorageService storageService;

    public PhotoService(StorageService storageService) {
        this.storageService = storageService;
    }

    /**
     * Envia a nova foto, chama {@code save} com o novo {@code public_id} e só então apaga a antiga do Cloudinary.
     * Se {@code save} falhar, a foto recém-enviada é apagada; falha ao apagar a antiga só gera log.
     */
    public void replace(MultipartFile photo, ImageFolder folder, @Nullable String oldPublicId, Consumer<String> save) {
        String newPublicId = storageService.uploadImage(photo, folder);
        try {
            save.accept(newPublicId);
        } catch (RuntimeException e) {
            storageService.deleteImageQuietly(newPublicId);
            throw e;
        }

        if (oldPublicId != null) {
            storageService.deleteImageQuietly(oldPublicId);
        }
    }

    /**
     * Chama {@code save} com {@code null} e depois apaga a foto do Cloudinary. Sem foto, não faz nada.
     *
     * @return se havia foto
     */
    public boolean remove(@Nullable String publicId, Consumer<String> save) {
        if (publicId == null) {
            return false;
        }
        save.accept(null);
        storageService.deleteImageQuietly(publicId);
        return true;
    }

    /** URL assinada gerada a cada chamada (nunca guardada); {@code null} sem foto. */
    @Nullable
    public String url(@Nullable String publicId) {
        return publicId != null ? storageService.displayUrl(publicId) : null;
    }
}
