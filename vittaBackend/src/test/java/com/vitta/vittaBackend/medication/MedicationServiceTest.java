package com.vitta.vittaBackend.medication;

import com.vitta.vittaBackend.exception.ConflictException;
import com.vitta.vittaBackend.exception.ResourceNotFoundException;
import com.vitta.vittaBackend.medication.dto.MedicationDTORequest;
import com.vitta.vittaBackend.medication.dto.MedicationDTOResponse;
import com.vitta.vittaBackend.medication.dto.MedicationSummaryDTOResponse;
import com.vitta.vittaBackend.medication.dto.MedicationUpdateDTORequest;
import com.vitta.vittaBackend.medication.enums.MedicationStatus;
import com.vitta.vittaBackend.medication.enums.UnitOfMeasure;
import com.vitta.vittaBackend.storage.StorageService;
import com.vitta.vittaBackend.storage.enums.ImageFolder;
import com.vitta.vittaBackend.treatment.TreatmentRepository;
import com.vitta.vittaBackend.treatment.enums.TreatmentStatus;
import com.vitta.vittaBackend.user.User;
import com.vitta.vittaBackend.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MedicationServiceTest {

    private static final Integer USER_ID = 1;
    private static final Integer MEDICATION_ID = 10;

    @Mock
    private MedicationRepository medicationRepository;

    @Mock
    private TreatmentRepository treatmentRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private StorageService storageService;

    @InjectMocks
    private MedicationService medicationService;

    private User user;
    private Medication medication;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(USER_ID);

        medication = new Medication();
        medication.setId(MEDICATION_ID);
        medication.setName("Losartana");
        medication.setActiveIngredient("Losartana potássica");
        medication.setManufacturer("EMS");
        medication.setUnitOfMeasure(UnitOfMeasure.TABLETS);
        medication.setStatus(MedicationStatus.ACTIVE);
        medication.setUser(user);
    }

    private void givenActiveMedication() {
        when(medicationRepository.findByIdAndUserIdAndStatus(MEDICATION_ID, USER_ID, MedicationStatus.ACTIVE))
                .thenReturn(Optional.of(medication));
    }

    private void givenSaveReturnsArgument() {
        when(medicationRepository.save(any(Medication.class))).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    @DisplayName("Deve cadastrar medicamento com textos sem espaços nas pontas e opcionais em branco como vazios")
    void shouldCreateMedication() {
        MedicationDTORequest request = new MedicationDTORequest("  Dipirona ", "   ", null, UnitOfMeasure.DROPS);
        when(medicationRepository.existsByUserIdAndStatusAndNameIgnoreCase(USER_ID, MedicationStatus.ACTIVE, "Dipirona"))
                .thenReturn(false);
        when(userRepository.getReferenceById(USER_ID)).thenReturn(user);
        givenSaveReturnsArgument();

        MedicationDTOResponse response = medicationService.create(USER_ID, request);

        ArgumentCaptor<Medication> saved = ArgumentCaptor.forClass(Medication.class);
        verify(medicationRepository).save(saved.capture());
        assertEquals("Dipirona", saved.getValue().getName());
        assertNull(saved.getValue().getActiveIngredient());
        assertNull(saved.getValue().getManufacturer());
        assertEquals(UnitOfMeasure.DROPS, saved.getValue().getUnitOfMeasure());
        assertEquals(MedicationStatus.ACTIVE, saved.getValue().getStatus());
        assertSame(user, saved.getValue().getUser());
        assertEquals("Dipirona", response.name());
        assertNull(response.photoUrl());
    }

    @Test
    @DisplayName("Não deve cadastrar medicamento com nome igual ao de outro ativo do usuário")
    void shouldRejectDuplicateNameOnCreate() {
        MedicationDTORequest request = new MedicationDTORequest("losartana", null, null, UnitOfMeasure.TABLETS);
        when(medicationRepository.existsByUserIdAndStatusAndNameIgnoreCase(USER_ID, MedicationStatus.ACTIVE, "losartana"))
                .thenReturn(true);

        ConflictException ex = assertThrows(ConflictException.class, () -> medicationService.create(USER_ID, request));
        assertEquals("Você já tem um medicamento com este nome.", ex.getMessage());
        verify(medicationRepository, never()).save(any());
    }

    @Test
    @DisplayName("Deve listar os medicamentos ativos do usuário com a URL da foto")
    void shouldListActiveMedications() {
        medication.setPhotoPublicId("vitta/dev/medications/abc");
        when(medicationRepository.findAllByUserIdAndStatusOrderByName(USER_ID, MedicationStatus.ACTIVE))
                .thenReturn(List.of(medication));
        when(storageService.displayUrl("vitta/dev/medications/abc")).thenReturn("https://url/abc");

        List<MedicationDTOResponse> result = medicationService.list(USER_ID);

        assertEquals(1, result.size());
        assertEquals("Losartana", result.get(0).name());
        assertEquals("https://url/abc", result.get(0).photoUrl());
    }

    @Test
    @DisplayName("Deve buscar medicamento ativo do usuário pelo id")
    void shouldGetMedication() {
        givenActiveMedication();

        MedicationDTOResponse response = medicationService.get(MEDICATION_ID, USER_ID);

        assertEquals(MEDICATION_ID, response.id());
        assertEquals(UnitOfMeasure.TABLETS, response.unitOfMeasure());
    }

    @Test
    @DisplayName("Deve dar 404 para medicamento inexistente, excluído ou de outro usuário")
    void shouldThrowWhenMedicationNotFound() {
        when(medicationRepository.findByIdAndUserIdAndStatus(MEDICATION_ID, USER_ID, MedicationStatus.ACTIVE))
                .thenReturn(Optional.empty());

        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> medicationService.get(MEDICATION_ID, USER_ID));
        assertEquals("Medicamento não encontrado.", ex.getMessage());
    }

    @Test
    @DisplayName("Deve atualizar só os campos enviados")
    void shouldUpdateOnlySentFields() {
        givenActiveMedication();
        givenSaveReturnsArgument();
        MedicationUpdateDTORequest request = new MedicationUpdateDTORequest(null, null, " Medley ", UnitOfMeasure.MG);

        MedicationDTOResponse response = medicationService.update(MEDICATION_ID, USER_ID, request);

        assertEquals("Losartana", response.name());
        assertEquals("Losartana potássica", response.activeIngredient());
        assertEquals("Medley", response.manufacturer());
        assertEquals(UnitOfMeasure.MG, response.unitOfMeasure());
        verify(medicationRepository, never()).existsByUserIdAndStatusAndNameIgnoreCaseAndIdNot(any(), any(), any(), any());
    }

    @Test
    @DisplayName("Deve apagar princípio ativo e laboratório enviados em branco na atualização")
    void shouldClearOptionalFieldsSentBlank() {
        givenActiveMedication();
        givenSaveReturnsArgument();
        MedicationUpdateDTORequest request = new MedicationUpdateDTORequest(null, "", "  ", null);

        MedicationDTOResponse response = medicationService.update(MEDICATION_ID, USER_ID, request);

        assertNull(response.activeIngredient());
        assertNull(response.manufacturer());
    }

    @Test
    @DisplayName("Deve renomear quando o novo nome não é de outro medicamento ativo")
    void shouldRenameMedication() {
        givenActiveMedication();
        givenSaveReturnsArgument();
        when(medicationRepository.existsByUserIdAndStatusAndNameIgnoreCaseAndIdNot(
                USER_ID, MedicationStatus.ACTIVE, "Losartana 50mg", MEDICATION_ID)).thenReturn(false);

        MedicationDTOResponse response = medicationService.update(MEDICATION_ID, USER_ID,
                new MedicationUpdateDTORequest(" Losartana 50mg ", null, null, null));

        assertEquals("Losartana 50mg", response.name());
    }

    @Test
    @DisplayName("Não deve renomear para o nome de outro medicamento ativo do usuário")
    void shouldRejectDuplicateNameOnUpdate() {
        givenActiveMedication();
        when(medicationRepository.existsByUserIdAndStatusAndNameIgnoreCaseAndIdNot(
                USER_ID, MedicationStatus.ACTIVE, "Dipirona", MEDICATION_ID)).thenReturn(true);

        assertThrows(ConflictException.class, () -> medicationService.update(MEDICATION_ID, USER_ID,
                new MedicationUpdateDTORequest("Dipirona", null, null, null)));
        verify(medicationRepository, never()).save(any());
    }

    @Test
    @DisplayName("Deve excluir logicamente o medicamento sem tratamento ativo, mantendo a foto")
    void shouldDeactivateMedication() {
        medication.setPhotoPublicId("vitta/dev/medications/abc");
        givenActiveMedication();
        when(treatmentRepository.existsByMedicationIdAndStatus(MEDICATION_ID, TreatmentStatus.ACTIVE)).thenReturn(false);

        medicationService.delete(MEDICATION_ID, USER_ID);

        assertEquals(MedicationStatus.INACTIVE, medication.getStatus());
        assertEquals("vitta/dev/medications/abc", medication.getPhotoPublicId());
        verify(medicationRepository).save(medication);
        verify(storageService, never()).deleteImageQuietly(any());
    }

    @Test
    @DisplayName("Não deve excluir medicamento que está em tratamento ativo")
    void shouldRejectDeleteWhenInActiveTreatment() {
        givenActiveMedication();
        when(treatmentRepository.existsByMedicationIdAndStatus(MEDICATION_ID, TreatmentStatus.ACTIVE)).thenReturn(true);

        ConflictException ex = assertThrows(ConflictException.class,
                () -> medicationService.delete(MEDICATION_ID, USER_ID));
        assertEquals("Este medicamento está em um tratamento ativo. Encerre ou exclua o tratamento antes de excluir o medicamento.",
                ex.getMessage());
        assertEquals(MedicationStatus.ACTIVE, medication.getStatus());
        verify(medicationRepository, never()).save(any());
    }

    @Test
    @DisplayName("Deve dar 404 ao excluir medicamento inexistente ou de outro usuário")
    void shouldThrowWhenDeletingMissingMedication() {
        when(medicationRepository.findByIdAndUserIdAndStatus(MEDICATION_ID, USER_ID, MedicationStatus.ACTIVE))
                .thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> medicationService.delete(MEDICATION_ID, USER_ID));
        verify(medicationRepository, never()).save(any());
    }

    @Test
    @DisplayName("Deve trocar a foto, salvar o novo public_id e apagar a antiga")
    void shouldReplacePhotoAndDeleteOld() {
        medication.setPhotoPublicId("vitta/dev/medications/antiga");
        MockMultipartFile photo = new MockMultipartFile("photo", "foto.jpg", "image/jpeg", new byte[]{1});
        givenActiveMedication();
        when(storageService.uploadImage(photo, ImageFolder.MEDICATIONS)).thenReturn("vitta/dev/medications/nova");
        when(storageService.displayUrl("vitta/dev/medications/nova")).thenReturn("https://url/nova");

        MedicationDTOResponse response = medicationService.updatePhoto(MEDICATION_ID, USER_ID, photo);

        assertEquals("vitta/dev/medications/nova", medication.getPhotoPublicId());
        assertEquals("https://url/nova", response.photoUrl());
        var order = inOrder(medicationRepository, storageService);
        order.verify(medicationRepository).save(medication);
        order.verify(storageService).deleteImageQuietly("vitta/dev/medications/antiga");
    }


    @Test
    @DisplayName("Se salvar a foto nova falhar, apaga a imagem recém-enviada e mantém a antiga")
    void shouldDeleteUploadedPhotoWhenSaveFails() {
        medication.setPhotoPublicId("vitta/dev/medications/antiga");
        MockMultipartFile photo = new MockMultipartFile("photo", "foto.jpg", "image/jpeg", new byte[]{1});
        givenActiveMedication();
        when(storageService.uploadImage(photo, ImageFolder.MEDICATIONS)).thenReturn("vitta/dev/medications/nova");
        when(medicationRepository.save(medication)).thenThrow(new RuntimeException("banco fora"));

        assertThrows(RuntimeException.class, () -> medicationService.updatePhoto(MEDICATION_ID, USER_ID, photo));
        verify(storageService).deleteImageQuietly("vitta/dev/medications/nova");
        verify(storageService, never()).deleteImageQuietly("vitta/dev/medications/antiga");
    }

    @Test
    @DisplayName("Deve remover a foto e apagá-la do Cloudinary")
    void shouldRemovePhoto() {
        medication.setPhotoPublicId("vitta/dev/medications/abc");
        givenActiveMedication();

        medicationService.removePhoto(MEDICATION_ID, USER_ID);

        assertNull(medication.getPhotoPublicId());
        verify(medicationRepository).save(medication);
        verify(storageService).deleteImageQuietly("vitta/dev/medications/abc");
    }

    @Test
    @DisplayName("Remover foto de medicamento sem foto não faz nada")
    void shouldDoNothingWhenRemovingMissingPhoto() {
        givenActiveMedication();

        medicationService.removePhoto(MEDICATION_ID, USER_ID);

        verify(medicationRepository, never()).save(any());
        verifyNoInteractions(storageService);
    }

    @Test
    @DisplayName("Resumo traz id, nome, unidade e URL da foto; sem medicamento, devolve null")
    void shouldBuildSummary() {
        medication.setPhotoPublicId("vitta/dev/medications/abc");
        when(storageService.displayUrl("vitta/dev/medications/abc")).thenReturn("https://url/abc");

        MedicationSummaryDTOResponse summary = medicationService.toSummary(medication);

        assertEquals(new MedicationSummaryDTOResponse(MEDICATION_ID, "Losartana", medication.getUnitOfMeasure(), "https://url/abc"), summary);
        assertNull(medicationService.toSummary(null));
    }
}
