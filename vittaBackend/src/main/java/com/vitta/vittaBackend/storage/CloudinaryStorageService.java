package com.vitta.vittaBackend.storage;

import com.cloudinary.Cloudinary;
import com.cloudinary.Transformation;
import com.vitta.vittaBackend.errorlog.ErrorLogService;
import com.vitta.vittaBackend.errorlog.enums.ErrorSource;
import com.vitta.vittaBackend.exception.BusinessRuleException;
import com.vitta.vittaBackend.exception.UnsupportedFileTypeException;
import com.vitta.vittaBackend.storage.enums.ImageFolder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Map;
import java.util.UUID;

@Service
public class CloudinaryStorageService implements StorageService {

    private static final Logger log = LoggerFactory.getLogger(CloudinaryStorageService.class);

    private static final String DELIVERY_TYPE = "authenticated";
    private static final String RESOURCE_TYPE = "image";
    private static final int MAX_STORED_SIDE = 1600;
    private static final int MAX_DISPLAYED_SIDE = 800;

    private static final byte[] JPEG_SIGNATURE = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
    private static final byte[] RIFF_SIGNATURE = "RIFF".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] WEBP_SIGNATURE = "WEBP".getBytes(StandardCharsets.US_ASCII);

    private final Cloudinary cloudinary;
    private final String rootFolder;
    private final ErrorLogService errorLogService;

    public CloudinaryStorageService(
            Cloudinary cloudinary,
            @Value("${storage.root-folder}") String rootFolder,
            ErrorLogService errorLogService) {
        this.cloudinary = cloudinary;
        this.rootFolder = rootFolder;
        this.errorLogService = errorLogService;
    }

    @Override
    public String uploadImage(MultipartFile file, ImageFolder folder) {
        byte[] content = readContent(file);
        validateFormat(content);

        String targetFolder = rootFolder + "/" + folder.getPath();
        Map<String, Object> options = Map.of(
                "public_id", targetFolder + "/" + UUID.randomUUID(),
                "asset_folder", targetFolder,
                "type", DELIVERY_TYPE,
                "resource_type", RESOURCE_TYPE,
                "overwrite", false,
                "transformation", new Transformation<>()
                        .width(MAX_STORED_SIDE).height(MAX_STORED_SIDE).crop("limit")
        );

        try {
            Map<?, ?> result = cloudinary.uploader().upload(content, options);
            String publicId = (String) result.get("public_id");
            log.debug("[FOTO] - Imagem enviada ao Cloudinary | folder={} publicId={}", folder, publicId);
            return publicId;
        } catch (IOException | RuntimeException e) {
            throw new IllegalStateException("Falha ao enviar a imagem para o Cloudinary", e);
        }
    }

    @Override
    public String displayUrl(String publicId) {
        return cloudinary.url()
                .secure(true)
                .signed(true)
                .type(DELIVERY_TYPE)
                .resourceType(RESOURCE_TYPE)
                .transformation(new Transformation<>()
                        .width(MAX_DISPLAYED_SIDE).height(MAX_DISPLAYED_SIDE).crop("limit")
                        .quality("auto").fetchFormat("auto"))
                .generate(publicId);
    }

    @Override
    public void deleteImage(String publicId) {
        Map<String, Object> options = Map.of(
                "type", DELIVERY_TYPE,
                "resource_type", RESOURCE_TYPE,
                "invalidate", true
        );

        try {
            Map<?, ?> result = cloudinary.uploader().destroy(publicId, options);
            if (!"ok".equals(result.get("result"))) {
                log.warn("[FOTO] - Imagem não foi excluída do Cloudinary | publicId={} result={}", publicId, result.get("result"));
            }
        } catch (IOException | RuntimeException e) {
            throw new IllegalStateException("Falha ao excluir a imagem do Cloudinary", e);
        }
    }

    @Override
    public void deleteImageQuietly(String publicId) {
        try {
            deleteImage(publicId);
        } catch (RuntimeException e) {
            log.warn("[FOTO] - Não foi possível excluir a imagem do Cloudinary | publicId={}", publicId, e);
            errorLogService.record(ErrorSource.PHOTO_DELETE, e);
        }
    }

    private byte[] readContent(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessRuleException("Nenhuma foto foi enviada.");
        }
        try {
            return file.getBytes();
        } catch (IOException e) {
            throw new IllegalStateException("Falha ao ler o arquivo enviado", e);
        }
    }

    private void validateFormat(byte[] content) {
        boolean jpeg = startsWith(content, JPEG_SIGNATURE, 0);
        boolean png = startsWith(content, PNG_SIGNATURE, 0);
        boolean webp = startsWith(content, RIFF_SIGNATURE, 0) && startsWith(content, WEBP_SIGNATURE, 8);

        if (!jpeg && !png && !webp) {
            throw new UnsupportedFileTypeException("Envie uma foto no formato JPG, PNG ou WebP.");
        }
    }

    private static boolean startsWith(byte[] content, byte[] signature, int offset) {
        if (content.length < offset + signature.length) {
            return false;
        }
        return Arrays.equals(content, offset, offset + signature.length, signature, 0, signature.length);
    }
}
