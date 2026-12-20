
package com.aref.mineral_store.product.image;

import org.apache.tika.Tika;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.Locale;
import java.util.Set;

@Component
public class ProductImageValidator {

    private static final long MAX_FILE_SIZE = 15L * 1024 * 1024;

    private static final long MAX_PIXEL_COUNT = 25_000_000L;

    private static final int MAX_DIMENSION = 10_000;

    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "image/jpeg",
            "image/png"
    );

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "jpg",
            "jpeg",
            "png"
    );

    private final Tika tika = new Tika();

    public String validate(MultipartFile file) throws IOException {

        // 1. Check whether a file was uploaded.
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Image file must not be empty.");
        }

        // 2. Check the maximum file size.
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new IllegalArgumentException(
                    "Image size must not exceed 15 MB."
            );
        }

        byte[] imageBytes = file.getBytes();

        // Check the actual byte array size as well.
        if (imageBytes.length > MAX_FILE_SIZE) {
            throw new IllegalArgumentException(
                    "Image size must not exceed 15 MB."
            );
        }

        // 3. Detect the actual content type using Apache Tika.
        String detectedContentType = tika.detect(imageBytes);

        if (!ALLOWED_CONTENT_TYPES.contains(detectedContentType)) {
            throw new IllegalArgumentException(
                    "Only JPEG and PNG images are allowed."
            );
        }

        // 4. Check that the filename extension agrees with the content.
        validateExtension(file.getOriginalFilename(), detectedContentType);

        // 5. Decode the image using ImageIO.
        validateImageDecoding(imageBytes);

        return detectedContentType;
    }

    private void validateExtension(
            String originalFilename,
            String detectedContentType
    ) {

        if (originalFilename == null) {
            throw new IllegalArgumentException(
                    "Original filename is required."
            );
        }

        int lastDot = originalFilename.lastIndexOf('.');

        if (lastDot < 0 || lastDot == originalFilename.length() - 1) {
            throw new IllegalArgumentException(
                    "Image must have a valid file extension."
            );
        }

        String extension = originalFilename
                .substring(lastDot + 1)
                .toLowerCase(Locale.ROOT);

        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new IllegalArgumentException(
                    "Only JPG, JPEG and PNG extensions are allowed."
            );
        }

        boolean extensionMatchesContent =
                (detectedContentType.equals("image/jpeg")
                        && (extension.equals("jpg") || extension.equals("jpeg")))
                        ||
                        (detectedContentType.equals("image/png")
                                && extension.equals("png"));

        if (!extensionMatchesContent) {
            throw new IllegalArgumentException(
                    "File extension does not match the actual image format."
            );
        }
    }

    private void validateImageDecoding(byte[] imageBytes) throws IOException {

        try (ImageInputStream imageInputStream =
                     ImageIO.createImageInputStream(
                             new ByteArrayInputStream(imageBytes)
                     )) {

            if (imageInputStream == null) {
                throw new IllegalArgumentException(
                        "Could not read the uploaded image."
                );
            }

            Iterator<ImageReader> readers =
                    ImageIO.getImageReaders(imageInputStream);

            if (!readers.hasNext()) {
                throw new IllegalArgumentException(
                        "Uploaded file is not a supported, readable image."
                );
            }

            ImageReader reader = readers.next();

            try {
                reader.setInput(imageInputStream, false, true);

                int width = reader.getWidth(0);
                int height = reader.getHeight(0);

                // Check dimensions before allocating the decoded image.
                if (width <= 0 || height <= 0
                        || width > MAX_DIMENSION
                        || height > MAX_DIMENSION
                        || (long) width * height > MAX_PIXEL_COUNT) {

                    throw new IllegalArgumentException(
                            "Image dimensions are too large."
                    );
                }

                // Actually decode the image.
                BufferedImage decodedImage = reader.read(0);

                if (decodedImage == null) {
                    throw new IllegalArgumentException(
                            "Uploaded file could not be decoded as an image."
                    );
                }

            } finally {
                reader.dispose();
            }
        }
    }
}
