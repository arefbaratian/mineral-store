
package com.aref.mineral_store.product;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class ProductService {

    private final ProductRepository productRepository;

    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    // CREATE
    @Transactional
    public Product createProduct(Product product) {
        return productRepository.save(product);
    }

    // READ ALL
    @Transactional(readOnly = true)
    public List<Product> getAllProducts() {
        return productRepository.findAll();
    }

    // READ BY ID
    @Transactional(readOnly = true)
    public Optional<Product> getProductById(Long id) {
        return productRepository.findById(id);
    }

    // UPDATE
    @Transactional
    public Optional<Product> updateProduct(
            Long id,
            Product updatedProduct) {

        return productRepository.findById(id)
                .map(existingProduct -> {

                    existingProduct.setName(updatedProduct.getName());
                    existingProduct.setPrice(updatedProduct.getPrice());
                    existingProduct.setCategory(updatedProduct.getCategory());
                    existingProduct.setDescription(updatedProduct.getDescription());
                    existingProduct.setActive(updatedProduct.isActive());

                    return productRepository.save(existingProduct);
                });
    }

    // PATCH
    @Transactional
    public Optional<Product> patchProduct(
            Long id,
            Map<String, Object> updates) {

        return productRepository.findById(id)
                .map(existingProduct -> {

                    if (updates.containsKey("name")) {
                        existingProduct.setName(
                                (String) updates.get("name"));
                    }

                    if (updates.containsKey("price")) {
                        existingProduct.setPrice(
                                new BigDecimal(
                                        updates.get("price").toString()
                                )
                        );
                    }

                    if (updates.containsKey("category")) {
                        existingProduct.setCategory(
                                ProductCategory.valueOf(
                                        (String) updates.get("category")
                                )
                        );
                    }

                    if (updates.containsKey("description")) {
                        existingProduct.setDescription(
                                (String) updates.get("description"));
                    }

                    if (updates.containsKey("active")) {
                        existingProduct.setActive(
                                (Boolean) updates.get("active"));
                    }

                    return productRepository.save(existingProduct);
                });
    }

    // DELETE
    @Transactional
    public boolean deleteProduct(Long id) {

        if (!productRepository.existsById(id)) {
            return false;
        }

        productRepository.deleteById(id);

        return true;
    }
}
