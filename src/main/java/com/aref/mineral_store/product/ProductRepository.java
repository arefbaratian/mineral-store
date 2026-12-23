
package com.aref.mineral_store.product;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductRepository extends JpaRepository<Product, Long> {

    // Checks whether a product with the given code already exists in the database.
    boolean existsByCode(String code);

    // Checks whether another product (excluding the specified product ID)
    // already uses the given code.
    boolean existsByCodeAndIdNot(String code, Long id);

}
