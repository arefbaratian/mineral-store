
package com.aref.mineral_store.product;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.aref.mineral_store.product.dto.*;
import com.aref.mineral_store.common.exception.ResourceNotFoundException;

@Service
public class ProductService {

    private final ProductRepository productRepository;

    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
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

        Product product = productRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Product with ID " + id + " was not found"
                        )
                );

        return toProductResponse(product);
    }

    // UPDATE
    @Transactional
    public ProductResponse updateProduct(
            Long id,
            ProductUpdateRequest request) {

        Product existingProduct = productRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Product with ID " + id + " was not found"
                        )
                );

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

        Product existingProduct = productRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Product with ID " + id + " was not found"
                        )
                );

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

        Product product = productRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Product with ID " + id + " was not found"
                        )
                );

        productRepository.delete(product);
    }
}
