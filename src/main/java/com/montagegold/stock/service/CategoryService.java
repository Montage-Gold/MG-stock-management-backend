package com.montagegold.stock.service;

import com.montagegold.stock.dto.CategoryRequest;
import com.montagegold.stock.dto.CategoryResponse;
import com.montagegold.stock.entity.Category;
import com.montagegold.stock.entity.Product;
import com.montagegold.stock.exception.BusinessException;
import com.montagegold.stock.repository.CategoryRepository;
import com.montagegold.stock.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

/**
 * Catégories (CDC 3.3) : nom unique et code court unique, préfixe des
 * références produits « CODE-NNN » avec une séquence propre à chaque catégorie.
 */
@Service
@RequiredArgsConstructor
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;

    public Page<CategoryResponse> findAll(String search, Pageable pageable) {
        if (search != null && !search.isBlank()) {
            return categoryRepository
                    .findByNameContainingIgnoreCaseOrCodeContainingIgnoreCase(search.trim(), search.trim(), pageable)
                    .map(this::toResponse);
        }
        return categoryRepository.findAll(pageable).map(this::toResponse);
    }

    public List<CategoryResponse> findAllList() {
        return categoryRepository.findAll(Sort.by("name")).stream().map(this::toResponse).toList();
    }

    public CategoryResponse findById(Long id) {
        return toResponse(getById(id));
    }

    public Category getById(Long id) {
        return categoryRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Catégorie introuvable (id=" + id + ")", HttpStatus.NOT_FOUND));
    }

    /**
     * Résolution d'une catégorie existante par code ou par nom (import Excel).
     * Une catégorie inconnue n'est jamais créée implicitement.
     */
    public Category resolveExisting(String codeOrName) {
        String value = codeOrName.trim();
        return categoryRepository.findByCodeIgnoreCase(value)
                .or(() -> categoryRepository.findByNameIgnoreCase(value))
                .orElseThrow(() -> new BusinessException(
                        "Catégorie inconnue : « " + value + " » (créez-la d'abord dans Catégories)",
                        HttpStatus.BAD_REQUEST));
    }

    /** Aperçu de la prochaine référence d'une catégorie (sans la réserver). */
    public String previewReference(Long categoryId) {
        Category category = getById(categoryId);
        int sequence = category.getLastSequence() + 1;
        String reference = format(category.getCode(), sequence);
        while (productRepository.existsByReference(reference)) {
            reference = format(category.getCode(), ++sequence);
        }
        return reference;
    }

    /**
     * Réserve la prochaine référence d'une catégorie : code + séquence propre à la
     * catégorie. La catégorie est verrouillée pour éviter deux références identiques.
     */
    @Transactional
    public String allocateReference(Long categoryId) {
        Category category = categoryRepository.findByIdForUpdate(categoryId)
                .orElseThrow(() -> new BusinessException(
                        "Catégorie introuvable (id=" + categoryId + ")", HttpStatus.NOT_FOUND));
        int sequence = category.getLastSequence() + 1;
        String reference = format(category.getCode(), sequence);
        while (productRepository.existsByReference(reference)) {
            reference = format(category.getCode(), ++sequence);
        }
        category.setLastSequence(sequence);
        return reference;
    }

    @Transactional
    public CategoryResponse create(CategoryRequest request) {
        String name = request.getName().trim();
        String code = normalizeCode(request.getCode());
        if (categoryRepository.existsByNameIgnoreCase(name)) {
            throw new BusinessException("Cette catégorie existe déjà", HttpStatus.CONFLICT);
        }
        if (categoryRepository.existsByCodeIgnoreCase(code)) {
            throw new BusinessException("Ce code de catégorie est déjà utilisé : " + code, HttpStatus.CONFLICT);
        }
        Category category = Category.builder()
                .name(name)
                .code(code)
                .description(blankToNull(request.getDescription()))
                .build();
        return toResponse(categoryRepository.save(category));
    }

    /**
     * Modification. Si le code change, les références des produits de la
     * catégorie suivent le nouveau préfixe (la séquence est conservée).
     */
    @Transactional
    public CategoryResponse update(Long id, CategoryRequest request) {
        Category category = getById(id);
        String name = request.getName().trim();
        String code = normalizeCode(request.getCode());

        categoryRepository.findByNameIgnoreCaseAndIdNot(name, id).ifPresent(c -> {
            throw new BusinessException("Cette catégorie existe déjà", HttpStatus.CONFLICT);
        });
        categoryRepository.findByCodeIgnoreCaseAndIdNot(code, id).ifPresent(c -> {
            throw new BusinessException("Ce code de catégorie est déjà utilisé : " + code, HttpStatus.CONFLICT);
        });

        String oldPrefix = category.getCode() + "-";
        if (!category.getCode().equals(code)) {
            for (Product product : productRepository.findByCategoryId(id)) {
                if (product.getReference().startsWith(oldPrefix)) {
                    String renamed = code + "-" + product.getReference().substring(oldPrefix.length());
                    if (productRepository.existsByReference(renamed)) {
                        throw new BusinessException(
                                "Impossible de renommer le code : la référence " + renamed + " existe déjà",
                                HttpStatus.CONFLICT);
                    }
                    product.setReference(renamed);
                }
            }
        }

        category.setName(name);
        category.setCode(code);
        category.setDescription(blankToNull(request.getDescription()));
        return toResponse(categoryRepository.save(category));
    }

    @Transactional
    public void delete(Long id) {
        Category category = getById(id);
        if (productRepository.existsByCategoryId(category.getId())) {
            throw new BusinessException(
                    "Impossible de supprimer cette catégorie : des produits lui sont associés",
                    HttpStatus.CONFLICT);
        }
        categoryRepository.delete(category);
    }

    static String format(String code, int sequence) {
        return String.format("%s-%03d", code, sequence);
    }

    private static String normalizeCode(String code) {
        return code.trim().toUpperCase(Locale.ROOT);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private CategoryResponse toResponse(Category c) {
        return CategoryResponse.builder()
                .id(c.getId())
                .name(c.getName())
                .code(c.getCode())
                .description(c.getDescription())
                .createdDate(c.getCreatedDate())
                .build();
    }
}
