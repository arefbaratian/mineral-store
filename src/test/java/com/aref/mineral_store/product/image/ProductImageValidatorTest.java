package com.aref.mineral_store.product.image;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import com.aref.mineral_store.common.exception.ImageValidationException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThatCode;

// this is a unit test and tests ProductImageValidator.java
class ProductImageValidatorTest {

    private final ProductImageValidator validator =
            new ProductImageValidator();

    /**
     * Verifies that an image exceeding the maximum allowed file size
     * is rejected by the validator.
     */
    @Test
    void shouldRejectImageExceedingMaximumFileSize() {

        // Arrange: create a file slightly larger than 15 MB
        long maxFileSize = 15L * 1024 * 1024;

        byte[] oversizedImageBytes =
                new byte[(int) (maxFileSize + 1024)];

        MockMultipartFile oversizedImage = new MockMultipartFile(
                "file",
                "large.png",
                "image/png",
                oversizedImageBytes
        );

        // Act & Assert
        assertThatThrownBy(() -> validator.validate(oversizedImage))
                .isInstanceOf(ImageValidationException.class)
                .hasMessage("Image size must not exceed 15 MB.");
    }

    /**
     * Verifies that an image exceeding the maximum allowed width
     * is rejected by the validator.
     */
    @Test
    void shouldRejectImageExceedingMaximumDimension() throws IOException {

        // Arrange: create a valid PNG image wider than 10,000 pixels
        BufferedImage image = new BufferedImage(
                10_001,
                1,
                BufferedImage.TYPE_INT_RGB
        );

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();

        ImageIO.write(image, "png", outputStream);

        MockMultipartFile oversizedImage = new MockMultipartFile(
                "file",
                "wide-image.png",
                "image/png",
                outputStream.toByteArray()
        );

        // Act & Assert
        assertThatThrownBy(() -> validator.validate(oversizedImage))
                .isInstanceOf(ImageValidationException.class)
                .hasMessage("Image dimensions are too large.");
    }

    /**
     * Verifies that an image exceeding the maximum allowed pixel count
     * is rejected by the validator.
     */
    @Test
    void shouldRejectImageExceedingMaximumPixelCount() throws IOException {

        // Arrange: create a PNG image exceeding 25 million pixels
        BufferedImage image = new BufferedImage(
                5_001,
                5_000,
                BufferedImage.TYPE_INT_RGB
        );

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();

        ImageIO.write(image, "png", outputStream);

        MockMultipartFile oversizedImage = new MockMultipartFile(
                "file",
                "large-image.png",
                "image/png",
                outputStream.toByteArray()
        );

        // Act & Assert
        assertThatThrownBy(() -> validator.validate(oversizedImage))
                .isInstanceOf(ImageValidationException.class)
                .hasMessage("Image dimensions are too large.");
    }

    /**
     * Verifies that an image recognized by Tika but rejected by
     * ImageIO decoding is rejected by the validator.
     */
    @Test
    void shouldRejectImageThatCannotBeDecoded() {

        // Arrange: create PNG-like data with an invalid image structure
        byte[] invalidImageBytes = {
                (byte) 0x89, 'P', 'N', 'G',
                0x0D, 0x0A, 0x1A, 0x0A,
                0x00, 0x00, 0x00, 0x00
        };

        MockMultipartFile invalidImage = new MockMultipartFile(
                "file",
                "invalid.png",
                "image/png",
                invalidImageBytes
        );

        // Act & Assert
        assertThatThrownBy(() -> validator.validate(invalidImage))
                .isInstanceOf(ImageValidationException.class);
    }

    /**
     * Verifies that the validator accepts a valid PNG image.
     */
    @Test
    void shouldAcceptValidPngImage() throws IOException {

        BufferedImage image = new BufferedImage(
                100,
                100,
                BufferedImage.TYPE_INT_RGB
        );

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();

        ImageIO.write(image, "png", outputStream);

        MockMultipartFile validImage = new MockMultipartFile(
                "file",
                "valid.png",
                "image/png",
                outputStream.toByteArray()
        );

        assertThatCode(() -> validator.validate(validImage))
                .doesNotThrowAnyException();
    }

    /**
     * Verifies that the validator accepts a valid JPEG image.
     */
    @Test
    void shouldAcceptValidJpegImage() throws IOException {

        BufferedImage image = new BufferedImage(
                100,
                100,
                BufferedImage.TYPE_INT_RGB
        );

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();

        ImageIO.write(image, "jpeg", outputStream);

        MockMultipartFile validImage = new MockMultipartFile(
                "file",
                "valid.jpg",
                "image/jpeg",
                outputStream.toByteArray()
        );

        assertThatCode(() -> validator.validate(validImage))
                .doesNotThrowAnyException();
    }

    /**
     * Verifies that the validator rejects an image without an original filename.
     */
    @Test
    void shouldRejectImageWithMissingFilename() throws IOException {

        BufferedImage image = new BufferedImage(
                100,
                100,
                BufferedImage.TYPE_INT_RGB
        );

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();

        ImageIO.write(image, "png", outputStream);

        MockMultipartFile imageWithoutFilename = new MockMultipartFile(
                "file",
                null,
                "image/png",
                outputStream.toByteArray()
        );

        assertThatThrownBy(() -> validator.validate(imageWithoutFilename))
                .isInstanceOf(ImageValidationException.class)
                .hasMessage("Original filename is required.");
    }

    /**
     * Verifies that the validator rejects an image without a file extension.
     */
    @Test
    void shouldRejectImageWithMissingFileExtension() throws IOException {

        BufferedImage image = new BufferedImage(
                100,
                100,
                BufferedImage.TYPE_INT_RGB
        );

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();

        ImageIO.write(image, "png", outputStream);

        MockMultipartFile imageWithoutExtension = new MockMultipartFile(
                "file",
                "mineral",
                "image/png",
                outputStream.toByteArray()
        );

        assertThatThrownBy(() -> validator.validate(imageWithoutExtension))
                .isInstanceOf(ImageValidationException.class)
                .hasMessage("Image must have a valid file extension.");
    }

    /**
     * Verifies that the validator rejects images with unsupported file extensions.
     */
    @Test
    void shouldRejectImageWithUnsupportedExtension() throws IOException {

        BufferedImage image = new BufferedImage(
                100,
                100,
                BufferedImage.TYPE_INT_RGB
        );

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();

        ImageIO.write(image, "png", outputStream);

        MockMultipartFile imageWithUnsupportedExtension = new MockMultipartFile(
                "file",
                "mineral.gif",
                "image/png",
                outputStream.toByteArray()
        );

        assertThatThrownBy(() -> validator.validate(imageWithUnsupportedExtension))
                .isInstanceOf(ImageValidationException.class)
                .hasMessage("Only JPG, JPEG and PNG extensions are allowed.");
    }

    /**
     * Verifies that the validator rejects images whose file extension
     * does not match their actual content type.
     */
    @Test
    void shouldRejectImageWhenExtensionDoesNotMatchContentType() throws IOException {

        BufferedImage image = new BufferedImage(
                100,
                100,
                BufferedImage.TYPE_INT_RGB
        );

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();

        ImageIO.write(image, "png", outputStream);

        MockMultipartFile mismatchedImage = new MockMultipartFile(
                "file",
                "mineral.jpg",
                "image/png",
                outputStream.toByteArray()
        );

        assertThatThrownBy(() -> validator.validate(mismatchedImage))
                .isInstanceOf(ImageValidationException.class)
                .hasMessage("File extension does not match the actual image format.");
    }

    /**
     * Verifies that the validator rejects unsupported image content types.
     */
    @Test
    void shouldRejectImageWithUnsupportedContentType() throws IOException {

        BufferedImage image = new BufferedImage(
                100,
                100,
                BufferedImage.TYPE_INT_RGB
        );

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();

        ImageIO.write(image, "gif", outputStream);

        MockMultipartFile unsupportedImage = new MockMultipartFile(
                "file",
                "mineral.gif",
                "image/gif",
                outputStream.toByteArray()
        );

        assertThatThrownBy(() -> validator.validate(unsupportedImage))
                .isInstanceOf(ImageValidationException.class)
                .hasMessage("Only JPEG and PNG images are allowed.");
    }

    /**
     * Verifies that the validator accepts the .jpeg file extension.
     */
    @Test
    void shouldAcceptJpegExtensionVariants() throws IOException {

        BufferedImage image = new BufferedImage(
                100,
                100,
                BufferedImage.TYPE_INT_RGB
        );

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();

        ImageIO.write(image, "jpeg", outputStream);

        MockMultipartFile validImage = new MockMultipartFile(
                "file",
                "mineral.jpeg",
                "image/jpeg",
                outputStream.toByteArray()
        );

        assertThatCode(() -> validator.validate(validImage))
                .doesNotThrowAnyException();
    }

    /**
     * Verifies that the validator accepts uppercase file extensions.
     */
    @Test
    void shouldAcceptUppercaseFileExtensions() throws IOException {

        BufferedImage image = new BufferedImage(
                100,
                100,
                BufferedImage.TYPE_INT_RGB
        );

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();

        ImageIO.write(image, "png", outputStream);

        MockMultipartFile validImage = new MockMultipartFile(
                "file",
                "mineral.PNG",
                "image/png",
                outputStream.toByteArray()
        );

        assertThatCode(() -> validator.validate(validImage))
                .doesNotThrowAnyException();
    }

    /**
     * Verifies that the validator accepts uppercase JPEG file extensions.
     */
    @Test
    void shouldAcceptJpegWithUppercaseExtension() throws IOException {

        BufferedImage image = new BufferedImage(
                100,
                100,
                BufferedImage.TYPE_INT_RGB
        );

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();

        ImageIO.write(image, "jpeg", outputStream);

        MockMultipartFile validImage = new MockMultipartFile(
                "file",
                "mineral.JPG",
                "image/jpeg",
                outputStream.toByteArray()
        );

        assertThatCode(() -> validator.validate(validImage))
                .doesNotThrowAnyException();
    }

    /**
     * Verifies that the validator rejects a filename containing only an extension.
     */
    @Test
    void shouldRejectImageWithExtensionOnly() throws IOException {

        BufferedImage image = new BufferedImage(
                100,
                100,
                BufferedImage.TYPE_INT_RGB
        );

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();

        ImageIO.write(image, "png", outputStream);

        MockMultipartFile imageWithExtensionOnly = new MockMultipartFile(
                "file",
                ".png",
                "image/png",
                outputStream.toByteArray()
        );

        assertThatThrownBy(() -> validator.validate(imageWithExtensionOnly))
                .isInstanceOf(ImageValidationException.class)
                .hasMessage("Original filename must not consist only of an extension.");
    }

    /**
     * Verifies that the validator accepts a valid image filename containing multiple dots.
     */
    @Test
    void shouldAcceptFilenameWithMultipleDots() throws IOException {

        BufferedImage image = new BufferedImage(
                100,
                100,
                BufferedImage.TYPE_INT_RGB
        );

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();

        ImageIO.write(image, "png", outputStream);

        MockMultipartFile imageWithMultipleDots = new MockMultipartFile(
                "file",
                "mineral.sample.png",
                "image/png",
                outputStream.toByteArray()
        );

        assertThatCode(() -> validator.validate(imageWithMultipleDots))
                .doesNotThrowAnyException();
    }

    /**
     * Verifies that the validator rejects a filename ending with a dot.
     */
    @Test
    void shouldRejectImageWithTrailingDot() throws IOException {

        BufferedImage image = new BufferedImage(
                100,
                100,
                BufferedImage.TYPE_INT_RGB
        );

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();

        ImageIO.write(image, "png", outputStream);

        MockMultipartFile imageWithTrailingDot = new MockMultipartFile(
                "file",
                "mineral.",
                "image/png",
                outputStream.toByteArray()
        );

        assertThatThrownBy(() -> validator.validate(imageWithTrailingDot))
                .isInstanceOf(ImageValidationException.class)
                .hasMessage("Image must have a valid file extension.");
    }

    /**
     * Verifies that the validator rejects unsupported image content
     * even when the filename has an allowed extension.
     */
    @Test
    void shouldRejectUnsupportedImageContentWithAllowedExtension() throws IOException {

        BufferedImage image = new BufferedImage(
                100,
                100,
                BufferedImage.TYPE_INT_RGB
        );

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();

        ImageIO.write(image, "gif", outputStream);

        MockMultipartFile gifWithPngExtension = new MockMultipartFile(
                "file",
                "mineral.png",
                "image/png",
                outputStream.toByteArray()
        );

        assertThatThrownBy(() -> validator.validate(gifWithPngExtension))
                .isInstanceOf(ImageValidationException.class)
                .hasMessage("Only JPEG and PNG images are allowed.");
    }

    /**
     * Verifies that the validator rejects a null uploaded file.
     */
    @Test
    void shouldRejectNullFile() {

        assertThatThrownBy(() -> validator.validate(null))
                .isInstanceOf(ImageValidationException.class)
                .hasMessage("Image file must not be empty.");
    }

    /**
     * Verifies that the validator rejects an empty uploaded file.
     */
    @Test
    void shouldRejectEmptyFile() {

        MockMultipartFile emptyFile = new MockMultipartFile(
                "file",
                "mineral.png",
                "image/png",
                new byte[0]
        );

        assertThatThrownBy(() -> validator.validate(emptyFile))
                .isInstanceOf(ImageValidationException.class)
                .hasMessage("Image file must not be empty.");
    }

    /**
     * Verifies that the validator rejects non-image content
     * disguised as a JPEG file.
     */
    @Test
    void shouldRejectNonImageContentDisguisedAsJpeg() {

        byte[] textBytes = "This is not an image.".getBytes();

        MockMultipartFile fakeJpeg = new MockMultipartFile(
                "file",
                "mineral.jpg",
                "image/jpeg",
                textBytes
        );

        assertThatThrownBy(() -> validator.validate(fakeJpeg))
                .isInstanceOf(ImageValidationException.class)
                .hasMessage("Only JPEG and PNG images are allowed.");
    }

    /**
     * Verifies that the validator accepts a valid PNG image
     * even when the declared content type is unsupported.
     */
    @Test
    void shouldAcceptPngWithUnsupportedDeclaredContentType() throws IOException {

        BufferedImage image = new BufferedImage(
                100,
                100,
                BufferedImage.TYPE_INT_RGB
        );

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();

        ImageIO.write(image, "png", outputStream);

        MockMultipartFile imageWithUnsupportedContentType =
                new MockMultipartFile(
                        "file",
                        "mineral.png",
                        "application/octet-stream",
                        outputStream.toByteArray()
                );

        assertThatCode(() ->
                validator.validate(imageWithUnsupportedContentType))
                .doesNotThrowAnyException();
    }

    /**
     * Verifies that the validator rejects a PNG image with corrupted image data.
     */
    @Test
    void shouldRejectPngWithCorruptedImageData() {

        byte[] corruptedPng = {
                (byte) 0x89, 'P', 'N', 'G',
                0x0D, 0x0A, 0x1A, 0x0A,
                0x00, 0x00, 0x00, 0x00
        };

        MockMultipartFile corruptedImage = new MockMultipartFile(
                "file",
                "corrupted.png",
                "image/png",
                corruptedPng
        );

        assertThatThrownBy(() -> validator.validate(corruptedImage))
                .isInstanceOf(ImageValidationException.class);
    }

    /**
     * Verifies that the validator accepts an image exactly at the maximum dimension.
     */
    @Test
    void shouldAcceptImageAtMaximumDimension() throws IOException {

        BufferedImage image = new BufferedImage(
                10_000,
                1,
                BufferedImage.TYPE_INT_RGB
        );

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();

        ImageIO.write(image, "png", outputStream);

        MockMultipartFile maximumDimensionImage = new MockMultipartFile(
                "file",
                "maximum.png",
                "image/png",
                outputStream.toByteArray()
        );

        assertThatCode(() -> validator.validate(maximumDimensionImage))
                .doesNotThrowAnyException();
    }

    /**
     * Verifies that the validator accepts an image exactly at the maximum pixel count.
     */
    @Test
    void shouldAcceptImageAtMaximumPixelCount() throws IOException {

        BufferedImage image = new BufferedImage(
                5_000,
                5_000,
                BufferedImage.TYPE_INT_RGB
        );

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();

        ImageIO.write(image, "png", outputStream);

        MockMultipartFile maximumPixelCountImage = new MockMultipartFile(
                "file",
                "maximum.png",
                "image/png",
                outputStream.toByteArray()
        );

        assertThatCode(() -> validator.validate(maximumPixelCountImage))
                .doesNotThrowAnyException();
    }
}