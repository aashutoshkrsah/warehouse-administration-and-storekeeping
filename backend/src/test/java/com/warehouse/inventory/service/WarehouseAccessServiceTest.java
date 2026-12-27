package com.warehouse.inventory.service;

import com.warehouse.inventory.dto.WarehouseViewPermissionResponse;
import com.warehouse.inventory.entity.Role;
import com.warehouse.inventory.entity.User;
import com.warehouse.inventory.entity.Warehouse;
import com.warehouse.inventory.entity.WarehouseViewPermission;
import com.warehouse.inventory.exception.BadRequestException;
import com.warehouse.inventory.exception.DuplicateResourceException;
import com.warehouse.inventory.exception.ResourceNotFoundException;
import com.warehouse.inventory.repository.UserRepository;
import com.warehouse.inventory.repository.WarehouseRepository;
import com.warehouse.inventory.repository.WarehouseViewPermissionRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WarehouseAccessServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private WarehouseRepository warehouseRepository;
    @Mock private WarehouseViewPermissionRepository permissionRepository;

    private WarehouseAccessService warehouseAccessService;

    private Warehouse bengaluru;
    private Warehouse delhi;
    private User admin;
    private User amit;

    @BeforeEach
    void setUp() {
        warehouseAccessService = new WarehouseAccessService(userRepository, warehouseRepository, permissionRepository);

        bengaluru = new Warehouse();
        bengaluru.setWarehouseId(1L);
        bengaluru.setWarehouseName("Bengaluru Warehouse");
        bengaluru.setLocation("Bengaluru");
        bengaluru.setCapacity(5000);

        delhi = new Warehouse();
        delhi.setWarehouseId(2L);
        delhi.setWarehouseName("Delhi Warehouse");
        delhi.setLocation("Delhi");
        delhi.setCapacity(4000);

        admin = new User();
        admin.setUserId(1L);
        admin.setUsername("admin");
        admin.setFullName("System Admin");
        admin.setRole(Role.ADMIN);

        amit = new User();
        amit.setUserId(2L);
        amit.setUsername("amit");
        amit.setFullName("Amit Storekeeper");
        amit.setRole(Role.STOREKEEPER);
        amit.setAssignedWarehouse(bengaluru);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void storekeeper_canViewAndManageAssignedWarehouse_only() {
        when(warehouseRepository.existsById(1L)).thenReturn(true);
        when(warehouseRepository.existsById(2L)).thenReturn(true);
        when(userRepository.findByIdWithWarehouse(2L)).thenReturn(Optional.of(amit));
        when(permissionRepository.existsByUserUserIdAndWarehouseWarehouseId(2L, 2L)).thenReturn(false);

        assertTrue(warehouseAccessService.canViewWarehouse(2L, 1L));
        assertTrue(warehouseAccessService.canManageWarehouse(2L, 1L));

        assertFalse(warehouseAccessService.canViewWarehouse(2L, 2L));
        assertFalse(warehouseAccessService.canManageWarehouse(2L, 2L));
    }

    @Test
    void storekeeper_withViewPermission_canViewOtherWarehouse_butCannotManageIt() {
        when(warehouseRepository.existsById(2L)).thenReturn(true);
        when(userRepository.findByIdWithWarehouse(2L)).thenReturn(Optional.of(amit));
        when(permissionRepository.existsByUserUserIdAndWarehouseWarehouseId(2L, 2L)).thenReturn(true);

        assertTrue(warehouseAccessService.canViewWarehouse(2L, 2L));
        assertFalse(warehouseAccessService.canManageWarehouse(2L, 2L));
    }

    @Test
    void admin_canViewAndManageAnyWarehouse() {
        when(warehouseRepository.existsById(2L)).thenReturn(true);
        when(userRepository.findByIdWithWarehouse(1L)).thenReturn(Optional.of(admin));

        assertTrue(warehouseAccessService.canViewWarehouse(1L, 2L));
        assertTrue(warehouseAccessService.canManageWarehouse(1L, 2L));
    }

    @Test
    void assertCanManageWarehouse_unauthorizedWarehouse_throwsAccessDenied() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("amit", "N/A", List.of())
        );
        when(userRepository.findByUsernameIgnoreCaseWithWarehouse("amit")).thenReturn(Optional.of(amit));
        when(warehouseRepository.existsById(2L)).thenReturn(true);
        when(userRepository.findByIdWithWarehouse(2L)).thenReturn(Optional.of(amit));

        assertThrows(AccessDeniedException.class, () -> warehouseAccessService.assertCanManageWarehouse(2L));
    }

    @Test
    void nonexistentWarehouse_throwsResourceNotFound() {
        when(warehouseRepository.existsById(999L)).thenReturn(false);

        assertThrows(ResourceNotFoundException.class, () -> warehouseAccessService.canViewWarehouse(2L, 999L));
        assertThrows(ResourceNotFoundException.class, () -> warehouseAccessService.canManageWarehouse(2L, 999L));
    }

    @Test
    void grantViewPermission_ownWarehouse_rejected() {
        when(userRepository.findByIdWithWarehouse(2L)).thenReturn(Optional.of(amit));
        when(warehouseRepository.findById(1L)).thenReturn(Optional.of(bengaluru));

        assertThrows(BadRequestException.class, () -> warehouseAccessService.grantViewPermission(2L, 1L, "admin"));
        verify(permissionRepository, never()).save(any());
    }

    @Test
    void grantViewPermission_duplicate_rejected() {
        when(userRepository.findByIdWithWarehouse(2L)).thenReturn(Optional.of(amit));
        when(warehouseRepository.findById(2L)).thenReturn(Optional.of(delhi));
        when(permissionRepository.existsByUserUserIdAndWarehouseWarehouseId(2L, 2L)).thenReturn(true);

        assertThrows(DuplicateResourceException.class, () -> warehouseAccessService.grantViewPermission(2L, 2L, "admin"));
        verify(permissionRepository, never()).save(any());
    }

    @Test
    void grantAndRevokeViewPermission_succeeds() {
        when(userRepository.findByIdWithWarehouse(2L)).thenReturn(Optional.of(amit));
        when(warehouseRepository.findById(2L)).thenReturn(Optional.of(delhi));
        when(permissionRepository.existsByUserUserIdAndWarehouseWarehouseId(2L, 2L)).thenReturn(false);
        when(userRepository.findByUsernameIgnoreCase("admin")).thenReturn(Optional.of(admin));
        when(permissionRepository.save(any(WarehouseViewPermission.class))).thenAnswer(inv -> {
            WarehouseViewPermission p = inv.getArgument(0);
            p.setPermissionId(55L);
            return p;
        });

        WarehouseViewPermissionResponse created = warehouseAccessService.grantViewPermission(2L, 2L, "admin");
        assertEquals(55L, created.getPermissionId());
        assertEquals(2L, created.getUserId());
        assertEquals(2L, created.getWarehouseId());
        assertEquals("admin", created.getGrantedByUsername());

        when(permissionRepository.existsByUserUserIdAndWarehouseWarehouseId(2L, 2L)).thenReturn(true);
        warehouseAccessService.revokeViewPermission(2L, 2L);
        verify(permissionRepository).deleteByUserIdAndWarehouseId(2L, 2L);
    }
}
