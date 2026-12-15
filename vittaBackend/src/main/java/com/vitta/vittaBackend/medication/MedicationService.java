package com.vitta.vittaBackend.medication;

import com.vitta.vittaBackend.exception.ConflictException;
import com.vitta.vittaBackend.exception.ResourceNotFoundException;
import com.vitta.vittaBackend.medication.dto.MedicationDTORequest;
import com.vitta.vittaBackend.medication.dto.MedicationDTOResponse;
import com.vitta.vittaBackend.medication.dto.MedicationSummaryDTOResponse;
import com.vitta.vittaBackend.medication.dto.MedicationUpdateDTORequest;
import com.vitta.vittaBackend.medication.enums.MedicationStatus;
import com.vitta.vittaBackend.storage.StorageService;
import com.vitta.vittaBackend.storage.enums.ImageFolder;
import com.vitta.vittaBackend.treatment.TreatmentRepository;
import com.vitta.vittaBackend.treatment.enums.TreatmentStatus;
import com.vitta.vittaBackend.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

import static com.vitta.vittaBackend.shared.TextNormalizer.trimToNull;

/**
 * Regras da biblioteca de medicamentos do usuário: cadastro, edição, exclusão lógica e foto.
 * Todas as operações por id atuam só sobre medicamento {@code ACTIVE} do próprio usuário.
 */
@Service
public class MedicationService {

    private static final Logger log = LoggerFactory.getLogger(MedicationService.class);

    private final MedicationRepository medicationRepository;
    private final TreatmentRepository treatmentRepository;
    private final UserRepository userRepository;
    private final StorageService storageService;

    public MedicationService(
            MedicationRepository medicationRepository,
            TreatmentRepository treatmentRepository,
            UserRepository userRepository,
            StorageService storageService) {
        this.medicationRepository = medicationRepository;
        this.treatmentRepository = treatmentRepository;
        this.userRepository = userRepository;
        this.storageService = storageService;
    }

    public List<MedicationDTOResponse> list(Integer userId) {
        return medicationRepository.findAllByUserIdAndStatusOrderByName(userId, MedicationStatus.ACTIVE)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public MedicationDTOResponse get(Integer medicationId, Integer userId) {
        return toResponse(findActive(medicationId, userId));
    }

    /** @throws ConflictException se o usuário já tiver um medicamento ativo com o mesmo nome */
    public MedicationDTOResponse create(Integer userId, MedicationDTORequest request) {
        String name = request.name().trim();
        if (medicationRepository.existsByUserIdAndStatusAndNameIgnoreCase(userId, MedicationStatus.ACTIVE, name)) {
            throw nameInUse();
        }

        Medication medication = new Medication();
        medication.setName(name);
        medication.setActiveIngredient(trimToNull(request.activeIngredient()));
        medication.setManufacturer(trimToNull(request.manufacturer()));
        medication.setUnitOfMeasure(request.unitOfMeasure());
        medication.setUser(userRepository.getReferenceById(userId));

        Medication saved = medicationRepository.save(medication);
        log.info("[MEDICAMENTO] - Medicamento criado | medicationId={}", saved.getId());
        return toResponse(saved);
    }

    /**
     * Atualização parcial: só altera os campos enviados (não nulos).
     *
     * @throws ConflictException se o novo nome já for de outro medicamento ativo do usuário
     */
    public MedicationDTOResponse update(Integer medicationId, Integer userId, MedicationUpdateDTORequest request) {
        Medication medication = findActive(medicationId, userId);

        if (request.name() != null) {
            String name = request.name().trim();
            if (medicationRepository.existsByUserIdAndStatusAndNameIgnoreCaseAndIdNot(
                    userId, MedicationStatus.ACTIVE, name, medicationId)) {
                throw nameInUse();
            }
            medication.setName(name);
        }
        if (request.activeIngredient() != null) {
            medication.setActiveIngredient(trimToNull(request.activeIngredient()));
        }
        if (request.manufacturer() != null) {
            medication.setManufacturer(trimToNull(request.manufacturer()));
        }
        if (request.unitOfMeasure() != null) {
            medication.setUnitOfMeasure(request.unitOfMeasure());
        }

        Medication saved = medicationRepository.save(medication);
        log.debug("[MEDICAMENTO] - Medicamento atualizado | medicationId={}", medicationId);
        return toResponse(saved);
    }

    /**
     * Exclusão lógica: o medicamento fica {@code INACTIVE} e mantém a foto.
     *
     * @throws ConflictException se o medicamento estiver num tratamento ativo
     */
    public void delete(Integer medicationId, Integer userId) {
        Medication medication = findActive(medicationId, userId);

        if (treatmentRepository.existsByMedicationIdAndStatus(medicationId, TreatmentStatus.ACTIVE)) {
            throw new ConflictException("Este medicamento está em um tratamento ativo. Encerre ou exclua o tratamento antes de excluir o medicamento.");
        }

        medication.setStatus(MedicationStatus.INACTIVE);
        medicationRepository.save(medication);
        log.info("[MEDICAMENTO] - Medicamento excluído | medicationId={}", medicationId);
    }

    /**
     * Envia a nova foto, salva o novo {@code public_id} e só então apaga a antiga do Cloudinary.
     * Se salvar falhar, a foto recém-enviada é apagada; falha ao apagar a antiga só gera log.
     */
    public MedicationDTOResponse updatePhoto(Integer medicationId, Integer userId, MultipartFile photo) {
        Medication medication = findActive(medicationId, userId);
        String oldPublicId = medication.getPhotoPublicId();

        String newPublicId = storageService.uploadImage(photo, ImageFolder.MEDICATIONS);
        medication.setPhotoPublicId(newPublicId);
        try {
            medicationRepository.save(medication);
        } catch (RuntimeException e) {
            storageService.deleteImageQuietly(newPublicId);
            throw e;
        }

        if (oldPublicId != null) {
            storageService.deleteImageQuietly(oldPublicId);
        }
        log.debug("[MEDICAMENTO] - Foto atualizada | medicationId={}", medicationId);
        return toResponse(medication);
    }

    /** Remove a foto e a apaga do Cloudinary. Sem foto, não faz nada. */
    public void removePhoto(Integer medicationId, Integer userId) {
        Medication medication = findActive(medicationId, userId);
        String publicId = medication.getPhotoPublicId();
        if (publicId == null) {
            return;
        }

        medication.setPhotoPublicId(null);
        medicationRepository.save(medication);
        storageService.deleteImageQuietly(publicId);
        log.debug("[MEDICAMENTO] - Foto removida | medicationId={}", medicationId);
    }

    /** Resumo para as respostas de outras entidades; {@code null} se não houver medicamento. */
    public MedicationSummaryDTOResponse toSummary(Medication medication) {
        if (medication == null) {
            return null;
        }
        return MedicationSummaryDTOResponse.of(medication, photoUrl(medication));
    }

    private MedicationDTOResponse toResponse(Medication medication) {
        return MedicationDTOResponse.of(medication, photoUrl(medication));
    }

    /** URL assinada gerada a cada resposta (nunca guardada). */
    private String photoUrl(Medication medication) {
        return medication.getPhotoPublicId() != null
                ? storageService.displayUrl(medication.getPhotoPublicId())
                : null;
    }

    private Medication findActive(Integer medicationId, Integer userId) {
        return medicationRepository.findByIdAndUserIdAndStatus(medicationId, userId, MedicationStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("Medicamento não encontrado."));
    }

    private static ConflictException nameInUse() {
        return new ConflictException("Você já tem um medicamento com este nome.");
    }
}
