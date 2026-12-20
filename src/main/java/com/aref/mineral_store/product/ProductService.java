
package com.aref.mineral_store.product;

import com.aref.mineral_store.product.image.ProductImage;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.aref.mineral_store.product.dto.*;
import com.aref.mineral_store.common.exception.ResourceNotFoundException;

import com.aref.mineral_store.product.image.ProductImageStorageService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.io.IOException;
import java.util.ArrayList;

@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final ProductImageStorageService storageService;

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
            ProductImageStorageService storageService
    ) {
        this.productRepository = productRepository;
        this.storageService = storageService;
    }

    // CREATE
    @Transactional
    public ProductResponse createProduct(ProductRequest request) {

        Product product = new Product(
                null,
                request.name(),
                request.price(),
                request.category(),
                request.description(),
                request.active() == null || request.active()
        );

        Product savedProduct = productRepository.save(product);

        return toProductResponse(savedProduct);
    }

    private ProductResponse toProductResponse(Product product) {

        return new ProductResponse(
                product.getId(),
                product.getName(),
                product.getPrice(),
                product.getCategory(),
                product.getDescription(),
                product.isActive()
        );
    }

    // READ ALL
    @Transactional(readOnly = true)
    public List<ProductResponse> getAllProducts() {
        return productRepository.findAll()
                .stream()
                .map(this::toProductResponse)
                .toList();
    }

    // READ BY ID
    @Transactional(readOnly = true)
    public ProductResponse getProductById(Long id) {

        Product product = findProductOrThrow(id);

        return toProductResponse(product);
    }

    // UPDATE
    @Transactional
    public ProductResponse updateProduct(
            Long id,
            ProductUpdateRequest request) {

        Product existingProduct = findProductOrThrow(id);

        existingProduct.setName(request.name());
        existingProduct.setPrice(request.price());
        existingProduct.setCategory(request.category());
        existingProduct.setDescription(request.description());
        existingProduct.setActive(request.active());

        Product savedProduct = productRepository.save(existingProduct);

        return toProductResponse(savedProduct);
    }

    // PATCH
    @Transactional
    public ProductResponse patchProduct(
            Long id,
            ProductPatchRequest request) {

        Product existingProduct = findProductOrThrow(id);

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

                                } catch (IOException exception) {
                                    log.error(
                                            "Could not delete image file with storage key: {}",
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
}
