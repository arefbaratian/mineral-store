package com.aref.mineral_store.product.image;

import com.aref.mineral_store.product.Product;
import com.aref.mineral_store.product.ProductRepository;
import com.aref.mineral_store.storage.ImageStorageService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Path;

import java.io.IOException;
import java.util.List;

@Service
public class ProductImageService {

    private final ProductImageRepository productImageRepository;
    private final ProductRepository productRepository;
    private final ImageStorageService imageStorageService;

    public ProductImageService(
            ProductImageRepository productImageRepository,
            ProductRepository productRepository,
            ImageStorageService imageStorageService
    ) {
        this.productImageRepository = productImageRepository;
        this.productRepository = productRepository;
        this.imageStorageService = imageStorageService;
    }

    @Transactional
    public ProductImage uploadImage(Long productId, MultipartFile file)
            throws IOException {

        // 1. Find the product
        Product product = productRepository.findById(productId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Product not found")
                );

        // 2. Store the actual image file
        String storageKey = imageStorageService.store(file);

        try {
            // 3. Create the image metadata
            ProductImage image = new ProductImage();

            image.setProduct(product);
            image.setStorageKey(storageKey);
            image.setOriginalFilename(file.getOriginalFilename());
            image.setContentType(file.getContentType());

            // 4. Determine the display order
            int nextDisplayOrder = productImageRepository
                    .findFirstByProductIdOrderByDisplayOrderDesc(productId)
                    .map(existingImage -> existingImage.getDisplayOrder() + 1)
                    .orElse(0);

            image.setDisplayOrder(nextDisplayOrder);

            // 5. Make the first uploaded image the primary image
            boolean isFirstImage =
                    !productImageRepository.existsByProductId(productId);

            image.setPrimer(isFirstImage);

            // 6. Save the metadata in PostgreSQL
            return productImageRepository.save(image);

        } catch (RuntimeException exception) {

            // 7. If saving metadata fails, remove the stored file
            try {
                imageStorageService.delete(storageKey);
            } catch (IOException cleanupException) {
                exception.addSuppressed(cleanupException);
            }

            throw exception;
        }
    }

    @Transactional(readOnly = true)
    public List<ProductImageResponse> getProductImages(Long productId) {

        // 1. Check whether the product exists
        if (!productRepository.existsById(productId)) {
            throw new IllegalArgumentException("Product not found");
        }

        // 2. Retrieve all images belonging to the product
        return productImageRepository
                .findAllByProductIdOrderByDisplayOrderAsc(productId)
                .stream()

                // 3. Convert each entity into a DTO
                .map(image -> new ProductImageResponse(
                        image.getId(),
                        image.getOriginalFilename(),
                        image.getContentType(),
                        image.getDisplayOrder(),
                        image.isPrimer()
                ))

                // 4. Collect the results into a List
                .toList();
    }

    @Transactional(readOnly = true)
    public ProductImageFile getImageFile(Long productId, Long imageId) {

        ProductImage image = productImageRepository
                .findByIdAndProductId(imageId, productId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Image not found")
                );

        Path imagePath = imageStorageService.load(image.getStorageKey());

        return new ProductImageFile(
                imagePath,
                image.getContentType()
        );
    }

    @Transactional
    public ProductImageResponse updateImage(
            Long productId,
            Long imageId,
            UpdateProductImageRequest request
    ) {

        if (request.displayOrder() == null && request.primary() == null) {
            throw new IllegalArgumentException("No update information provided");
        }

        if (request.displayOrder() != null && request.displayOrder() < 0) {
            throw new IllegalArgumentException("Display order cannot be negative");
        }

        ProductImage image = productImageRepository
                .findByIdAndProductId(imageId, productId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Image not found")
                );

        // Update display order if provided
        if (request.displayOrder() != null) {
            image.setDisplayOrder(request.displayOrder());
        }

        // Update primary status if provided
        if (Boolean.TRUE.equals(request.primary())) {

            List<ProductImage> images = productImageRepository
                    .findAllByProductIdOrderByDisplayOrderAsc(productId);

            // First, make every image non-primary
            images.forEach(existingImage -> existingImage.setPrimer(false));

            // Then make the selected image primary
            image.setPrimer(true);
        }

        // Prevent a product from having no primary image
        if (Boolean.FALSE.equals(request.primary()) && image.isPrimer()) {
            throw new IllegalArgumentException(
                    "Assign another primary image before removing this image's primary status"
            );
        }

        return new ProductImageResponse(
                image.getId(),
                image.getOriginalFilename(),
                image.getContentType(),
                image.getDisplayOrder(),
                image.isPrimer()
        );
    }

    @Transactional
    public void deleteImage(Long productId, Long imageId) throws IOException {

        // 1. Find the image and verify that it belongs to the product
        ProductImage image = productImageRepository
                .findByIdAndProductId(imageId, productId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Image not found")
                );

        // 2. Remember whether this image is the primary image
        boolean wasPrimary = image.isPrimer();

        // 3. Delete the physical image file
        imageStorageService.delete(image.getStorageKey());

        // 4. Delete the image metadata from PostgreSQL
        productImageRepository.delete(image);

        // 5. If the deleted image was primary, select a replacement
        if (wasPrimary) {

            List<ProductImage> remainingImages = productImageRepository
                    .findAllByProductIdOrderByDisplayOrderAsc(productId);

            if (!remainingImages.isEmpty()) {
                ProductImage newPrimary = remainingImages.getFirst();
                newPrimary.setPrimer(true);
            }
        }
    }
}