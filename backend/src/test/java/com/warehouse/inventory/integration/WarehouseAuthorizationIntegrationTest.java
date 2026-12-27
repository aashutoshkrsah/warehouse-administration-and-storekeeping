package com.warehouse.inventory.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.warehouse.inventory.entity.Category;
import com.warehouse.inventory.entity.Item;
import com.warehouse.inventory.entity.Role;
import com.warehouse.inventory.entity.Supplier;
import com.warehouse.inventory.entity.User;
import com.warehouse.inventory.entity.Warehouse;
import com.warehouse.inventory.repository.CategoryRepository;
import com.warehouse.inventory.repository.ItemRepository;
import com.warehouse.inventory.repository.SupplierRepository;
import com.warehouse.inventory.repository.UserRepository;
import com.warehouse.inventory.repository.WarehouseRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class WarehouseAuthorizationIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private WarehouseRepository warehouseRepository;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private ItemRepository itemRepository;
    @Autowired private SupplierRepository supplierRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private Warehouse bengaluru;
    private Warehouse delhi;
    private Warehouse mumbai;
    private Item laptopItem;
    private Supplier supplier;
    private User amit;
    private User rahul;
    private User testAdmin;

    private String adminToken;
    private String amitToken;
    private String rahulToken;

    @BeforeEach
    void setUp() throws Exception {
        bengaluru = saveWarehouse("IT-Bengaluru Warehouse", "Bengaluru", 8000);
        delhi = saveWarehouse("IT-Delhi Warehouse", "Delhi", 6000);
        mumbai = saveWarehouse("IT-Mumbai Warehouse", "Mumbai", 7000);

        Category category = categoryRepository.save(new Category("IT-Hardware-" + System.nanoTime()));

        laptopItem = new Item();
        laptopItem.setItemName("IT-Laptop-" + System.nanoTime());
        laptopItem.setCategory(category);
        laptopItem.setUnit("Units");
        laptopItem.setReorderLevel(10);
        laptopItem.setUnitPrice(new BigDecimal("1200.00"));
        laptopItem = itemRepository.save(laptopItem);

        supplier = new Supplier();
        supplier.setSupplierName("IT Supplier");
        supplier.setContactPerson("Vikram");
        supplier.setPhone("+91-9988776655");
        supplier.setEmail("it.supplier." + System.nanoTime() + "@example.com");
        supplier = supplierRepository.save(supplier);

        testAdmin = createUser("IT Admin", "it_admin", "it_admin@warehouse.local", "Test@1234", Role.ADMIN, null);
        amit = createUser("Amit Kumar", "it_amit", "it_amit@warehouse.local", "Test@1234", Role.STOREKEEPER, bengaluru);
        rahul = createUser("Rahul Verma", "it_rahul", "it_rahul@warehouse.local", "Test@1234", Role.STOREKEEPER, delhi);

        adminToken = login("/api/auth/admin/login", "it_admin", "Test@1234");
        amitToken = login("/api/auth/login", "it_amit", "Test@1234");
        rahulToken = login("/api/auth/login", "it_rahul", "Test@1234");
    }

    @Test
    void test1_storekeeperReceivesStockInAssignedWarehouse_succeeds() throws Exception {
        Map<String, Object> receiptPayload = Map.of(
                "itemId", laptopItem.getItemId(),
                "warehouseId", bengaluru.getWarehouseId(),
                "supplierId", supplier.getSupplierId(),
                "quantity", 100,
                "unitCost", 1150.00,
                "receiptDate", LocalDate.now().toString(),
                "referenceNo", "IT-RCPT-BLR-001"
        );

        mockMvc.perform(post("/api/stock-receipts")
                        .header("Authorization", "Bearer " + amitToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(receiptPayload)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.warehouseId", is(bengaluru.getWarehouseId().intValue())))
                .andExpect(jsonPath("$.availableStockAfter", is(100)));
    }

    @Test
    void test2_storekeeperReceivesStockInOtherWarehouse_returns403() throws Exception {
        Map<String, Object> receiptPayload = Map.of(
                "itemId", laptopItem.getItemId(),
                "warehouseId", delhi.getWarehouseId(),
                "supplierId", supplier.getSupplierId(),
                "quantity", 100,
                "unitCost", 1150.00,
                "receiptDate", LocalDate.now().toString(),
                "referenceNo", "IT-RCPT-DEL-FORBIDDEN"
        );

        mockMvc.perform(post("/api/stock-receipts")
                        .header("Authorization", "Bearer " + amitToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(receiptPayload)))
                .andExpect(status().isForbidden());
    }

    @Test
    void test3_storekeeperIssuesStockFromOtherWarehouse_returns403() throws Exception {
        receiveAsAdmin(delhi, 50, "IT-ADMIN-DEL-SEED");

        Map<String, Object> issuePayload = Map.of(
                "itemId", laptopItem.getItemId(),
                "warehouseId", delhi.getWarehouseId(),
                "quantity", 20,
                "issueDate", LocalDate.now().toString(),
                "issuedTo", "IT Dept",
                "referenceNo", "IT-ISS-DEL-FORBIDDEN"
        );

        mockMvc.perform(post("/api/stock-issues")
                        .header("Authorization", "Bearer " + amitToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(issuePayload)))
                .andExpect(status().isForbidden());
    }

    @Test
    void test4_5_6_grantViewPermission_allowsView_deniesWrite_thenRevokeDeniesView() throws Exception {
        receiveAsAdmin(delhi, 40, "IT-ADMIN-DEL-VIEW");

        // Before grant: Amit cannot view Delhi stock
        mockMvc.perform(get("/api/stock")
                        .param("warehouseId", delhi.getWarehouseId().toString())
                        .header("Authorization", "Bearer " + amitToken))
                .andExpect(status().isForbidden());

        // Admin grants Amit view-only permission for Delhi
        mockMvc.perform(post("/api/warehouse-permissions")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "userId", amit.getUserId(),
                                "warehouseId", delhi.getWarehouseId()
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.warehouseId", is(delhi.getWarehouseId().intValue())));

        // TEST 4: Amit can now open Delhi inventory
        mockMvc.perform(get("/api/stock")
                        .param("warehouseId", delhi.getWarehouseId().toString())
                        .header("Authorization", "Bearer " + amitToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].warehouseId", is(delhi.getWarehouseId().intValue())))
                .andExpect(jsonPath("$[0].availableStock", is(40)));

        // TEST 5: Amit STILL cannot modify Delhi inventory (receipt / issue / warehouse edit)
        mockMvc.perform(post("/api/stock-receipts")
                        .header("Authorization", "Bearer " + amitToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "itemId", laptopItem.getItemId(),
                                "warehouseId", delhi.getWarehouseId(),
                                "supplierId", supplier.getSupplierId(),
                                "quantity", 10,
                                "unitCost", 1100.00,
                                "receiptDate", LocalDate.now().toString(),
                                "referenceNo", "IT-RCPT-DEL-VIEWONLY-FAIL"
                        ))))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/stock-issues")
                        .header("Authorization", "Bearer " + amitToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "itemId", laptopItem.getItemId(),
                                "warehouseId", delhi.getWarehouseId(),
                                "quantity", 5,
                                "issueDate", LocalDate.now().toString(),
                                "issuedTo", "Unauthorized",
                                "referenceNo", "IT-ISS-DEL-VIEWONLY-FAIL"
                        ))))
                .andExpect(status().isForbidden());

        // TEST 6: Admin revokes Amit's Delhi view permission -> Amit gets 403 again
        mockMvc.perform(delete("/api/warehouse-permissions")
                        .param("userId", amit.getUserId().toString())
                        .param("warehouseId", delhi.getWarehouseId().toString())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/stock")
                        .param("warehouseId", delhi.getWarehouseId().toString())
                        .header("Authorization", "Bearer " + amitToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void test7_storekeeperCannotChangeOwnWarehouseAssignmentOrGrantPermission() throws Exception {
        mockMvc.perform(put("/api/users/" + amit.getUserId())
                        .header("Authorization", "Bearer " + amitToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Amit Kumar",
                                "username", "it_amit",
                                "email", "it_amit@warehouse.local",
                                "role", "STOREKEEPER",
                                "assignedWarehouseId", delhi.getWarehouseId(),
                                "active", true
                        ))))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/warehouse-permissions")
                        .header("Authorization", "Bearer " + amitToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "userId", amit.getUserId(),
                                "warehouseId", mumbai.getWarehouseId()
                        ))))
                .andExpect(status().isForbidden());
    }

    @Test
    void test8_adminCanAccessAllWarehouses() throws Exception {
        receiveAsAdmin(bengaluru, 10, "IT-ADM-BLR");
        receiveAsAdmin(delhi, 20, "IT-ADM-DEL");
        receiveAsAdmin(mumbai, 30, "IT-ADM-MUM");

        mockMvc.perform(get("/api/warehouses")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].warehouseId", hasItem(bengaluru.getWarehouseId().intValue())))
                .andExpect(jsonPath("$[*].warehouseId", hasItem(delhi.getWarehouseId().intValue())))
                .andExpect(jsonPath("$[*].warehouseId", hasItem(mumbai.getWarehouseId().intValue())));

        mockMvc.perform(get("/api/stock").param("warehouseId", bengaluru.getWarehouseId().toString())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/stock").param("warehouseId", delhi.getWarehouseId().toString())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/stock").param("warehouseId", mumbai.getWarehouseId().toString())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    @Test
    void test9_storekeeperTamperingWarehouseIdInApiRequests_returns403Or404() throws Exception {
        mockMvc.perform(get("/api/warehouses/" + mumbai.getWarehouseId())
                        .header("Authorization", "Bearer " + amitToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/reports/movements")
                        .param("warehouseId", mumbai.getWarehouseId().toString())
                        .header("Authorization", "Bearer " + amitToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/dashboard/summary")
                        .param("warehouseId", mumbai.getWarehouseId().toString())
                        .header("Authorization", "Bearer " + amitToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/stock")
                        .param("warehouseId", "9999999")
                        .header("Authorization", "Bearer " + amitToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void test10_twoStorekeepersOperateInSeparateWarehousesIndependently() throws Exception {
        // Amit receives 80 in Bengaluru; Rahul receives 60 in Delhi
        mockMvc.perform(post("/api/stock-receipts")
                        .header("Authorization", "Bearer " + amitToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "itemId", laptopItem.getItemId(),
                                "warehouseId", bengaluru.getWarehouseId(),
                                "supplierId", supplier.getSupplierId(),
                                "quantity", 80,
                                "unitCost", 1100.00,
                                "receiptDate", LocalDate.now().toString(),
                                "referenceNo", "IT-T10-BLR-R"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.availableStockAfter", is(80)));

        mockMvc.perform(post("/api/stock-receipts")
                        .header("Authorization", "Bearer " + rahulToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "itemId", laptopItem.getItemId(),
                                "warehouseId", delhi.getWarehouseId(),
                                "supplierId", supplier.getSupplierId(),
                                "quantity", 60,
                                "unitCost", 1100.00,
                                "receiptDate", LocalDate.now().toString(),
                                "referenceNo", "IT-T10-DEL-R"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.availableStockAfter", is(60)));

        // Amit issues 15 from Bengaluru -> 65 left in Bengaluru; Rahul issues 25 from Delhi -> 35 left in Delhi
        mockMvc.perform(post("/api/stock-issues")
                        .header("Authorization", "Bearer " + amitToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "itemId", laptopItem.getItemId(),
                                "warehouseId", bengaluru.getWarehouseId(),
                                "quantity", 15,
                                "issueDate", LocalDate.now().toString(),
                                "issuedTo", "Bengaluru Floor",
                                "referenceNo", "IT-T10-BLR-I"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.availableStockAfter", is(65)));

        mockMvc.perform(post("/api/stock-issues")
                        .header("Authorization", "Bearer " + rahulToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "itemId", laptopItem.getItemId(),
                                "warehouseId", delhi.getWarehouseId(),
                                "quantity", 25,
                                "issueDate", LocalDate.now().toString(),
                                "issuedTo", "Delhi Dispatch",
                                "referenceNo", "IT-T10-DEL-I"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.availableStockAfter", is(35)));

        // Cross-check each storekeeper sees only their warehouse balance
        mockMvc.perform(get("/api/stock")
                        .param("itemId", laptopItem.getItemId().toString())
                        .header("Authorization", "Bearer " + amitToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()", is(1)))
                .andExpect(jsonPath("$[0].warehouseId", is(bengaluru.getWarehouseId().intValue())))
                .andExpect(jsonPath("$[0].availableStock", is(65)));

        mockMvc.perform(get("/api/stock")
                        .param("itemId", laptopItem.getItemId().toString())
                        .header("Authorization", "Bearer " + rahulToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()", is(1)))
                .andExpect(jsonPath("$[0].warehouseId", is(delhi.getWarehouseId().intValue())))
                .andExpect(jsonPath("$[0].availableStock", is(35)));
    }

    private Warehouse saveWarehouse(String name, String location, int capacity) {
        Warehouse w = new Warehouse();
        w.setWarehouseName(name + "-" + System.nanoTime());
        w.setLocation(location);
        w.setCapacity(capacity);
        return warehouseRepository.save(w);
    }

    private User createUser(String fullName, String username, String email, String rawPassword, Role role, Warehouse warehouse) {
        User u = new User();
        u.setFullName(fullName);
        u.setUsername(username);
        u.setEmail(email);
        u.setPasswordHash(passwordEncoder.encode(rawPassword));
        u.setRole(role);
        u.setAssignedWarehouse(warehouse);
        u.setActive(true);
        return userRepository.save(u);
    }

    private String login(String endpoint, String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post(endpoint)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "usernameOrEmail", username,
                                "password", password,
                                "rememberMe", false
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("token").asText();
    }

    private void receiveAsAdmin(Warehouse warehouse, int qty, String ref) throws Exception {
        mockMvc.perform(post("/api/stock-receipts")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "itemId", laptopItem.getItemId(),
                                "warehouseId", warehouse.getWarehouseId(),
                                "supplierId", supplier.getSupplierId(),
                                "quantity", qty,
                                "unitCost", 1100.00,
                                "receiptDate", LocalDate.now().toString(),
                                "referenceNo", ref
                        ))))
                .andExpect(status().isCreated());
    }
}
