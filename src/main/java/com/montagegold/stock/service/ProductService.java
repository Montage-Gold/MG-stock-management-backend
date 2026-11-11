package com.montagegold.stock.service;

import com.montagegold.stock.dto.LocationQuantity;
import com.montagegold.stock.dto.ProductImportRow;
import com.montagegold.stock.dto.ProductLiteResponse;
import com.montagegold.stock.dto.ProductRequest;
import com.montagegold.stock.dto.ProductResponse;
import com.montagegold.stock.entity.Category;
import com.montagegold.stock.entity.Product;
import com.montagegold.stock.entity.StockBalance;
import com.montagegold.stock.entity.StorageLocation;
import com.montagegold.stock.exception.BusinessException;
import com.montagegold.stock.repository.ProductRepository;
import com.montagegold.stock.repository.PurchaseOrderLineRepository;
import com.montagegold.stock.repository.StockBalanceRepository;
import com.montagegold.stock.repository.StockMovementRepository;
import com.montagegold.stock.specification.ProductSpecifications;
import com.montagegold.stock.util.Currency;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ProductService {

    private static final int SUGGESTION_LIMIT = 20;

    private final ProductRepository productRepository;
    private final StockMovementRepository stockMovementRepository;
    private final StockBalanceRepository stockBalanceRepository;
    private final PurchaseOrderLineRepository purchaseOrderLineRepository;
    private final CategoryService categoryService;
    private final StorageLocationService storageLocationService;
    private final StockMovementService stockMovementService;


    public Page<ProductResponse> findAll(String search, Long categoryId, Long storageLocationId,
                                         Boolean inAlert, Pageable pageable) {
        Page<Product> page = productRepository.findAll(
                ProductSpecifications.of(search, categoryId, storageLocationId, inAlert), pageable);
        Map<Long, List<LocationQuantity>> balances = balancesOf(page.getContent().stream().map(Product::getId).toList());
        return page.map(p -> toResponse(p, balances.getOrDefault(p.getId(), List.of())));
    }


    public List<ProductResponse> findAllForExport(String search, Long categoryId, Long storageLocationId,
                                                  Boolean inAlert) {
        List<Product> products = new ArrayList<>(productRepository.findAll(
                ProductSpecifications.of(search, categoryId, storageLocationId, inAlert)));
        products.sort((a, b) -> a.getReference().compareToIgnoreCase(b.getReference()));
        Map<Long, List<LocationQuantity>> balances = balancesOf(products.stream().map(Product::getId).toList());
        return products.stream().map(p -> toResponse(p, balances.getOrDefault(p.getId(), List.of()))).toList();
    }

    public List<ProductLiteResponse> findAllLite() {
        return productRepository.findAll((Specification<Product>) null).stream()
                .sorted((a, b) -> a.getName().compareToIgnoreCase(b.getName()))
                .map(p -> toLite(p, null))
                .toList();
    }


    public List<ProductLiteResponse> suggest(String query) {
        if (query == null || query.isBlank()) {
            return List.of();
        }
        List<Product> products = productRepository.findAll(ProductSpecifications.search(query),
                PageRequest.of(0, SUGGESTION_LIMIT, Sort.by("name"))).getContent();
        Map<Long, List<LocationQuantity>> balances = balancesOf(products.stream().map(Product::getId).toList());
        return products.stream().map(p -> toLite(p, balances.getOrDefault(p.getId(), List.of()))).toList();
    }

    public String previewReference(Long categoryId) {
        return categoryService.previewReference(categoryId);
    }

    public ProductResponse findById(Long id) {
        Product product = productRepository.findById(id).orElseThrow(() -> notFound(id));
        return toResponse(product, balancesOf(List.of(id)).getOrDefault(id, List.of()));
    }



    @Transactional
    public ProductResponse create(ProductRequest request) {
        Product product = productRepository.save(newProduct(
                categoryService.getById(request.getCategoryId()),
                request.getName(), request.getDescription(), request.getMinThreshold()));
        return toResponse(product, List.of());
    }


    @Transactional
    public ProductResponse createFromImport(ProductImportRow row) {
        if (row.parseError() != null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "error.raw", row.parseError());
        }
        if (row.name() == null || row.name().isBlank()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "error.import.nameRequired");
        }
        if (row.name().trim().length() > 100) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "error.import.nameTooLong");
        }
        if (row.description() != null && row.description().trim().length() > 255) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "error.import.descriptionTooLong");
        }
        if (row.category() == null || row.category().isBlank()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "error.import.categoryRequired");
        }
        int minThreshold = row.minThreshold() != null ? row.minThreshold() : 0;
        if (minThreshold < 0) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "error.import.negativeThreshold");
        }
        int initialQuantity = row.initialQuantity() != null ? row.initialQuantity() : 0;
        if (initialQuantity < 0) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "error.import.negativeQuantity");
        }

        Category category = categoryService.resolveExisting(row.category());
        StorageLocation location = null;
        if (initialQuantity > 0) {
            if (row.storageLocation() == null || row.storageLocation().isBlank()) {
                throw new BusinessException(HttpStatus.BAD_REQUEST, "error.import.locationRequired");
            }
            if (row.unitPrice() == null || row.unitPrice() <= 0) {
                throw new BusinessException(HttpStatus.BAD_REQUEST, "error.import.priceRequired");
            }
            location = storageLocationService.getActiveByName(row.storageLocation());
        }

        Product product = productRepository.save(newProduct(category, row.name(), row.description(), minThreshold));
        if (location != null) {
            stockMovementService.recordInitialInventory(product, location, initialQuantity,
                    Currency.toMro(row.unitPrice()));
        }
        return toResponse(product, List.of());
    }


    @Transactional
    public ProductResponse update(Long id, ProductRequest request) {
        Product product = productRepository.findById(id).orElseThrow(() -> notFound(id));

        if (!Objects.equals(product.getCategory().getId(), request.getCategoryId())) {
            Category category = categoryService.getById(request.getCategoryId());
            product.setReference(categoryService.allocateReference(category.getId()));
            product.setCategory(category);
        }
        product.setName(request.getName().trim());
        product.setDescription(blankToNull(request.getDescription()));
        product.setMinThreshold(request.getMinThreshold());
        product = productRepository.save(product);
        return toResponse(product, balancesOf(List.of(id)).getOrDefault(id, List.of()));
    }

    @Transactional
    public void delete(Long id) {
        if (!productRepository.existsById(id)) {
            throw notFound(id);
        }
        if (purchaseOrderLineRepository.existsByProductId(id)) {
            throw new BusinessException(HttpStatus.CONFLICT, "error.product.inPurchaseOrder");
        }
        if (stockMovementRepository.existsByProductId(id)) {
            throw new BusinessException(HttpStatus.CONFLICT, "error.product.hasMovements");
        }
        stockBalanceRepository.deleteByProductId(id);
        productRepository.deleteById(id);
    }



    private Product newProduct(Category category, String name, String description, int minThreshold) {
        return Product.builder()
                .reference(categoryService.allocateReference(category.getId()))
                .name(name.trim())
                .description(blankToNull(description))
                .category(category)
                .stockQuantity(0)
                .minThreshold(minThreshold)
                .averageUnitCost(0.0)
                .build();
    }

    Map<Long, List<LocationQuantity>> balancesOf(Collection<Long> productIds) {
        if (productIds.isEmpty()) {
            return new HashMap<>();
        }
        return stockBalanceRepository.findByProductIds(productIds).stream()
                .filter(b -> b.getQuantity() != 0)
                .collect(Collectors.groupingBy(b -> b.getProduct().getId(),
                        Collectors.mapping(ProductService::toLocationQuantity, Collectors.toList())));
    }

    private static LocationQuantity toLocationQuantity(StockBalance b) {
        return new LocationQuantity(b.getStorageLocation().getId(), b.getStorageLocation().getName(), b.getQuantity());
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private BusinessException notFound(Long id) {
        return new BusinessException(HttpStatus.NOT_FOUND, "error.product.notFound", String.valueOf(id));
    }

    private ProductLiteResponse toLite(Product p, List<LocationQuantity> stockByLocation) {
        return ProductLiteResponse.builder()
                .id(p.getId())
                .reference(p.getReference())
                .name(p.getName())
                .description(p.getDescription())
                .category(p.getCategory().getName())
                .stockQuantity(p.getStockQuantity())
                .stockByLocation(stockByLocation)
                .build();
    }

    ProductResponse toResponse(Product p, List<LocationQuantity> stockByLocation) {
        Double averageCost = Currency.toMru(p.getAverageUnitCost());
        return ProductResponse.builder()
                .id(p.getId())
                .reference(p.getReference())
                .legacyReference(p.getLegacyReference())
                .name(p.getName())
                .description(p.getDescription())
                .categoryId(p.getCategory().getId())
                .category(p.getCategory().getName())
                .categoryCode(p.getCategory().getCode())
                .stockQuantity(p.getStockQuantity())
                .stockByLocation(stockByLocation)
                .minThreshold(p.getMinThreshold())
                .averageUnitCost(averageCost)
                .stockValue(averageCost * p.getStockQuantity())
                .inAlert(p.getStockQuantity() <= p.getMinThreshold())
                .createdDate(p.getCreatedDate())
                .updatedDate(p.getUpdatedDate())
                .build();
    }
}
