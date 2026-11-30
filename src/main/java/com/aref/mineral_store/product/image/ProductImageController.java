package com.aref.mineral_store.product.image;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

@RestController
@RequestMapping("/api/products/{productId}/images")
public class ProductImageController {

    private final ProductImageService productImageService;

    public ProductImageController(ProductImageService productImageService) {
        this.productImageService = productImageService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProductImage uploadImage(
            @PathVariable Long productId,
            @RequestParam("file") MultipartFile file
    ) throws IOException {

        return productImageService.uploadImage(productId, file);
    }

    @GetMapping
    public List<ProductImageResponse> getProductImages(
            @PathVariable Long productId
    ) {
        return productImageService.getProductImages(productId);
    }

    @GetMapping("/{imageId}")
    public ResponseEntity<Resource> getImage(
            @PathVariable Long productId,
            @PathVariable Long imageId
    ) {

        ProductImageFile imageFile =
                productImageService.getImageFile(productId, imageId);

        Resource resource = new FileSystemResource(imageFile.path());

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(imageFile.contentType()))
                .body(resource);
    }

    @PatchMapping("/{imageId}")
    public ProductImageResponse updateImage(
            @PathVariable Long productId,
            @PathVariable Long imageId,
            @RequestBody UpdateProductImageRequest request
    ) {
        return productImageService.updateImage(productId, imageId, request);
    }

    @DeleteMapping("/{imageId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteImage(
            @PathVariable Long productId,
            @PathVariable Long imageId
    ) throws IOException {

        productImageService.deleteImage(productId, imageId);
    }
}