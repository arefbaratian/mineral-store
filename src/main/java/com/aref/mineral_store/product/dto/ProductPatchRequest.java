
package com.aref.mineral_store.product.dto;

import com.aref.mineral_store.product.ProductCategory;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

// PATCH request
public record ProductPatchRequest(

        @Pattern(
                regexp = "(?s).*\\S.*",
                message = "Product name must not be blank"
        )
        @Size(max = 150, message = "Product name must not exceed 150 characters")
        String name,

        @DecimalMin(value = "0.01", message = "Product price must be greater than zero")
        @Digits(integer = 10, fraction = 2,
                message = "Product price must have at most 10 integer digits and 2 decimal places")
        BigDecimal price,

        ProductCategory category,

        String description,

        Boolean active,

        String code,

        BigDecimal weightGrams,

        String dimensions

) {}
