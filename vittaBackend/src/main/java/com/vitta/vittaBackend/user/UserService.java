package com.vitta.vittaBackend.user;

import com.vitta.vittaBackend.auth.RefreshTokenService;
import com.vitta.vittaBackend.exception.BusinessRuleException;
import com.vitta.vittaBackend.exception.ConflictException;
import com.vitta.vittaBackend.exception.ResourceNotFoundException;
import com.vitta.vittaBackend.security.Role;
import com.vitta.vittaBackend.security.RoleRepository;
import com.vitta.vittaBackend.security.enums.RoleName;
import com.vitta.vittaBackend.storage.StorageService;
import com.vitta.vittaBackend.storage.enums.ImageFolder;
import com.vitta.vittaBackend.user.dto.UserDTORequest;
import com.vitta.vittaBackend.user.dto.UserDTOResponse;
import com.vitta.vittaBackend.user.dto.UserPasswordUpdateDTORequest;
import com.vitta.vittaBackend.user.dto.UserUpdateDTORequest;
import com.vitta.vittaBackend.user.enums.UserStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static com.vitta.vittaBackend.shared.TextNormalizer.normalizeEmail;

/**
 * Regras da conta do usuário: cadastro (com reativação), perfil, senha, exclusão lógica e foto.
 * Todas as operações por id atuam só sobre conta {@code ACTIVE}.
 */
@Service
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final StorageService storageService;
    private final RefreshTokenService refreshTokenService;

    public UserService(
            UserRepository userRepository,
            RoleRepository roleRepository,
            PasswordEncoder passwordEncoder,
            StorageService storageService,
            RefreshTokenService refreshTokenService) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.storageService = storageService;
        this.refreshTokenService = refreshTokenService;
    }

    /**
     * Cria a conta com a role {@code ROLE_CUSTOMER}. Se o e-mail for de uma conta {@code INACTIVE}, reativa essa
     * conta com o nome, telefone e senha novos, mantendo id, roles, foto e dados antigos.
     *
     * @throws ConflictException se o e-mail já for de uma conta ativa
     */
    public UserDTOResponse register(UserDTORequest request) {
        String email = normalizeEmail(request.email());

        Optional<User> existing = userRepository.findByEmail(email);
        if (existing.isPresent() && existing.get().getStatus() == UserStatus.ACTIVE) {
            throw new ConflictException("Já existe uma conta com este e-mail.");
        }

        User user = existing.orElseGet(() -> newCustomer(email));
        user.setName(request.name().trim());
        user.setPhone(normalizePhone(request.phone()));
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setStatus(UserStatus.ACTIVE);

        User saved = userRepository.save(user);
        if (existing.isPresent()) {
            log.info("[USUARIO] - Conta reativada | userId={}", saved.getId());
        } else {
            log.info("[USUARIO] - Conta criada | userId={}", saved.getId());
        }
        return toResponse(saved);
    }

    public UserDTOResponse getProfile(Integer userId) {
        return toResponse(findActive(userId));
    }

    /** Atualização parcial: só altera os campos enviados (não nulos). */
    public UserDTOResponse updateProfile(Integer userId, UserUpdateDTORequest request) {
        User user = findActive(userId);

        if (request.name() != null) {
            user.setName(request.name().trim());
        }
        if (request.phone() != null) {
            user.setPhone(normalizePhone(request.phone()));
        }

        User saved = userRepository.save(user);
        log.debug("[USUARIO] - Perfil atualizado | userId={}", userId);
        return toResponse(saved);
    }

    /**
     * Troca a senha e encerra as outras sessões da conta; a sessão atual continua.
     *
     * @throws BusinessRuleException se a senha atual não conferir
     */
    public void changePassword(Integer userId, UUID currentSessionId, UserPasswordUpdateDTORequest request) {
        User user = findActive(userId);

        if (!passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
            throw new BusinessRuleException("A senha atual está incorreta.");
        }

        user.setPassword(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
        refreshTokenService.revokeAllExcept(userId, currentSessionId);
        log.info("[USUARIO] - Senha alterada, outras sessões encerradas | userId={}", userId);
    }

    /** Exclusão lógica: a conta fica {@code INACTIVE}, mantém dados e foto, e todas as sessões são encerradas. */
    public void deactivate(Integer userId) {
        User user = findActive(userId);
        user.setStatus(UserStatus.INACTIVE);
        userRepository.save(user);
        refreshTokenService.revokeAll(userId);
        log.info("[USUARIO] - Conta excluída | userId={}", userId);
    }

    /**
     * Envia a nova foto, salva o novo {@code public_id} e só então apaga a antiga do Cloudinary.
     * Se salvar falhar, a foto recém-enviada é apagada; falha ao apagar a antiga só gera log.
     */
    public UserDTOResponse updatePhoto(Integer userId, MultipartFile photo) {
        User user = findActive(userId);
        String oldPublicId = user.getPhotoPublicId();

        String newPublicId = storageService.uploadImage(photo, ImageFolder.USERS);
        user.setPhotoPublicId(newPublicId);
        try {
            userRepository.save(user);
        } catch (RuntimeException e) {
            storageService.deleteImageQuietly(newPublicId);
            throw e;
        }

        if (oldPublicId != null) {
            storageService.deleteImageQuietly(oldPublicId);
        }
        log.debug("[USUARIO] - Foto atualizada | userId={}", userId);
        return toResponse(user);
    }

    /** Remove a foto e a apaga do Cloudinary. Sem foto, não faz nada. */
    public void removePhoto(Integer userId) {
        User user = findActive(userId);
        String publicId = user.getPhotoPublicId();
        if (publicId == null) {
            return;
        }

        user.setPhotoPublicId(null);
        userRepository.save(user);
        storageService.deleteImageQuietly(publicId);
        log.debug("[USUARIO] - Foto removida | userId={}", userId);
    }

    /** Monta a resposta gerando a URL assinada da foto a cada chamada (a URL nunca é guardada). */
    public UserDTOResponse toResponse(User user) {
        String photoUrl = user.getPhotoPublicId() != null
                ? storageService.displayUrl(user.getPhotoPublicId())
                : null;
        return UserDTOResponse.of(user, photoUrl);
    }

    private static String normalizePhone(String phone) {
        return phone.replaceAll("\\D", "");
    }

    private User findActive(Integer userId) {
        return userRepository.findByIdAndStatus(userId, UserStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));
    }

    private User newCustomer(String email) {
        Role customerRole = roleRepository.findByName(RoleName.ROLE_CUSTOMER)
                .orElseThrow(() -> new IllegalStateException("A role padrão 'ROLE_CUSTOMER' não foi encontrada no banco."));

        User user = new User();
        user.setEmail(email);
        user.setRoles(new ArrayList<>(List.of(customerRole)));
        return user;
    }
}
