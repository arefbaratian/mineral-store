package com.aref.mineral_store.product.image;

import com.aref.mineral_store.product.Product;
import jakarta.persistence.*;

@Entity
@Table(name = "product_images")
public class ProductImage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;    //Unique identifier for each image record

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;    //The Product object to which this image belongs.

    @Column(nullable = false, unique = true)
    private String storageKey;  //A unique, server-generated name used to locate the actual file.

    @Column(length = 255)
    private String originalFilename;    //The original name of the uploaded file.

    @Column(length = 100)
    private String contentType; //For example, image/jpeg or image/png.

    @Column(nullable = false)
    private Integer displayOrder;   //Controls the order in which images appear.

    @Column(name = "is_primer", nullable = false)
    private boolean isPrimer = false;  //Indicates whether this is the product's main image.

    // Id
    public Long getId() {
        return id;
    }

    // Product
    public Product getProduct() {
        return product;
    }

    public void setProduct(Product product) {
        this.product = product;
    }

    // Storage key
    public String getStorageKey() {
        return storageKey;
    }

    public void setStorageKey(String storageKey) {
        this.storageKey = storageKey;
    }

    // Original filename
    public String getOriginalFilename() {
        return originalFilename;
    }

    public void setOriginalFilename(String originalFilename) {
        this.originalFilename = originalFilename;
    }

    // Content type
    public String getContentType() {
        return contentType;
    }

    public void setContentType(String contentType) {
        this.contentType = contentType;
    }

    // Display order
    public Integer getDisplayOrder() {
        return displayOrder;
    }

    public void setDisplayOrder(Integer displayOrder) {
        this.displayOrder = displayOrder;
    }

    // Primary image
    public boolean isPrimer() {
        return isPrimer;
    }

    public void setPrimer(boolean primer) {
        this.isPrimer = primer;
    }

}
