
package com.aref.mineral_store.product.image;

import com.aref.mineral_store.common.exception.BusinessRuleViolationException;
import com.aref.mineral_store.common.exception.ImageStorageException;
import com.aref.mineral_store.product.Product;
import com.aref.mineral_store.product.ProductRepository;
import com.aref.mineral_store.product.image.dto.ProductImageContent;
import com.aref.mineral_store.product.image.dto.ProductImageResponse;
import com.aref.mineral_store.product.image.dto.ProductImageUpdateRequest;
import com.aref.mineral_store.common.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;
import java.io.IOException;
import java.io.InputStream;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import java.util.Comparator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
public class ProductImageService {

    private final ProductRepository productRepository;
    private final ProductImageStorageService storageService;
    private final ProductImageValidator imageValidator;

    private static final Logger log = LoggerFactory.getLogger(ProductImageService.class);

    public ProductImageService(
            ProductRepository productRepository,
            ProductImageStorageService storageService,
            ProductImageValidator imageValidator
    ) {
        this.productRepository = productRepository;
        this.storageService = storageService;
        this.imageValidator = imageValidator;
    }

    @Transactional
    public ProductImageResponse uploadImage(Long productId, MultipartFile file)
            throws IOException {

        // 1. Find the product.
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Product not found with ID: " + productId
                ));

        // 2. Validate the uploaded image.
        String contentType = imageValidator.validate(file);

        // 3. Store the physical image file.
        String storageKey;

        try (InputStream inputStream = file.getInputStream()) {
            storageKey = storageService.store(inputStream);
        }

        // 4. Register cleanup if the database transaction rolls back.
        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {

                    @Override
                    public void afterCompletion(int status) {

                        if (status == STATUS_ROLLED_BACK) {

                            try {
                                storageService.delete(storageKey);

                            } catch (ImageStorageException exception) {
                                log.error(
                                        "Could not delete image file after database transaction rolled back. Storage key: {}",
                                        storageKey,
                                        exception
                                );
                            }
                        }
                    }
                }
        );

        // 5. Create the image metadata entity.
        ProductImage image = new ProductImage();

        image.setStorageKey(storageKey);
        image.setOriginalFilename(file.getOriginalFilename());
        image.setContentType(contentType);

        // 6. Assign the next display order.
        int nextDisplayOrder = product.getImages().stream()
                .mapToInt(ProductImage::getDisplayOrder)
                .max()
                .orElse(-1) + 1;

        image.setDisplayOrder(nextDisplayOrder);

        // 7. The first image becomes the primary image.
        image.setPrimary(product.getImages().isEmpty());

        // 8. Add the image to the product.
        product.addImage(image);

        // CascadeType.ALL persists the image with the product.
        productRepository.saveAndFlush(product);

        // 9. Return the updated metadata.
        return new ProductImageResponse(
                image.getId(),
                image.getOriginalFilename(),
                image.getContentType(),
                image.getDisplayOrder(),
                image.isPrimary()
        );
    }

    @Transactional(readOnly = true)
    public ProductImageContent getImage(Long productId, Long imageId) {

        // 1. Find the product.
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Product not found with ID: " + productId
                ));

        // 2. Find the requested image among this product's images.
        ProductImage image = product.getImages().stream()
                .filter(productImage -> productImage.getId().equals(imageId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Image not found with ID: " + imageId
                                + " for product ID: " + productId
                ));

        // 3. Load the physical file.
        var resource = storageService.load(image.getStorageKey());

        // 4. Return the file and its content type.
        return new ProductImageContent(
                resource,
                image.getContentType()
        );
    }

    @Transactional(readOnly = true)
    public List<ProductImageResponse> getProductImages(Long productId) {

        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Product not found with ID: " + productId
                ));

        return product.getImages()
                .stream()
                .map(image -> new ProductImageResponse(
                        image.getId(),
                        image.getOriginalFilename(),
                        image.getContentType(),
                        image.getDisplayOrder(),
                        image.isPrimary()
                ))
                .toList();
    }

    @Transactional
    public ProductImageResponse updateImage(
            Long productId,
            Long imageId,
            ProductImageUpdateRequest request
    ) {
        // 1. Find the product.
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Product not found with ID: " + productId
                ));

        // 2. Find the requested image among this product's images.
        ProductImage image = product.getImages().stream()
                .filter(productImage -> productImage.getId().equals(imageId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Image not found with ID: " + imageId
                                + " for product ID: " + productId
                ));

        // 3. Update display order if provided.
        if (request.displayOrder() != null) {
            image.setDisplayOrder(request.displayOrder());
        }

        // 4. Update primary status if provided.
        if (request.primary() != null) {

            if (request.primary()) {

                // Unset the previous primary image.
                product.getImages().stream()
                        .filter(ProductImage::isPrimary)
                        .filter(productImage -> !productImage.getId().equals(imageId))
                        .forEach(productImage -> productImage.setPrimary(false));

                // Set the requested image as primary.
                image.setPrimary(true);

            } else {

                // Prevent the product from having images but no primary image.
                if (image.isPrimary()) {
                    throw new BusinessRuleViolationException(
                            "A product with images must have a primary image. "
                                    + "Select another primary image instead."
                    );
                }
            }
        }

        // 5. Return the updated metadata.
        return new ProductImageResponse(
                image.getId(),
                image.getOriginalFilename(),
                image.getContentType(),
                image.getDisplayOrder(),
                image.isPrimary()
        );
    }

    @Transactional
    public void deleteImage(Long productId, Long imageId) {

        // 1. Find the product.
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Product not found with ID: " + productId
                ));

        // 2. Find the requested image.
        ProductImage image = product.getImages().stream()
                .filter(productImage -> productImage.getId().equals(imageId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Image not found with ID: " + imageId
                                + " for product ID: " + productId
                ));

        // 3. Remember whether the deleted image is primary.
        boolean wasPrimary = image.isPrimary();

        // 4. Remember the storage key before removing the entity.
        String storageKey = image.getStorageKey();

        // 5. Remove the image from the product.
        product.removeImage(image);

        // orphanRemoval = true will delete its database record.

        // 6. If the deleted image was primary, select a replacement.
        if (wasPrimary && !product.getImages().isEmpty()) {

            ProductImage newPrimary = product.getImages().stream()
                    .min(Comparator.comparing(ProductImage::getDisplayOrder)
                            .thenComparing(ProductImage::getId))
                    .orElseThrow();

            newPrimary.setPrimary(true);
        }

        // 7. Delete the physical file only after the database transaction commits.
        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {

                    @Override
                    public void afterCommit() {
                        try {
                            storageService.delete(storageKey);

                        } catch (ImageStorageException exception) {
                            log.error(
                                    "Could not delete image file after database transaction committed. Storage key: {}",
                                    storageKey,
                                    exception
                            );
                        }
                    }
                }
        );
    }
}
