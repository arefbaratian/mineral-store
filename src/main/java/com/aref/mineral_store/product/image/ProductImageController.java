
package com.aref.mineral_store.product.image;

import com.aref.mineral_store.product.image.dto.ProductImageContent;
import com.aref.mineral_store.product.image.dto.ProductImageResponse;
import com.aref.mineral_store.product.image.dto.ProductImageUpdateRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import java.util.List;
import java.io.IOException;

@RestController
@RequestMapping("/api/products/{productId}/images")
public class ProductImageController {

    private final ProductImageService productImageService;

    public ProductImageController(
            ProductImageService productImageService
    ) {
        this.productImageService = productImageService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProductImageResponse uploadImage(
            @PathVariable Long productId,
            @RequestParam("file") MultipartFile file
    ) throws IOException {

        return productImageService.uploadImage(productId, file);
    }

    @GetMapping("/{imageId}")
    public ResponseEntity<Resource> getImage(
            @PathVariable Long productId,
            @PathVariable Long imageId
    ) {

        ProductImageContent image =
                productImageService.getImage(productId, imageId);

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.contentType()))
                .body(image.resource());
    }

    @GetMapping
    public ResponseEntity<List<ProductImageResponse>> getProductImages(
            @PathVariable Long productId
    ) {
        return ResponseEntity.ok(
                productImageService.getProductImages(productId)
        );
    }

    @PatchMapping("/{imageId}")
    public ResponseEntity<ProductImageResponse> updateImage(
            @PathVariable Long productId,
            @PathVariable Long imageId,
            @Valid @RequestBody ProductImageUpdateRequest request
    ) {
        return ResponseEntity.ok(
                productImageService.updateImage(productId, imageId, request)
        );
    }

    @DeleteMapping("/{imageId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteImage(
            @PathVariable Long productId,
            @PathVariable Long imageId
    ) {
        productImageService.deleteImage(productId, imageId);
    }


}
