package com.vitta.vittaBackend.user;

import com.vitta.vittaBackend.auth.RefreshTokenService;
import com.vitta.vittaBackend.exception.BusinessRuleException;
import com.vitta.vittaBackend.exception.ConflictException;
import com.vitta.vittaBackend.exception.ResourceNotFoundException;
import com.vitta.vittaBackend.security.Role;
import com.vitta.vittaBackend.security.RoleRepository;
import com.vitta.vittaBackend.security.enums.RoleName;
import com.vitta.vittaBackend.storage.PhotoService;
import com.vitta.vittaBackend.storage.StorageService;
import com.vitta.vittaBackend.storage.enums.ImageFolder;
import com.vitta.vittaBackend.user.dto.UserDTORequest;
import com.vitta.vittaBackend.user.dto.UserDTOResponse;
import com.vitta.vittaBackend.user.dto.UserPasswordUpdateDTORequest;
import com.vitta.vittaBackend.user.dto.UserUpdateDTORequest;
import com.vitta.vittaBackend.user.enums.UserStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private RoleRepository roleRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private StorageService storageService;

    @Mock
    private RefreshTokenService refreshTokenService;

    private static final UUID SESSION_ID = UUID.fromString("7f8e9d0c-1b2a-4c3d-9e8f-0a1b2c3d4e5f");

    private UserService userService;

    private User user;
    private Role customerRole;

    @BeforeEach
    void setUp() {
        userService = new UserService(userRepository, roleRepository, passwordEncoder, new PhotoService(storageService), refreshTokenService);

        customerRole = new Role(RoleName.ROLE_CUSTOMER);
        customerRole.setId(1L);

        user = new User();
        user.setId(1);
        user.setName("João Silva");
        user.setEmail("joao@email.com");
        user.setPassword("hashAtual");
        user.setPhone("11999999999");
        user.setStatus(UserStatus.ACTIVE);
        user.setRoles(new ArrayList<>(List.of(customerRole)));
    }

    private void givenActiveUser() {
        when(userRepository.findByIdAndStatus(1, UserStatus.ACTIVE)).thenReturn(Optional.of(user));
    }

    private void givenSaveReturnsArgument() {
        when(userRepository.save(any(User.class))).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    @DisplayName("Deve cadastrar usuário novo com e-mail normalizado, telefone só com dígitos e senha criptografada")
    void shouldRegisterNewUser() {
        UserDTORequest request = new UserDTORequest(" Maria ", "(11) 98888-7777", "  Maria@Email.com ", "senha1234");
        when(userRepository.findByEmail("maria@email.com")).thenReturn(Optional.empty());
        when(roleRepository.findByName(RoleName.ROLE_CUSTOMER)).thenReturn(Optional.of(customerRole));
        when(passwordEncoder.encode("senha1234")).thenReturn("hashNovo");
        givenSaveReturnsArgument();

        UserDTOResponse response = userService.register(request);

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertEquals("maria@email.com", saved.getValue().getEmail());
        assertEquals("Maria", saved.getValue().getName());
        assertEquals("11988887777", saved.getValue().getPhone());
        assertEquals("hashNovo", saved.getValue().getPassword());
        assertEquals(UserStatus.ACTIVE, saved.getValue().getStatus());
        assertEquals(List.of(customerRole), saved.getValue().getRoles());
        assertEquals("maria@email.com", response.email());
        assertNull(response.photoUrl());
    }

    @Test
    @DisplayName("Deve recusar cadastro com e-mail de conta ativa, mesmo digitado com maiúsculas")
    void shouldRejectRegisterWithActiveEmail() {
        UserDTORequest request = new UserDTORequest("João", "11999999999", " Joao@Email.com ", "senha1234");
        when(userRepository.findByEmail("joao@email.com")).thenReturn(Optional.of(user));

        assertThrows(ConflictException.class, () -> userService.register(request));
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    @DisplayName("Deve reativar conta inativa com os dados do novo cadastro, mantendo foto e roles")
    void shouldReactivateInactiveAccount() {
        user.setStatus(UserStatus.INACTIVE);
        user.setPhotoPublicId("vitta/dev/users/antiga");
        UserDTORequest request = new UserDTORequest("João Novo", "11 3333-4444", "joao@email.com", "novaSenha123");
        when(userRepository.findByEmail("joao@email.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.encode("novaSenha123")).thenReturn("hashNovo");
        when(storageService.displayUrl("vitta/dev/users/antiga")).thenReturn("https://url/antiga");
        givenSaveReturnsArgument();

        UserDTOResponse response = userService.register(request);

        assertEquals(UserStatus.ACTIVE, user.getStatus());
        assertEquals("João Novo", user.getName());
        assertEquals("1133334444", user.getPhone());
        assertEquals("hashNovo", user.getPassword());
        assertEquals("vitta/dev/users/antiga", user.getPhotoPublicId());
        assertEquals(List.of(customerRole), user.getRoles());
        assertEquals(1, response.id());
        verify(roleRepository, never()).findByName(any());
    }

    @Test
    @DisplayName("Deve buscar o perfil com a URL da foto")
    void shouldGetProfileWithPhotoUrl() {
        user.setPhotoPublicId("vitta/dev/users/abc");
        givenActiveUser();
        when(storageService.displayUrl("vitta/dev/users/abc")).thenReturn("https://url/abc");

        UserDTOResponse response = userService.getProfile(1);

        assertEquals(new UserDTOResponse(1, "João Silva", "11999999999", "joao@email.com", "https://url/abc"), response);
    }

    @Test
    @DisplayName("Deve falhar ao buscar perfil de usuário inexistente ou inativo")
    void shouldFailGetProfileWhenNotActive() {
        when(userRepository.findByIdAndStatus(99, UserStatus.ACTIVE)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> userService.getProfile(99));
    }

    @Test
    @DisplayName("Deve atualizar só os campos enviados no perfil")
    void shouldUpdateOnlySentFields() {
        givenActiveUser();
        givenSaveReturnsArgument();

        UserDTOResponse response = userService.updateProfile(1, new UserUpdateDTORequest(null, "(21) 97777-6666"));

        assertEquals("João Silva", response.name());
        assertEquals("21977776666", response.phone());
    }

    @Test
    @DisplayName("Deve trocar a senha e encerrar só as outras sessões")
    void shouldChangePasswordAndRevokeOtherSessions() {
        givenActiveUser();
        when(passwordEncoder.matches("senhaAtual", "hashAtual")).thenReturn(true);
        when(passwordEncoder.encode("novaSenha123")).thenReturn("hashNovo");

        userService.changePassword(1, SESSION_ID, new UserPasswordUpdateDTORequest("senhaAtual", "novaSenha123"));

        assertEquals("hashNovo", user.getPassword());
        verify(userRepository).save(user);
        verify(refreshTokenService).revokeAllExcept(1, SESSION_ID);
    }

    @Test
    @DisplayName("Deve recusar troca de senha com senha atual errada, sem encerrar sessões")
    void shouldRejectChangePasswordWithWrongCurrent() {
        givenActiveUser();
        when(passwordEncoder.matches("errada", "hashAtual")).thenReturn(false);

        assertThrows(BusinessRuleException.class,
                () -> userService.changePassword(1, SESSION_ID, new UserPasswordUpdateDTORequest("errada", "novaSenha123")));
        assertEquals("hashAtual", user.getPassword());
        verify(userRepository, never()).save(any(User.class));
        verifyNoInteractions(refreshTokenService);
    }

    @Test
    @DisplayName("Deve inativar a conta mantendo a foto e encerrar todas as sessões")
    void shouldDeactivateAccountKeepingPhoto() {
        user.setPhotoPublicId("vitta/dev/users/abc");
        givenActiveUser();

        userService.deactivate(1);

        assertEquals(UserStatus.INACTIVE, user.getStatus());
        assertEquals("vitta/dev/users/abc", user.getPhotoPublicId());
        verify(userRepository).save(user);
        verify(storageService, never()).deleteImageQuietly(any());
        verify(refreshTokenService).revokeAll(1);
    }

    @Test
    @DisplayName("Deve trocar a foto, salvar o novo public_id e apagar a antiga")
    void shouldReplacePhotoAndDeleteOld() {
        user.setPhotoPublicId("vitta/dev/users/antiga");
        MockMultipartFile photo = new MockMultipartFile("photo", "foto.jpg", "image/jpeg", new byte[]{1});
        givenActiveUser();
        when(storageService.uploadImage(photo, ImageFolder.USERS)).thenReturn("vitta/dev/users/nova");
        when(storageService.displayUrl("vitta/dev/users/nova")).thenReturn("https://url/nova");

        UserDTOResponse response = userService.updatePhoto(1, photo);

        assertEquals("vitta/dev/users/nova", user.getPhotoPublicId());
        assertEquals("https://url/nova", response.photoUrl());
        var order = inOrder(userRepository, storageService);
        order.verify(userRepository).save(user);
        order.verify(storageService).deleteImageQuietly("vitta/dev/users/antiga");
    }


    @Test
    @DisplayName("Se salvar a foto nova falhar, apaga a imagem recém-enviada e mantém a antiga")
    void shouldDeleteUploadedPhotoWhenSaveFails() {
        user.setPhotoPublicId("vitta/dev/users/antiga");
        MockMultipartFile photo = new MockMultipartFile("photo", "foto.jpg", "image/jpeg", new byte[]{1});
        givenActiveUser();
        when(storageService.uploadImage(photo, ImageFolder.USERS)).thenReturn("vitta/dev/users/nova");
        when(userRepository.save(user)).thenThrow(new RuntimeException("banco fora"));

        assertThrows(RuntimeException.class, () -> userService.updatePhoto(1, photo));
        verify(storageService).deleteImageQuietly("vitta/dev/users/nova");
        verify(storageService, never()).deleteImageQuietly("vitta/dev/users/antiga");
    }

    @Test
    @DisplayName("Deve remover a foto e apagá-la do Cloudinary")
    void shouldRemovePhoto() {
        user.setPhotoPublicId("vitta/dev/users/abc");
        givenActiveUser();

        userService.removePhoto(1);

        assertNull(user.getPhotoPublicId());
        verify(userRepository).save(user);
        verify(storageService).deleteImageQuietly("vitta/dev/users/abc");
    }

    @Test
    @DisplayName("Remover foto de quem não tem foto não faz nada")
    void shouldIgnoreRemovePhotoWithoutPhoto() {
        givenActiveUser();

        userService.removePhoto(1);

        verify(userRepository, never()).save(any(User.class));
        verifyNoInteractions(storageService);
    }
}
