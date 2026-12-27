package com.warehouse.inventory.config;

import com.warehouse.inventory.entity.Role;
import com.warehouse.inventory.entity.User;
import com.warehouse.inventory.entity.Warehouse;
import com.warehouse.inventory.repository.UserRepository;
import com.warehouse.inventory.repository.WarehouseRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

@Configuration
public class UserSeedConfig {

    @Bean
    public CommandLineRunner seedDefaultUsers(
            UserRepository userRepository,
            WarehouseRepository warehouseRepository,
            PasswordEncoder passwordEncoder
    ) {
        return args -> {
            List<Warehouse> warehouses = warehouseRepository.findAllByOrderByWarehouseNameAsc();
            Warehouse defaultWarehouse = warehouses.isEmpty() ? null : warehouses.get(0);

            if (!userRepository.existsByUsernameIgnoreCase("admin")) {
                User admin = new User();
                admin.setFullName("System Administrator");
                admin.setUsername("admin");
                admin.setEmail("admin@warehouse.com");
                admin.setPasswordHash(passwordEncoder.encode("Admin@123"));
                admin.setRole(Role.ADMIN);
                admin.setAssignedWarehouse(null);
                admin.setActive(true);
                userRepository.save(admin);
            }

            if (!userRepository.existsByUsernameIgnoreCase("storekeeper")) {
                User storekeeper = new User();
                storekeeper.setFullName("Alex Rivera");
                storekeeper.setUsername("storekeeper");
                storekeeper.setEmail("storekeeper@warehouse.com");
                storekeeper.setPasswordHash(passwordEncoder.encode("Store@123"));
                storekeeper.setRole(Role.STOREKEEPER);
                storekeeper.setAssignedWarehouse(defaultWarehouse);
                storekeeper.setActive(true);
                userRepository.save(storekeeper);
            }

            // Ensure any existing storekeeper accounts without an assigned warehouse get linked to a default warehouse
            if (defaultWarehouse != null) {
                for (User existing : userRepository.findAllWithWarehouseOrderByUserIdAsc()) {
                    if (existing.getRole() == Role.STOREKEEPER && existing.getAssignedWarehouse() == null) {
                        existing.setAssignedWarehouse(defaultWarehouse);
                        userRepository.save(existing);
                    }
                }
            }
        };
    }
}
