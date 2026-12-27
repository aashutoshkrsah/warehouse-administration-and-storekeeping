package com.warehouse.inventory.service;

import com.warehouse.inventory.dto.WarehouseAccessContextResponse;
import com.warehouse.inventory.dto.WarehouseAccessDto;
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
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
public class WarehouseAccessService {

    private final UserRepository userRepository;
    private final WarehouseRepository warehouseRepository;
    private final WarehouseViewPermissionRepository permissionRepository;

    public WarehouseAccessService(
            UserRepository userRepository,
            WarehouseRepository warehouseRepository,
            WarehouseViewPermissionRepository permissionRepository
    ) {
        this.userRepository = userRepository;
        this.warehouseRepository = warehouseRepository;
        this.permissionRepository = permissionRepository;
    }

    @Transactional(readOnly = true)
    public User getCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getPrincipal())) {
            throw new AccessDeniedException("Authentication required.");
        }
        return userRepository.findByUsernameIgnoreCaseWithWarehouse(auth.getName())
                .orElseThrow(() -> new AccessDeniedException("Authenticated user not found."));
    }

    @Transactional(readOnly = true)
    public boolean canViewWarehouse(Long userId, Long warehouseId) {
        if (!warehouseRepository.existsById(warehouseId)) {
            throw new ResourceNotFoundException("Warehouse not found with id: " + warehouseId);
        }
        User user = userRepository.findByIdWithWarehouse(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));
        if (user.getRole() == Role.ADMIN) {
            return true;
        }
        if (user.getAssignedWarehouse() != null && user.getAssignedWarehouse().getWarehouseId().equals(warehouseId)) {
            return true;
        }
        return permissionRepository.existsByUserUserIdAndWarehouseWarehouseId(userId, warehouseId);
    }

    @Transactional(readOnly = true)
    public boolean canManageWarehouse(Long userId, Long warehouseId) {
        if (!warehouseRepository.existsById(warehouseId)) {
            throw new ResourceNotFoundException("Warehouse not found with id: " + warehouseId);
        }
        User user = userRepository.findByIdWithWarehouse(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));
        if (user.getRole() == Role.ADMIN) {
            return true;
        }
        return user.getAssignedWarehouse() != null && user.getAssignedWarehouse().getWarehouseId().equals(warehouseId);
    }

    @Transactional(readOnly = true)
    public void assertCanViewWarehouse(Long warehouseId) {
        if (warehouseId == null) {
            return;
        }
        User user = getCurrentUser();
        if (!canViewWarehouse(user.getUserId(), warehouseId)) {
            throw new AccessDeniedException("Access denied. You do not have permission to view this warehouse.");
        }
    }

    @Transactional(readOnly = true)
    public void assertCanManageWarehouse(Long warehouseId) {
        if (warehouseId == null) {
            throw new BadRequestException("Warehouse ID is required.");
        }
        User user = getCurrentUser();
        if (!canManageWarehouse(user.getUserId(), warehouseId)) {
            throw new AccessDeniedException("Access denied. You can only perform stock operations in your assigned warehouse.");
        }
    }

    @Transactional(readOnly = true)
    public Warehouse getAssignedWarehouse(Long userId) {
        User user = userRepository.findByIdWithWarehouse(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));
        return user.getAssignedWarehouse();
    }

    /**
     * Returns null for ADMIN (= unrestricted access to all warehouses),
     * or the explicit set of viewable warehouse IDs for a STOREKEEPER.
     */
    @Transactional(readOnly = true)
    public Set<Long> getAuthorizedViewWarehouseIds(User user) {
        if (user.getRole() == Role.ADMIN) {
            return null;
        }
        Set<Long> ids = new LinkedHashSet<>();
        if (user.getAssignedWarehouse() != null) {
            ids.add(user.getAssignedWarehouse().getWarehouseId());
        }
        for (WarehouseViewPermission p : permissionRepository.findByUserIdWithDetails(user.getUserId())) {
            ids.add(p.getWarehouse().getWarehouseId());
        }
        return ids;
    }

    @Transactional(readOnly = true)
    public WarehouseAccessContextResponse getAccessContextForCurrentUser() {
        User user = getCurrentUser();
        WarehouseAccessContextResponse ctx = new WarehouseAccessContextResponse();
        ctx.setRole(user.getRole());

        if (user.getRole() == Role.ADMIN) {
            List<WarehouseAccessDto> all = warehouseRepository.findAllByOrderByWarehouseNameAsc().stream()
                    .map(w -> toAccessDto(w, "MANAGE"))
                    .toList();
            ctx.setAssignedWarehouse(null);
            ctx.setViewOnlyWarehouses(List.of());
            ctx.setAccessibleWarehouses(all);
            return ctx;
        }

        WarehouseAccessDto assignedDto = user.getAssignedWarehouse() != null
                ? toAccessDto(user.getAssignedWarehouse(), "MANAGE")
                : null;

        Long assignedId = user.getAssignedWarehouse() != null ? user.getAssignedWarehouse().getWarehouseId() : null;
        List<WarehouseAccessDto> viewOnly = permissionRepository.findByUserIdWithDetails(user.getUserId()).stream()
                .map(WarehouseViewPermission::getWarehouse)
                .filter(w -> assignedId == null || !w.getWarehouseId().equals(assignedId))
                .map(w -> toAccessDto(w, "VIEW_ONLY"))
                .toList();

        List<WarehouseAccessDto> combined = new ArrayList<>();
        if (assignedDto != null) {
            combined.add(assignedDto);
        }
        combined.addAll(viewOnly);

        ctx.setAssignedWarehouse(assignedDto);
        ctx.setViewOnlyWarehouses(viewOnly);
        ctx.setAccessibleWarehouses(combined);
        return ctx;
    }

    @Transactional
    public WarehouseViewPermissionResponse grantViewPermission(Long userId, Long warehouseId, String actingAdminUsername) {
        User targetUser = userRepository.findByIdWithWarehouse(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));

        if (targetUser.getRole() != Role.STOREKEEPER) {
            throw new BadRequestException("Warehouse viewing permissions can only be granted to STOREKEEPER accounts.");
        }

        Warehouse targetWarehouse = warehouseRepository.findById(warehouseId)
                .orElseThrow(() -> new ResourceNotFoundException("Warehouse not found with id: " + warehouseId));

        if (targetUser.getAssignedWarehouse() != null
                && targetUser.getAssignedWarehouse().getWarehouseId().equals(warehouseId)) {
            throw new BadRequestException("Storekeeper already has full operational access to their assigned warehouse.");
        }

        if (permissionRepository.existsByUserUserIdAndWarehouseWarehouseId(userId, warehouseId)) {
            throw new DuplicateResourceException("Viewing permission for warehouse '" + targetWarehouse.getWarehouseName() + "' is already granted to this storekeeper.");
        }

        User adminUser = userRepository.findByUsernameIgnoreCase(actingAdminUsername)
                .orElse(null);

        WarehouseViewPermission permission = new WarehouseViewPermission();
        permission.setUser(targetUser);
        permission.setWarehouse(targetWarehouse);
        permission.setGrantedBy(adminUser);

        WarehouseViewPermission saved = permissionRepository.save(permission);
        return toPermissionResponse(saved);
    }

    @Transactional
    public void revokeViewPermission(Long userId, Long warehouseId) {
        if (!permissionRepository.existsByUserUserIdAndWarehouseWarehouseId(userId, warehouseId)) {
            throw new ResourceNotFoundException("Warehouse viewing permission not found for user " + userId + " and warehouse " + warehouseId);
        }
        permissionRepository.deleteByUserIdAndWarehouseId(userId, warehouseId);
    }

    @Transactional
    public void revokeViewPermissionById(Long permissionId) {
        WarehouseViewPermission perm = permissionRepository.findById(permissionId)
                .orElseThrow(() -> new ResourceNotFoundException("Warehouse viewing permission not found with id: " + permissionId));
        permissionRepository.delete(perm);
    }

    @Transactional(readOnly = true)
    public List<WarehouseViewPermissionResponse> getPermissions(Long userId) {
        List<WarehouseViewPermission> list = userId != null
                ? permissionRepository.findByUserIdWithDetails(userId)
                : permissionRepository.findAllWithDetails();
        return list.stream().map(this::toPermissionResponse).toList();
    }

    public WarehouseAccessDto toAccessDto(Warehouse w, String accessType) {
        return new WarehouseAccessDto(w.getWarehouseId(), w.getWarehouseName(), w.getLocation(), w.getCapacity(), accessType);
    }

    private WarehouseViewPermissionResponse toPermissionResponse(WarehouseViewPermission p) {
        WarehouseViewPermissionResponse dto = new WarehouseViewPermissionResponse();
        dto.setPermissionId(p.getPermissionId());
        dto.setUserId(p.getUser().getUserId());
        dto.setUsername(p.getUser().getUsername());
        dto.setUserFullName(p.getUser().getFullName());
        if (p.getUser().getAssignedWarehouse() != null) {
            dto.setAssignedWarehouseId(p.getUser().getAssignedWarehouse().getWarehouseId());
            dto.setAssignedWarehouseName(p.getUser().getAssignedWarehouse().getWarehouseName());
        }
        dto.setWarehouseId(p.getWarehouse().getWarehouseId());
        dto.setWarehouseName(p.getWarehouse().getWarehouseName());
        dto.setWarehouseLocation(p.getWarehouse().getLocation());
        dto.setGrantedByUsername(p.getGrantedBy() != null ? p.getGrantedBy().getUsername() : null);
        dto.setGrantedAt(p.getGrantedAt());
        return dto;
    }
}
