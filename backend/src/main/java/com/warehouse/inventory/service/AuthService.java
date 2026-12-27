package com.warehouse.inventory.service;

import com.warehouse.inventory.dto.ChangePasswordRequest;
import com.warehouse.inventory.dto.ConfirmResetPasswordRequest;
import com.warehouse.inventory.dto.ForgotPasswordRequest;
import com.warehouse.inventory.dto.LoginRequest;
import com.warehouse.inventory.dto.LoginResponse;
import com.warehouse.inventory.dto.RegisterRequest;
import com.warehouse.inventory.dto.UserResponse;
import com.warehouse.inventory.dto.WarehouseAccessDto;
import com.warehouse.inventory.entity.PasswordResetToken;
import com.warehouse.inventory.entity.Role;
import com.warehouse.inventory.entity.User;
import com.warehouse.inventory.entity.Warehouse;
import com.warehouse.inventory.exception.BadRequestException;
import com.warehouse.inventory.exception.DuplicateResourceException;
import com.warehouse.inventory.exception.ResourceNotFoundException;
import com.warehouse.inventory.repository.PasswordResetTokenRepository;
import com.warehouse.inventory.repository.UserRepository;
import com.warehouse.inventory.repository.WarehouseRepository;
import com.warehouse.inventory.security.CustomUserDetails;
import com.warehouse.inventory.security.JwtService;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final UserRepository userRepository;
    private final WarehouseRepository warehouseRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final UserService userService;
    private final EmailService emailService;

    public AuthService(
            AuthenticationManager authenticationManager,
            UserRepository userRepository,
            WarehouseRepository warehouseRepository,
            PasswordResetTokenRepository tokenRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            UserService userService,
            EmailService emailService
    ) {
        this.authenticationManager = authenticationManager;
        this.userRepository = userRepository;
        this.warehouseRepository = warehouseRepository;
        this.tokenRepository = tokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.userService = userService;
        this.emailService = emailService;
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        String key = request.getUsernameOrEmail().trim();
        User user = userRepository.findByUsernameIgnoreCaseOrEmailIgnoreCase(key, key)
                .orElseThrow(() -> new BadCredentialsException("Invalid email/username or password."));

        if (!user.isActive()) {
            throw new DisabledException("Your account is deactivated. Please contact an administrator.");
        }

        Authentication auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(key, request.getPassword())
        );

        if (request.getPortal() != null && user.getRole() != request.getPortal()) {
            if (request.getPortal() == Role.ADMIN) {
                throw new AccessDeniedException("Access denied. This portal is restricted to Administrators.");
            } else {
                throw new AccessDeniedException("Administrator accounts must sign in through the Admin Login portal.");
            }
        }

        CustomUserDetails principal = (CustomUserDetails) auth.getPrincipal();
        String token = jwtService.generateToken(principal, request.isRememberMe());
        long expiresIn = jwtService.getExpirationSeconds(request.isRememberMe());

        return new LoginResponse(token, "Bearer", expiresIn, userService.toResponse(user));
    }

    @Transactional
    public UserResponse registerStorekeeper(RegisterRequest request) {
        String username = request.getUsername().trim().toLowerCase(Locale.ROOT);
        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);

        if (userRepository.existsByUsernameIgnoreCase(username)) {
            throw new DuplicateResourceException("Username '" + username + "' is already taken.");
        }
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException("Email '" + email + "' is already registered.");
        }
        if (!request.getPassword().equals(request.getConfirmPassword())) {
            throw new BadRequestException("Password and confirm password do not match.");
        }
        userService.validatePasswordStrength(request.getPassword());

        Warehouse warehouse;
        if (request.getAssignedWarehouseId() != null) {
            warehouse = warehouseRepository.findById(request.getAssignedWarehouseId())
                    .orElseThrow(() -> new ResourceNotFoundException("Warehouse not found with id: " + request.getAssignedWarehouseId()));
        } else {
            List<Warehouse> all = warehouseRepository.findAllByOrderByWarehouseNameAsc();
            if (all.isEmpty()) {
                throw new BadRequestException("No warehouses are configured. Contact an administrator.");
            }
            warehouse = all.get(0);
        }

        User user = new User();
        user.setFullName(request.getFullName().trim());
        user.setUsername(username);
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setRole(Role.STOREKEEPER);
        user.setAssignedWarehouse(warehouse);
        user.setActive(true);

        User saved = userRepository.save(user);
        emailService.sendRegistrationWelcomeEmail(saved);
        return userService.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<WarehouseAccessDto> getPublicWarehousesForRegistration() {
        return warehouseRepository.findAllByOrderByWarehouseNameAsc().stream()
                .map(w -> new WarehouseAccessDto(w.getWarehouseId(), w.getWarehouseName(), w.getLocation(), w.getCapacity(), "MANAGE"))
                .toList();
    }

    @Transactional
    public void forgotPassword(ForgotPasswordRequest request) {
        String key = request.getEmailOrUsername().trim();
        userRepository.findByUsernameIgnoreCaseOrEmailIgnoreCase(key, key)
                .filter(User::isActive)
                .ifPresent(user -> {
                    String token = userService.createTokenForUser(user, 30);
                    emailService.sendPasswordResetEmail(user, token);
                });
    }

    @Transactional(readOnly = true)
    public Map<String, Object> validateResetToken(String token) {
        PasswordResetToken resetToken = findValidToken(token);
        User user = resetToken.getUser();
        return Map.of(
                "valid", true,
                "username", user.getUsername(),
                "email", user.getEmail(),
                "role", user.getRole().name()
        );
    }

    @Transactional
    public void confirmResetPassword(ConfirmResetPasswordRequest request) {
        PasswordResetToken resetToken = findValidToken(request.getToken());
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new BadRequestException("New password and confirm password do not match.");
        }
        userService.validatePasswordStrength(request.getNewPassword());

        User user = resetToken.getUser();
        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);

        resetToken.setUsed(true);
        tokenRepository.save(resetToken);
    }

    @Transactional(readOnly = true)
    public UserResponse getCurrentUser(String username) {
        User user = userRepository.findByUsernameIgnoreCaseWithWarehouse(username)
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated user not found."));
        return userService.toResponse(user);
    }

    @Transactional
    public void changePassword(String username, ChangePasswordRequest request) {
        User user = userRepository.findByUsernameIgnoreCase(username)
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated user not found."));

        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPasswordHash())) {
            throw new BadRequestException("Current password is incorrect.");
        }
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new BadRequestException("New password and confirm password do not match.");
        }
        if (request.getCurrentPassword().equals(request.getNewPassword())) {
            throw new BadRequestException("New password must be different from the current password.");
        }
        userService.validatePasswordStrength(request.getNewPassword());

        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);
    }

    private PasswordResetToken findValidToken(String rawToken) {
        String token = rawToken != null ? rawToken.trim() : "";
        if (token.isEmpty()) {
            throw new BadRequestException("Reset token is missing.");
        }
        PasswordResetToken resetToken = tokenRepository.findByTokenWithUser(token)
                .orElseThrow(() -> new BadRequestException("Password reset link is invalid or has expired."));
        if (resetToken.isUsed() || resetToken.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new BadRequestException("Password reset link is invalid or has expired.");
        }
        if (!resetToken.getUser().isActive()) {
            throw new DisabledException("Your account is deactivated. Please contact an administrator.");
        }
        return resetToken;
    }
}
