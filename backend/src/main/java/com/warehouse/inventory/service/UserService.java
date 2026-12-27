package com.warehouse.inventory.service;

import com.warehouse.inventory.dto.CreateUserRequest;
import com.warehouse.inventory.dto.ResetPasswordRequest;
import com.warehouse.inventory.dto.UpdateUserRequest;
import com.warehouse.inventory.dto.UserResponse;
import com.warehouse.inventory.dto.WarehouseAccessDto;
import com.warehouse.inventory.entity.PasswordResetToken;
import com.warehouse.inventory.entity.Role;
import com.warehouse.inventory.entity.User;
import com.warehouse.inventory.entity.Warehouse;
import com.warehouse.inventory.exception.BadRequestException;
import com.warehouse.inventory.exception.DuplicateResourceException;
import com.warehouse.inventory.exception.ReferentialIntegrityException;
import com.warehouse.inventory.exception.ResourceNotFoundException;
import com.warehouse.inventory.repository.PasswordResetTokenRepository;
import com.warehouse.inventory.repository.UserRepository;
import com.warehouse.inventory.repository.WarehouseRepository;
import com.warehouse.inventory.repository.WarehouseViewPermissionRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class UserService {

    private static final Pattern PASSWORD_POLICY = Pattern.compile("^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).{8,100}$");
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final WarehouseRepository warehouseRepository;
    private final WarehouseViewPermissionRepository permissionRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordResetTokenRepository tokenRepository;
    private final EmailService emailService;

    public UserService(
            UserRepository userRepository,
            WarehouseRepository warehouseRepository,
            WarehouseViewPermissionRepository permissionRepository,
            PasswordEncoder passwordEncoder,
            PasswordResetTokenRepository tokenRepository,
            EmailService emailService
    ) {
        this.userRepository = userRepository;
        this.warehouseRepository = warehouseRepository;
        this.permissionRepository = permissionRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenRepository = tokenRepository;
        this.emailService = emailService;
    }

    @Transactional(readOnly = true)
    public List<UserResponse> getAll(String search, Role role, Boolean active) {
        String searchLower = search != null ? search.trim().toLowerCase(Locale.ROOT) : "";
        return userRepository.findAllWithWarehouseOrderByUserIdAsc().stream()
                .filter(u -> role == null || u.getRole() == role)
                .filter(u -> active == null || u.isActive() == active)
                .filter(u -> searchLower.isEmpty()
                        || u.getFullName().toLowerCase(Locale.ROOT).contains(searchLower)
                        || u.getUsername().toLowerCase(Locale.ROOT).contains(searchLower)
                        || u.getEmail().toLowerCase(Locale.ROOT).contains(searchLower)
                        || (u.getAssignedWarehouse() != null && u.getAssignedWarehouse().getWarehouseName().toLowerCase(Locale.ROOT).contains(searchLower)))
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public UserResponse getById(Long id) {
        User user = userRepository.findByIdWithWarehouse(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));
        return toResponse(user);
    }

    @Transactional
    public UserResponse create(CreateUserRequest request) {
        String username = request.getUsername().trim().toLowerCase(Locale.ROOT);
        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);

        if (userRepository.existsByUsernameIgnoreCase(username)) {
            throw new DuplicateResourceException("Username '" + username + "' is already taken.");
        }
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException("Email '" + email + "' is already registered.");
        }

        Warehouse assignedWarehouse = resolveAssignedWarehouse(request.getRole(), request.getAssignedWarehouseId());

        String rawPassword = request.getPassword();
        if (rawPassword == null || rawPassword.isBlank()) {
            if (!request.isSendInviteEmail()) {
                throw new BadRequestException("Password is required when invite email is disabled.");
            }
            rawPassword = generateTemporaryPassword();
        } else {
            if (!rawPassword.equals(request.getConfirmPassword())) {
                throw new BadRequestException("Password and confirm password do not match.");
            }
            validatePasswordStrength(rawPassword);
        }

        User user = new User();
        user.setFullName(request.getFullName().trim());
        user.setUsername(username);
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setRole(request.getRole());
        user.setAssignedWarehouse(assignedWarehouse);
        user.setActive(request.isActive());

        User saved = userRepository.save(user);

        if (request.isSendInviteEmail()) {
            String tokenValue = createTokenForUser(saved, 24 * 60);
            emailService.sendNewAccountPasswordChangeEmail(saved, tokenValue);
        }

        return toResponse(saved);
    }

    @Transactional
    public UserResponse update(Long id, UpdateUserRequest request, String actingUsername) {
        User user = userRepository.findByIdWithWarehouse(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));
        String username = request.getUsername().trim().toLowerCase(Locale.ROOT);
        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);

        if (userRepository.existsByUsernameIgnoreCaseAndUserIdNot(username, id)) {
            throw new DuplicateResourceException("Username '" + username + "' is already taken.");
        }
        if (userRepository.existsByEmailIgnoreCaseAndUserIdNot(email, id)) {
            throw new DuplicateResourceException("Email '" + email + "' is already registered.");
        }

        boolean isSelf = user.getUsername().equalsIgnoreCase(actingUsername);
        if (isSelf && !request.isActive()) {
            throw new BadRequestException("You cannot deactivate your own account.");
        }
        if (isSelf && request.getRole() != Role.ADMIN) {
            throw new BadRequestException("You cannot remove your own ADMIN role.");
        }

        boolean removingAdminAuthority = user.getRole() == Role.ADMIN && user.isActive()
                && (request.getRole() != Role.ADMIN || !request.isActive());
        if (removingAdminAuthority && userRepository.countByRoleAndActiveTrue(Role.ADMIN) <= 1) {
            throw new ReferentialIntegrityException("Cannot remove or deactivate the last active Admin account.");
        }

        Warehouse newAssignedWarehouse = resolveAssignedWarehouse(request.getRole(), request.getAssignedWarehouseId());

        user.setFullName(request.getFullName().trim());
        user.setUsername(username);
        user.setEmail(email);
        user.setRole(request.getRole());
        user.setAssignedWarehouse(newAssignedWarehouse);
        user.setActive(request.isActive());

        User saved = userRepository.save(user);

        // Clean up invalid permissions on role/warehouse reassignment
        if (saved.getRole() == Role.ADMIN) {
            permissionRepository.deleteAllByUserId(saved.getUserId());
        } else if (newAssignedWarehouse != null) {
            permissionRepository.deleteByUserIdAndWarehouseId(saved.getUserId(), newAssignedWarehouse.getWarehouseId());
        }

        return toResponse(saved);
    }

    @Transactional
    public UserResponse updateStatus(Long id, boolean active, String actingUsername) {
        User user = userRepository.findByIdWithWarehouse(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));

        if (user.getUsername().equalsIgnoreCase(actingUsername) && !active) {
            throw new BadRequestException("You cannot deactivate your own account.");
        }
        if (user.getRole() == Role.ADMIN && user.isActive() && !active
                && userRepository.countByRoleAndActiveTrue(Role.ADMIN) <= 1) {
            throw new ReferentialIntegrityException("Cannot deactivate the last active Admin account.");
        }

        user.setActive(active);
        return toResponse(userRepository.save(user));
    }

    @Transactional
    public void resetPassword(Long id, ResetPasswordRequest request) {
        User user = findEntity(id);
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new BadRequestException("New password and confirm password do not match.");
        }
        validatePasswordStrength(request.getNewPassword());
        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);
    }

    public String createTokenForUser(User user, long expiryMinutes) {
        tokenRepository.invalidateActiveTokensForUser(user.getUserId());
        byte[] bytes = new byte[24];
        SECURE_RANDOM.nextBytes(bytes);
        String tokenStr = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        PasswordResetToken resetToken = new PasswordResetToken();
        resetToken.setUser(user);
        resetToken.setToken(tokenStr);
        resetToken.setExpiresAt(LocalDateTime.now().plusMinutes(expiryMinutes));
        resetToken.setUsed(false);
        tokenRepository.save(resetToken);
        return tokenStr;
    }

    public void validatePasswordStrength(String password) {
        if (password == null || !PASSWORD_POLICY.matcher(password).matches()) {
            throw new BadRequestException("Password must be at least 8 characters and include uppercase, lowercase, and a number.");
        }
    }

    public UserResponse toResponse(User user) {
        UserResponse dto = new UserResponse();
        dto.setUserId(user.getUserId());
        dto.setFullName(user.getFullName());
        dto.setUsername(user.getUsername());
        dto.setEmail(user.getEmail());
        dto.setRole(user.getRole());
        if (user.getAssignedWarehouse() != null) {
            dto.setAssignedWarehouseId(user.getAssignedWarehouse().getWarehouseId());
            dto.setAssignedWarehouseName(user.getAssignedWarehouse().getWarehouseName());
        }
        if (user.getRole() == Role.STOREKEEPER && user.getUserId() != null) {
            List<WarehouseAccessDto> viewOnly = permissionRepository.findByUserIdWithDetails(user.getUserId()).stream()
                    .map(p -> new WarehouseAccessDto(
                            p.getWarehouse().getWarehouseId(),
                            p.getWarehouse().getWarehouseName(),
                            p.getWarehouse().getLocation(),
                            p.getWarehouse().getCapacity(),
                            "VIEW_ONLY"
                    ))
                    .toList();
            dto.setViewOnlyWarehouses(viewOnly);
        } else {
            dto.setViewOnlyWarehouses(List.of());
        }
        dto.setActive(user.isActive());
        dto.setCreatedAt(user.getCreatedAt());
        return dto;
    }

    private Warehouse resolveAssignedWarehouse(Role role, Long assignedWarehouseId) {
        if (role == Role.ADMIN) {
            return null;
        }
        if (assignedWarehouseId == null) {
            throw new BadRequestException("Assigned warehouse is required for Storekeeper accounts.");
        }
        return warehouseRepository.findById(assignedWarehouseId)
                .orElseThrow(() -> new ResourceNotFoundException("Warehouse not found with id: " + assignedWarehouseId));
    }

    private String generateTemporaryPassword() {
        return "Tmp@" + UUID.randomUUID().toString().replace("-", "").substring(0, 10) + "9aZ";
    }

    private User findEntity(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));
    }
}
