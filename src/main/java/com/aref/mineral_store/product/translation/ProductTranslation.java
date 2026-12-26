
package com.aref.mineral_store.product.translation;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Entity
@Table(
        name = "product_translations",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_product_translation_language",
                        columnNames = {"product_id", "language_code"}
                )
        }
)
public class ProductTranslation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Size(max = 10)
    @Column(name = "language_code", nullable = false, length = 10)
    private String languageCode;

    @NotBlank
    @Size(max = 150)
    @Column(nullable = false, length = 150)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    public ProductTranslation() {
    }

    public ProductTranslation(
            String languageCode,
            String name,
            String description
    ) {
        this.languageCode = languageCode;
        this.name = name;
        this.description = description;
    }

    public Long getId() {
        return id;
    }

    public String getLanguageCode() {
        return languageCode;
    }

    public void setLanguageCode(String languageCode) {
        this.languageCode = languageCode;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}
