package com.aref.mineral_store.product.translation;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProductTranslationRepository
        extends JpaRepository<ProductTranslation, Long> {

    @Query(value = """
            SELECT *
            FROM product_translations
            WHERE product_id = :productId
            AND language_code = :languageCode
            """, nativeQuery = true)
    Optional<ProductTranslation> findByProductIdAndLanguageCode(
            @Param("productId") Long productId,
            @Param("languageCode") String languageCode
    );

    @Query(value = """
            SELECT *
            FROM product_translations
            WHERE product_id = :productId
            """, nativeQuery = true)
    List<ProductTranslation> findAllByProductId(
            @Param("productId") Long productId
    );

    @Query(value = """
            SELECT EXISTS (
                SELECT 1
                FROM product_translations
                WHERE product_id = :productId
                AND language_code = :languageCode
            )
            """, nativeQuery = true)
    boolean existsByProductIdAndLanguageCode(
            @Param("productId") Long productId,
            @Param("languageCode") String languageCode
    );
}