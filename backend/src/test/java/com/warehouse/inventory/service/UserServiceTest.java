package com.warehouse.inventory.service;

import com.warehouse.inventory.dto.CreateUserRequest;
import com.warehouse.inventory.dto.UserResponse;
import com.warehouse.inventory.entity.PasswordResetToken;
import com.warehouse.inventory.entity.Role;
import com.warehouse.inventory.entity.User;
import com.warehouse.inventory.entity.Warehouse;
import com.warehouse.inventory.exception.BadRequestException;
import com.warehouse.inventory.exception.DuplicateResourceException;
import com.warehouse.inventory.exception.ReferentialIntegrityException;
import com.warehouse.inventory.repository.PasswordResetTokenRepository;
import com.warehouse.inventory.repository.UserRepository;
import com.warehouse.inventory.repository.WarehouseRepository;
import com.warehouse.inventory.repository.WarehouseViewPermissionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private WarehouseRepository warehouseRepository;

    @Mock
    private WarehouseViewPermissionRepository permissionRepository;

    @Mock
    private PasswordResetTokenRepository tokenRepository;

    @Mock
    private EmailService emailService;

    private PasswordEncoder passwordEncoder;
    private UserService userService;
    private Warehouse defaultWarehouse;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        userService = new UserService(
                userRepository, warehouseRepository, permissionRepository, passwordEncoder, tokenRepository, emailService
        );
        defaultWarehouse = new Warehouse();
        defaultWarehouse.setWarehouseId(1L);
        defaultWarehouse.setWarehouseName("Central Distribution Hub");
        defaultWarehouse.setLocation("Bengaluru");
        defaultWarehouse.setCapacity(10000);
    }

    @Test
    void createUser_hashesPasswordWithBcrypt_andSendsInviteEmail() {
        CreateUserRequest req = new CreateUserRequest();
        req.setFullName("Maya Lin");
        req.setUsername("maya.lin");
        req.setEmail("maya@warehouse.com");
        req.setPassword("Secret@123");
        req.setConfirmPassword("Secret@123");
        req.setRole(Role.STOREKEEPER);
        req.setAssignedWarehouseId(1L);
        req.setActive(true);
        req.setSendInviteEmail(true);

        when(userRepository.existsByUsernameIgnoreCase("maya.lin")).thenReturn(false);
        when(userRepository.existsByEmailIgnoreCase("maya@warehouse.com")).thenReturn(false);
        when(warehouseRepository.findById(1L)).thenReturn(Optional.of(defaultWarehouse));
        when(permissionRepository.findByUserIdWithDetails(10L)).thenReturn(List.of());
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setUserId(10L);
            return u;
        });

        UserResponse response = userService.create(req);

        assertEquals(10L, response.getUserId());
        assertEquals(Role.STOREKEEPER, response.getRole());
        assertEquals(1L, response.getAssignedWarehouseId());
        verify(userRepository).save(argThat(u ->
                !u.getPasswordHash().equals("Secret@123")
                        && passwordEncoder.matches("Secret@123", u.getPasswordHash())
        ));
        verify(tokenRepository).save(any(PasswordResetToken.class));
        verify(emailService).sendNewAccountPasswordChangeEmail(any(User.class), anyString());
    }

    @Test
    void createUser_withoutPasswordWhenInviteEnabled_generatesTempPasswordAndEmails() {
        CreateUserRequest req = new CreateUserRequest();
        req.setFullName("Auto Storekeeper");
        req.setUsername("auto.store");
        req.setEmail("autostore@warehouse.com");
        req.setRole(Role.STOREKEEPER);
        req.setAssignedWarehouseId(1L);
        req.setSendInviteEmail(true);

        when(userRepository.existsByUsernameIgnoreCase("auto.store")).thenReturn(false);
        when(userRepository.existsByEmailIgnoreCase("autostore@warehouse.com")).thenReturn(false);
        when(warehouseRepository.findById(1L)).thenReturn(Optional.of(defaultWarehouse));
        when(permissionRepository.findByUserIdWithDetails(11L)).thenReturn(List.of());
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setUserId(11L);
            return u;
        });

        UserResponse response = userService.create(req);

        assertEquals(11L, response.getUserId());
        verify(emailService).sendNewAccountPasswordChangeEmail(argThat(u -> u.getUsername().equals("auto.store")), anyString());
    }

    @Test
    void createUser_duplicateEmail_throwsDuplicateResourceException() {
        CreateUserRequest req = new CreateUserRequest();
        req.setFullName("Dup");
        req.setUsername("dupuser");
        req.setEmail("admin@warehouse.com");
        req.setPassword("Secret@123");
        req.setConfirmPassword("Secret@123");
        req.setRole(Role.STOREKEEPER);

        when(userRepository.existsByUsernameIgnoreCase("dupuser")).thenReturn(false);
        when(userRepository.existsByEmailIgnoreCase("admin@warehouse.com")).thenReturn(true);

        assertThrows(DuplicateResourceException.class, () -> userService.create(req));
        verify(userRepository, never()).save(any());
    }

    @Test
    void updateStatus_selfDeactivation_rejected() {
        User admin = new User();
        admin.setUserId(1L);
        admin.setUsername("admin");
        admin.setRole(Role.ADMIN);
        admin.setActive(true);

        when(userRepository.findByIdWithWarehouse(1L)).thenReturn(Optional.of(admin));

        assertThrows(BadRequestException.class, () -> userService.updateStatus(1L, false, "admin"));
        verify(userRepository, never()).save(any());
    }

    @Test
    void createStorekeeper_withoutAssignedWarehouse_throwsBadRequest() {
        CreateUserRequest req = new CreateUserRequest();
        req.setFullName("No Warehouse");
        req.setUsername("nowh");
        req.setEmail("nowh@warehouse.com");
        req.setPassword("Secret@123");
        req.setConfirmPassword("Secret@123");
        req.setRole(Role.STOREKEEPER);
        req.setAssignedWarehouseId(null);

        when(userRepository.existsByUsernameIgnoreCase("nowh")).thenReturn(false);
        when(userRepository.existsByEmailIgnoreCase("nowh@warehouse.com")).thenReturn(false);

        assertThrows(BadRequestException.class, () -> userService.create(req));
        verify(userRepository, never()).save(any());
    }

    @Test
    void updateStatus_lastActiveAdmin_rejected() {
        User otherAdmin = new User();
        otherAdmin.setUserId(2L);
        otherAdmin.setUsername("admin2");
        otherAdmin.setRole(Role.ADMIN);
        otherAdmin.setActive(true);

        when(userRepository.findByIdWithWarehouse(2L)).thenReturn(Optional.of(otherAdmin));
        when(userRepository.countByRoleAndActiveTrue(Role.ADMIN)).thenReturn(1L);

        assertThrows(ReferentialIntegrityException.class, () -> userService.updateStatus(2L, false, "superadmin"));
        verify(userRepository, never()).save(any());
    }
}
