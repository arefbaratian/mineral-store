package com.aref.mineral_store.product.image;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.List;

public interface ProductImageRepository
        extends JpaRepository<ProductImage, Long> {

    boolean existsByProductId(Long productId);

    Optional<ProductImage> findFirstByProductIdOrderByDisplayOrderDesc(
            Long productId
    );

    List<ProductImage> findAllByProductIdOrderByDisplayOrderAsc(
            Long productId
    );

    Optional<ProductImage> findByIdAndProductId(Long id, Long productId);

}
