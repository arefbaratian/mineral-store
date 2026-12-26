
package com.aref.mineral_store.product;

import com.aref.mineral_store.product.translation.ProductLanguage;
import com.aref.mineral_store.product.translation.ProductTranslation;
import com.aref.mineral_store.product.translation.ProductTranslationRepository;

import com.aref.mineral_store.common.exception.DuplicateProductCodeException;
import com.aref.mineral_store.product.image.ProductImage;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import com.aref.mineral_store.product.dto.*;
import com.aref.mineral_store.common.exception.ResourceNotFoundException;
import com.aref.mineral_store.common.exception.ImageStorageException;

import com.aref.mineral_store.product.image.ProductImageStorageService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final ProductImageStorageService storageService;
    private final ProductTranslationRepository translationRepository;

    private static final Logger log = LoggerFactory.getLogger(ProductService.class);

    private Product findProductOrThrow(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Product with ID " + id + " was not found"
                        )
                );
    }

    public ProductService(
            ProductRepository productRepository,
            ProductImageStorageService storageService,
            ProductTranslationRepository translationRepository
    ) {
        this.productRepository = productRepository;
        this.storageService = storageService;
        this.translationRepository = translationRepository;
    }

    // CREATE
    @Transactional
    public ProductResponse createProduct(ProductRequest request) {

        ensureCodeIsAvailableForCreate(request.code());

        Product product = new Product(
                null,
                request.name(),
                request.price(),
                request.category(),
                request.description(),
                request.active() == null || request.active(),
                request.code(),
                request.weightGrams(),
                request.dimensions()
        );

        Product savedProduct = productRepository.save(product);

        return toProductResponse(savedProduct);
    }

    private ProductResponse toProductResponse(
            Product product,
            String requestedLanguage
    ) {

        String actualLanguage = requestedLanguage;
        String name = product.getName();
        String description = product.getDescription();

        if (!ProductLanguage.DEFAULT_LANGUAGE.equals(requestedLanguage)) {

            ProductTranslation translation = translationRepository
                    .findByProductIdAndLanguageCode(
                            product.getId(),
                            requestedLanguage
                    )
                    .orElse(null);

            if (translation != null) {
                name = translation.getName();
                description = translation.getDescription();
            } else {
                actualLanguage = ProductLanguage.DEFAULT_LANGUAGE;
            }
        }

        return new ProductResponse(
                product.getId(),
                name,
                product.getPrice(),
                product.getCategory(),
                description,
                product.isActive(),
                product.getCode(),
                product.getWeightGrams(),
                product.getDimensions(),
                actualLanguage
        );
    }

    private ProductResponse toProductResponse(Product product) {
        return toProductResponse(
                product,
                ProductLanguage.DEFAULT_LANGUAGE
        );
    }

    // READ ALL
    @Transactional(readOnly = true)
    public List<ProductResponse> getAllProducts(String languageCode) {

        String normalizedLanguage = ProductLanguage.normalize(languageCode);

        return productRepository.findAll()
                .stream()
                .map(product ->
                        toProductResponse(product, normalizedLanguage)
                )
                .toList();
    }



    // READ BY ID
    @Transactional(readOnly = true)
    public ProductResponse getProductById(
            Long id,
            String languageCode
    ) {

        String normalizedLanguage = ProductLanguage.normalize(languageCode);

        Product product = findProductOrThrow(id);

        return toProductResponse(product, normalizedLanguage);
    }

    // UPDATE
    @Transactional
    public ProductResponse updateProduct(
            Long id,
            ProductUpdateRequest request) {

        Product existingProduct = findProductOrThrow(id);

        ensureCodeIsAvailableForUpdate(request.code(), id);

        existingProduct.setName(request.name());
        existingProduct.setPrice(request.price());
        existingProduct.setCategory(request.category());
        existingProduct.setDescription(request.description());
        existingProduct.setActive(request.active());

        existingProduct.setCode(request.code());
        existingProduct.setWeightGrams(request.weightGrams());
        existingProduct.setDimensions(request.dimensions());

        Product savedProduct = productRepository.save(existingProduct);

        return toProductResponse(savedProduct);
    }

    // PATCH
    @Transactional
    public ProductResponse patchProduct(
            Long id,
            ProductPatchRequest request) {

        Product existingProduct = findProductOrThrow(id);

        ensureCodeIsAvailableForUpdate(request.code(), id);

        if (request.name() != null) {
            existingProduct.setName(request.name());
        }

        if (request.price() != null) {
            existingProduct.setPrice(request.price());
        }

        if (request.category() != null) {
            existingProduct.setCategory(request.category());
        }

        if (request.description() != null) {
            existingProduct.setDescription(request.description());
        }

        if (request.active() != null) {
            existingProduct.setActive(request.active());
        }

        if (request.code() != null) {
            existingProduct.setCode(request.code());
        }

        if (request.weightGrams() != null) {
            existingProduct.setWeightGrams(request.weightGrams());
        }

        if (request.dimensions() != null) {
            existingProduct.setDimensions(request.dimensions());
        }

        Product savedProduct = productRepository.save(existingProduct);

        return toProductResponse(savedProduct);
    }

    // DELETE
    @Transactional
    public void deleteProduct(Long id) {

        // 1. Find the product.
        Product product = findProductOrThrow(id);

        // 2. Collect all associated image storage keys.
        List<String> storageKeys = product.getImages()
                .stream()
                .map(ProductImage::getStorageKey)
                .toList();

        // 3. Delete the product and its associated image records.
        productRepository.delete(product);

        // 4. Delete physical files only after successful DB commit.
        if (!storageKeys.isEmpty()) {

            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {

                        @Override
                        public void afterCommit() {

                            for (String storageKey : storageKeys) {

                                try {
                                    storageService.delete(storageKey);

                                } catch (ImageStorageException exception) {

                                    log.error(
                                            "Could not delete image file after product deletion. Storage key: {}",
                                            storageKey,
                                            exception
                                    );
                                }
                            }
                        }
                    }
            );
        }
    }

    // Checks whether the given code is already assigned to any existing product.
    private void ensureCodeIsAvailableForCreate(String code) {
        if (code != null && productRepository.existsByCode(code)) {
            throw new DuplicateProductCodeException(
                    "A product with this code already exists"
            );
        }
    }

    // Checks whether the given code is assigned to another product,
    // excluding the product currently being updated.
    private void ensureCodeIsAvailableForUpdate(String code, Long productId) {
        if (code != null && productRepository.existsByCodeAndIdNot(code, productId)) {
            throw new DuplicateProductCodeException(
                    "A product with this code already exists"
            );
        }
    }
}
