package com.aref.mineral_store.product;

import com.aref.mineral_store.product.image.ProductImage;
import com.aref.mineral_store.product.translation.ProductTranslation;

import java.util.ArrayList;
import java.util.List;

import java.math.BigDecimal;
import jakarta.persistence.*;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Entity
@Table(name = "products")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Product name is required")
    @Size(max = 150, message = "Product name must not exceed 150 characters")
    @Column(nullable = false, length = 150)
    private String name;

    @NotNull(message = "Product price is required")
    @DecimalMin(value = "0.01", message = "Product price must be greater than zero")
    @Digits(integer = 10, fraction = 2,
            message = "Product price must have at most 10 integer digits and 2 decimal places")
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @NotNull(message = "Product category is required")
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ProductCategory category;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "code", unique = true)
    private String code;

    @Column(name = "weight_grams", precision = 12, scale = 3)
    private BigDecimal weightGrams;

    @Column(name = "dimensions")
    private String dimensions;

    @OneToMany(
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    @JoinColumn(name = "product_id", nullable = false)
    @OrderBy("displayOrder ASC")
    private List<ProductImage> images = new ArrayList<>();

    @OneToMany(
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    @JoinColumn(name = "product_id", nullable = false)
    private List<ProductTranslation> translations = new ArrayList<>();


    // No-argument constructor
    public Product() {
    }

    // Constructor
    public Product(
            Long id,
            String name,
            BigDecimal price,
            ProductCategory category,
            String description,
            boolean active,
            String code,
            BigDecimal weightGrams,
            String dimensions
    ) {
        this.id = id;
        this.name = name;
        this.price = price;
        this.category = category;
        this.description = description;
        this.active = active;
        this.code = code;
        this.weightGrams = weightGrams;
        this.dimensions = dimensions;
    }

    // Getters and setters

    public Long getId() {
        return id;
    }

    public void setId(Long id) {

        this.id = id;
    }

    public String getName() {

        return name;
    }

    public void setName(String name) {

        this.name = name;
    }

    public BigDecimal getPrice() {

        return price;
    }

    public void setPrice(BigDecimal price) {

        this.price = price;
    }

    public ProductCategory getCategory() {

        return category;
    }

    public void setCategory(ProductCategory category) {

        this.category = category;
    }

    public String getDescription() {

        return description;
    }

    public void setDescription(String description) {

        this.description = description;
    }

    public boolean isActive() {

        return active;
    }

    public void setActive(boolean active) {

        this.active = active;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public BigDecimal getWeightGrams() {
        return weightGrams;
    }

    public void setWeightGrams(BigDecimal weightGrams) {
        this.weightGrams = weightGrams;
    }

    public String getDimensions() {
        return dimensions;
    }

    public void setDimensions(String dimensions) {
        this.dimensions = dimensions;
    }

    public List<ProductImage> getImages() {
        return images;
    }

    public void addImage(ProductImage image) {
        images.add(image);
    }

    public void removeImage(ProductImage image) {
        images.remove(image);
    }

    public List<ProductTranslation> getTranslations() {
        return translations;
    }

    public void addTranslation(ProductTranslation translation) {
        translations.add(translation);
    }

    public void removeTranslation(ProductTranslation translation) {
        translations.remove(translation);
    }
}
