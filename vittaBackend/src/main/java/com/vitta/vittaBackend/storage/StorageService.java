package com.vitta.vittaBackend.storage;

import com.vitta.vittaBackend.storage.enums.ImageFolder;

import org.springframework.web.multipart.MultipartFile;

public interface StorageService {

    /**
     * Valida e envia a imagem, devolvendo o identificador que deve ser salvo no banco.
     */
    String uploadImage(MultipartFile file, ImageFolder folder);

    /**
     * Gera a URL de exibição da imagem. A URL é assinada e não deve ser salva no banco.
     */
    String displayUrl(String publicId);

    void deleteImage(String publicId);

    /** Como {@link #deleteImage}, mas a falha só gera aviso no log, sem derrubar a requisição (D29). */
    void deleteImageQuietly(String publicId);
}
