package com.montagegold.stock.config;

import com.montagegold.stock.entity.Category;
import com.montagegold.stock.entity.Permit;
import com.montagegold.stock.entity.Product;
import com.montagegold.stock.entity.StockBalance;
import com.montagegold.stock.entity.StockMovement;
import com.montagegold.stock.entity.StorageLocation;
import com.montagegold.stock.entity.Supplier;
import com.montagegold.stock.entity.User;
import com.montagegold.stock.enums.MovementType;
import com.montagegold.stock.enums.Role;
import com.montagegold.stock.repository.CategoryRepository;
import com.montagegold.stock.repository.PermitRepository;
import com.montagegold.stock.repository.ProductRepository;
import com.montagegold.stock.repository.StockBalanceRepository;
import com.montagegold.stock.repository.StockMovementRepository;
import com.montagegold.stock.repository.StorageLocationRepository;
import com.montagegold.stock.repository.SupplierRepository;
import com.montagegold.stock.repository.UserRepository;
import com.montagegold.stock.util.Currency;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Données de démonstration, uniquement sur une base vide. Les lieux de stockage
 * (NKTT, Zouerate, Camp) sont créés par la migration V4.
 */
@Slf4j
@Component
// Les comptes/produits de demonstration ne doivent jamais etre crees en production :
// activer uniquement en local via SEED_DATA=true (.env.local).
@ConditionalOnProperty(name = "application.seed-data.enabled", havingValue = "true")
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final SupplierRepository supplierRepository;
    private final CategoryRepository categoryRepository;
    private final StockMovementRepository stockMovementRepository;
    private final StockBalanceRepository stockBalanceRepository;
    private final StorageLocationRepository storageLocationRepository;
    private final PermitRepository permitRepository;
    private final PasswordEncoder passwordEncoder;

    private Category category(String name, String code) {
        return categoryRepository.findByNameIgnoreCase(name)
                .orElseGet(() -> categoryRepository.save(Category.builder().name(name).code(code).build()));
    }

    /** Produit avec une entrée « Inventaire initial » (prix en MRU) dans le lieu donné. */
    private void seedProduct(User user, Category category, StorageLocation location, String name,
                             String description, int initialQuantity, int minThreshold, double unitPriceMru) {
        int sequence = category.getLastSequence() + 1;
        category.setLastSequence(sequence);
        categoryRepository.save(category);

        double priceMro = Currency.toMro(unitPriceMru);
        Product product = productRepository.save(Product.builder()
                .reference(String.format("%s-%03d", category.getCode(), sequence))
                .name(name).description(description)
                .category(category).stockQuantity(initialQuantity)
                .minThreshold(minThreshold)
                .averageUnitCost(initialQuantity > 0 ? priceMro : 0.0)
                .build());
        if (initialQuantity > 0) {
            stockBalanceRepository.save(StockBalance.builder()
                    .product(product).storageLocation(location).quantity(initialQuantity).build());
            stockMovementRepository.save(StockMovement.builder()
                    .product(product)
                    .type(MovementType.IN)
                    .quantity(initialQuantity)
                    .storageLocation(location)
                    .reason("Inventaire initial")
                    .unitPrice(priceMro)
                    .user(user)
                    .build());
        }
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (userRepository.count() == 0) {
            userRepository.save(User.builder()
                    .username("admin")
                    .password(passwordEncoder.encode("admin123"))
                    .fullName("Administrator")
                    .role(Role.ADMIN)
                    .build());

            userRepository.save(User.builder()
                    .username("manager")
                    .password(passwordEncoder.encode("manager123"))
                    .fullName("Stock Manager")
                    .role(Role.MANAGEMENT)
                    .build());

            log.info("Default accounts created: admin/admin123, manager/manager123");
        }

        if (productRepository.count() == 0) {
            StorageLocation nktt = storageLocationRepository.findByNameIgnoreCase("NKTT").orElse(null);
            StorageLocation zouerate = storageLocationRepository.findByNameIgnoreCase("Zouerate").orElse(nktt);
            userRepository.findByUsername("admin").ifPresent(admin -> {
                if (nktt == null) {
                    return;
                }
                Category it = category("Informatique", "INF");
                Category stationery = category("Fournitures de bureau", "FOB");
                seedProduct(admin, it, nktt, "HP Portable Laptop",
                        "HP ProBook 15 inches - i5 8GB RAM", 15, 5, 45000.0);
                seedProduct(admin, it, zouerate, "Canon Printer",
                        "Mono laser printer", 3, 5, 18000.0);
                seedProduct(admin, stationery, nktt, "A4 Paper Ream",
                        "Office paper 80g - pack of 500 sheets", 120, 30, 350.0);
                seedProduct(admin, it, nktt, "Black Toner",
                        "Compatible toner cartridge for Canon", 8, 10, 2500.0);
            });
            log.info("Sample products created");
        }

        if (supplierRepository.count() == 0) {
            supplierRepository.save(Supplier.builder()
                    .nif("FRS-001").name("TechnoImport SARL")
                    .phone("+222 45 25 12 34").email("contact@technoimport.mr")
                    .address("Industrial zone, Nouakchott").build());

            supplierRepository.save(Supplier.builder()
                    .nif("FRS-002").name("Bureau Plus")
                    .phone("+222 45 29 87 65")
                    .address("Avenue Charles de Gaulle, Nouakchott").build());

            supplierRepository.save(Supplier.builder()
                    .nif("FRS-003").name("Mauritania Supplies")
                    .phone("+222 46 33 21 09").build());

            log.info("Sample suppliers created");
        }

        if (permitRepository.count() == 0) {
            permitRepository.save(Permit.builder().code("PERMIT-DEMO-01").label("Permit de démonstration 1").build());
            permitRepository.save(Permit.builder().code("PERMIT-DEMO-02").label("Permit de démonstration 2").build());
            log.info("Sample permits created");
        }
    }
}
