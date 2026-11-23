
package com.aref.mineral_store.product;

import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductRepository productRepository;

    public ProductController(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    @PostMapping
    public ResponseEntity<Product> createProduct(@RequestBody Product product) {
        Product savedProduct = productRepository.save(product);

        return ResponseEntity.status(HttpStatus.CREATED).body(savedProduct);
    }

    @GetMapping
    public List<Product> getAllProducts() {
        return productRepository.findAll();
    }

    @GetMapping("/aref")
    public String getName() {
        return "AREF";
    }

    @GetMapping("/{id}")
    public ResponseEntity<Product> getProductById(@PathVariable Long id) {

        return productRepository.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/{id}")
    public ResponseEntity<Product> updateProduct(
            @PathVariable Long id,
            @RequestBody Product updatedProduct) {

        return productRepository.findById(id)
                .map(existingProduct -> {
                    existingProduct.setName(updatedProduct.getName());
                    existingProduct.setPrice(updatedProduct.getPrice());
                    existingProduct.setCategory(updatedProduct.getCategory());
                    existingProduct.setDescription(updatedProduct.getDescription());
                    existingProduct.setActive(updatedProduct.isActive());

                    Product savedProduct = productRepository.save(existingProduct);

                    return ResponseEntity.ok(savedProduct);
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @PatchMapping("/{id}")
    public ResponseEntity<Product> patchProduct(
            @PathVariable Long id,
            @RequestBody Map<String, Object> updates) {

        return productRepository.findById(id)
                .map(existingProduct -> {

                    if (updates.containsKey("name")) {
                        existingProduct.setName((String) updates.get("name"));
                    }

                    if (updates.containsKey("price")) {
                        existingProduct.setPrice(
                                new BigDecimal(updates.get("price").toString())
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
                                (String) updates.get("description")
                        );
                    }

                    if (updates.containsKey("active")) {
                        existingProduct.setActive(
                                (Boolean) updates.get("active")
                        );
                    }

                    Product savedProduct = productRepository.save(existingProduct);

                    return ResponseEntity.ok(savedProduct);
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteProduct(@PathVariable Long id) {

        if (!productRepository.existsById(id)) {
            return ResponseEntity.notFound().build();
        }

        productRepository.deleteById(id);

        return ResponseEntity.noContent().build();
    }
}

