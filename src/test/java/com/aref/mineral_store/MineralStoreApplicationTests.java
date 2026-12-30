
package com.aref.mineral_store;


import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.http.HttpStatus;

import org.testcontainers.postgresql.PostgreSQLContainer;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.Comparator;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;

import com.aref.mineral_store.product.ProductCategory;
import com.aref.mineral_store.product.dto.ProductRequest;
import com.aref.mineral_store.product.dto.ProductResponse;
import com.aref.mineral_store.product.dto.ProductUpdateRequest;
import com.aref.mineral_store.product.dto.ProductPatchRequest;
import com.aref.mineral_store.product.Product;
import com.aref.mineral_store.product.ProductService;
import com.aref.mineral_store.product.ProductRepository;
import com.aref.mineral_store.product.translation.ProductTranslation;
import com.aref.mineral_store.product.image.dto.ProductImageResponse;
import com.aref.mineral_store.product.image.dto.ProductImageUpdateRequest;
import com.aref.mineral_store.product.image.ProductImageService;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(
		webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
		properties = {
				"spring.jpa.hibernate.ddl-auto=create-drop",
				"spring.jpa.show-sql=false"
		}
)
@AutoConfigureRestTestClient
class MineralStoreApplicationTests {

	private static Path testImageStorageDirectory;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private RestTestClient restTestClient;

	@Autowired
	private ProductRepository productRepository;

	@Autowired
	private PlatformTransactionManager transactionManager;

	@Autowired
	private ProductImageService productImageService;

	@Autowired
	private ProductService productService;

	@DynamicPropertySource
	static void configureProperties(DynamicPropertyRegistry registry) {
		try {
			testImageStorageDirectory =
					Files.createTempDirectory("mineral-store-test-images-");
		} catch (IOException exception) {
			throw new UncheckedIOException(
					"Could not create temporary image storage directory.",
					exception
			);
		}

		registry.add(
				"app.storage.location",
				() -> testImageStorageDirectory.toString()
		);
	}

	// helper method
	private byte[] createTestImage() throws IOException {

		BufferedImage image = new BufferedImage(
				100,
				100,
				BufferedImage.TYPE_INT_RGB
		);

		ByteArrayOutputStream outputStream = new ByteArrayOutputStream();

		ImageIO.write(image, "png", outputStream);

		return outputStream.toByteArray();
	}

	// helper method
	private Set<Path> findStoredFiles() throws IOException {

		try (var paths = Files.walk(testImageStorageDirectory)) {

			return paths
					.filter(Files::isRegularFile)
					.collect(Collectors.toSet());
		}
	}


	/**
	 * Removes files left by previous tests before each test starts.
	 * This ensures that every test begins with an empty image storage directory.
	 */
	@BeforeEach
	void cleanImageStorageBeforeTest() throws IOException {
		clearImageStorageDirectory();
	}

	/**
	 * Removes files created by the current test after it finishes.
	 * This prevents image files from leaking into subsequent tests.
	 */
	@AfterEach
	void cleanImageStorageAfterTest() throws IOException {
		clearImageStorageDirectory();
	}

	/**
	 * Deletes all files and subdirectories inside the test image storage
	 * directory while preserving the root directory itself.
	 */
	private void clearImageStorageDirectory() throws IOException {

		try (var paths = Files.walk(testImageStorageDirectory)) {

			List<Path> pathsToDelete = paths
					.filter(path -> !path.equals(testImageStorageDirectory))
					.sorted(Comparator.reverseOrder())
					.toList();

			for (Path path : pathsToDelete) {
				Files.deleteIfExists(path);
			}
		}
	}


	/**
	 * Verifies that the Spring application context starts successfully
	 * and that the JdbcTemplate bean is available for database operations.
	 */
	@Test
	void contextLoads() {
		assertThat(jdbcTemplate).isNotNull();
	}


	/**
	 * Verifies that the application is connected to the dedicated
	 * Testcontainers PostgreSQL database rather than the development database.
	 * ---
	 * Executes a SQL query to retrieve the current database name
	 * and checks that it matches "mineral_store_test".
	 */
	@Test
	void shouldConnectToTestDatabase() {
		String databaseName = jdbcTemplate.queryForObject(
				"SELECT current_database()",
				String.class
		);

		assertThat(databaseName).isEqualTo("mineral_store_test");
	}

	/**
	 * Verifies the GET /api/products endpoint.
	 * ---
	 * Creates a product through the POST /api/products endpoint,
	 * then retrieves the complete product collection.
	 * ---
	 * Checks that the response has HTTP 200 OK status, is a JSON array,
	 * and contains the newly created product with the expected
	 * name, price, category, active status, and language code.
	 */
	@Test
	void shouldReturnAllProducts() {

		String productCode = "TEST-AMETHYST-001";

		ProductRequest request = new ProductRequest(
				"Amethyst",
				new BigDecimal("125.50"),
				ProductCategory.MINERAL,
				"Purple quartz crystal",
				true,
				productCode,
				new BigDecimal("25.500"),
				"30 x 20 x 15 mm"
		);

		// Create a product through the API.
		restTestClient.post()
				.uri("/api/products")
				.body(request)
				.exchange()
				.expectStatus().isCreated();

		// Retrieve all products and verify the created product.
		restTestClient.get()
				.uri("/api/products")
				.exchange()
				.expectStatus().isOk()
				.expectBody()
				.jsonPath("$").isArray()
				.jsonPath("$[?(@.code == '%s')].name".formatted(productCode))
				.isEqualTo("Amethyst")
				.jsonPath("$[?(@.code == '%s')].price".formatted(productCode))
				.isEqualTo(125.50)
				.jsonPath("$[?(@.code == '%s')].category".formatted(productCode))
				.isEqualTo("MINERAL")
				.jsonPath("$[?(@.code == '%s')].active".formatted(productCode))
				.isEqualTo(true)
				.jsonPath("$[?(@.code == '%s')].languageCode".formatted(productCode))
				.isEqualTo("fa");
	}

	/**
	 * Verifies the GET /api/products/{id} endpoint.
	 * ---
	 * Creates a product through the POST /api/products endpoint
	 * and captures its generated database ID from the response.
	 * ---
	 * Uses that ID to retrieve the individual product and verifies
	 * its HTTP response status and returned product information,
	 * including its ID, name, price, category, active status,
	 * product code, and language code.
	 */
	@Test
	void shouldReturnProductById() {

		String productCode = "TEST-QUARTZ-001";

		ProductRequest request = new ProductRequest(
				"Rose Quartz",
				new BigDecimal("85.50"),
				ProductCategory.MINERAL,
				"Pink variety of quartz",
				true,
				productCode,
				new BigDecimal("40.000"),
				"40 x 30 x 20 mm"
		);

		// Create a product and capture the response.
		ProductResponse createdProduct = restTestClient.post()
				.uri("/api/products")
				.body(request)
				.exchange()
				.expectStatus().isCreated()
				.expectBody(ProductResponse.class)
				.returnResult()
				.getResponseBody();

		assertThat(createdProduct).isNotNull();

		Long productId = createdProduct.id();

		// Retrieve the product using its generated ID.
		restTestClient.get()
				.uri("/api/products/{id}", productId)
				.exchange()
				.expectStatus().isOk()
				.expectBody()
				.jsonPath("$.id").isEqualTo(productId)
				.jsonPath("$.name").isEqualTo("Rose Quartz")
				.jsonPath("$.price").isEqualTo(85.50)
				.jsonPath("$.category").isEqualTo("MINERAL")
				.jsonPath("$.active").isEqualTo(true)
				.jsonPath("$.code").isEqualTo(productCode)
				.jsonPath("$.languageCode").isEqualTo("fa");
	}

	/**
	 * Verifies the POST /api/products endpoint.
	 * ---
	 * Sends a product creation request and checks that the API
	 * returns HTTP 201 Created with the expected product information.
	 * ---
	 * Also verifies that the database-generated product ID is present
	 * in the response.
	 */
	@Test
	void shouldCreateProduct() {

		ProductRequest request = new ProductRequest(
				"Amethyst",
				new BigDecimal("125.50"),
				ProductCategory.MINERAL,
				"Purple quartz crystal",
				true,
				"TEST-CREATE-001",
				new BigDecimal("25.500"),
				"30 x 20 x 15 mm"
		);

		ProductResponse createdProduct = restTestClient.post()
				.uri("/api/products")
				.body(request)
				.exchange()
				.expectStatus().isCreated()
				.expectBody(ProductResponse.class)
				.returnResult()
				.getResponseBody();

		assertThat(createdProduct).isNotNull();
		assertThat(createdProduct.id()).isNotNull();
		assertThat(createdProduct.name()).isEqualTo("Amethyst");
		assertThat(createdProduct.price()).isEqualByComparingTo("125.50");
		assertThat(createdProduct.category()).isEqualTo(ProductCategory.MINERAL);
		assertThat(createdProduct.active()).isTrue();
		assertThat(createdProduct.code()).isEqualTo("TEST-CREATE-001");
		assertThat(createdProduct.weightGrams()).isEqualByComparingTo("25.500");
		assertThat(createdProduct.dimensions()).isEqualTo("30 x 20 x 15 mm");
		assertThat(createdProduct.languageCode()).isEqualTo("fa");
	}


	/**
	 * Verifies the PUT /api/products/{id} endpoint.
	 * ---
	 * Creates a product, then sends a complete update request
	 * using its generated ID.
	 * ---
	 * Checks that the API returns HTTP 200 OK and that all
	 * product fields contain the updated values.
	 */
	@Test
	void shouldUpdateProduct() {

		// Create the original product.
		ProductRequest createRequest = new ProductRequest(
				"Amethyst",
				new BigDecimal("125.50"),
				ProductCategory.MINERAL,
				"Purple quartz crystal",
				true,
				"TEST-PUT-001",
				new BigDecimal("25.500"),
				"30 x 20 x 15 mm"
		);

		ProductResponse createdProduct = restTestClient.post()
				.uri("/api/products")
				.body(createRequest)
				.exchange()
				.expectStatus().isCreated()
				.expectBody(ProductResponse.class)
				.returnResult()
				.getResponseBody();

		assertThat(createdProduct).isNotNull();

		Long productId = createdProduct.id();

		// Prepare the updated product information.
		ProductUpdateRequest updateRequest = new ProductUpdateRequest(
				"Rose Quartz",
				new BigDecimal("185.75"),
				ProductCategory.GEMSTONE,
				"Beautiful pink quartz specimen",
				false,
				"TEST-PUT-001",
				new BigDecimal("35.250"),
				"45 x 35 x 25 mm"
		);

		// Update the product.
		ProductResponse updatedProduct = restTestClient.put()
				.uri("/api/products/{id}", productId)
				.body(updateRequest)
				.exchange()
				.expectStatus().isOk()
				.expectBody(ProductResponse.class)
				.returnResult()
				.getResponseBody();

		// Verify the updated product.
		assertThat(updatedProduct).isNotNull();
		assertThat(updatedProduct.id()).isEqualTo(productId);
		assertThat(updatedProduct.name()).isEqualTo("Rose Quartz");
		assertThat(updatedProduct.price()).isEqualByComparingTo("185.75");
		assertThat(updatedProduct.category()).isEqualTo(ProductCategory.GEMSTONE);
		assertThat(updatedProduct.description())
				.isEqualTo("Beautiful pink quartz specimen");
		assertThat(updatedProduct.active()).isFalse();
		assertThat(updatedProduct.code()).isEqualTo("TEST-PUT-001");
		assertThat(updatedProduct.weightGrams())
				.isEqualByComparingTo("35.250");
		assertThat(updatedProduct.dimensions())
				.isEqualTo("45 x 35 x 25 mm");
		assertThat(updatedProduct.languageCode()).isEqualTo("fa");
	}

	/**
	 * Verifies the PATCH /api/products/{id} endpoint.
	 * ---
	 * Creates a product, then sends a partial update request
	 * containing only the product name.
	 * ---
	 * Checks that the API returns HTTP 200 OK, updates the specified
	 * field, and preserves all other product fields that were not
	 * included in the PATCH request.
	 */
	@Test
	void shouldPatchProduct() {

		// Arrange: create the original product
		ProductRequest request = new ProductRequest(
				"Amethyst",
				new BigDecimal("125.50"),
				ProductCategory.MINERAL,
				"Purple mineral specimen",
				true,
				"TEST-PATCH-001",
				new BigDecimal("25.500"),
				"30 x 20 x 15 mm"
		);

		ProductResponse createdProduct = restTestClient.post()
				.uri("/api/products")
				.body(request)
				.exchange()
				.expectStatus().isCreated()
				.expectBody(ProductResponse.class)
				.returnResult()
				.getResponseBody();

		assertThat(createdProduct).isNotNull();

		Long productId = createdProduct.id();
		assertThat(productId).isNotNull();

		// Act: update only the product name
		ProductPatchRequest patchRequest = new ProductPatchRequest(
				"Blue Amethyst",
				null,
				null,
				null,
				null,
				null,
				null,
				null
		);

		restTestClient.patch()
				.uri("/api/products/{id}", productId)
				.body(patchRequest)
				.exchange()
				.expectStatus().isOk()
				.expectBody(ProductResponse.class)
				.value(response -> {

					// Assert: name was updated
					assertThat(response.name()).isEqualTo("Blue Amethyst");

					// Assert: other fields remain unchanged
					assertThat(response.price())
							.isEqualByComparingTo("125.50");
					assertThat(response.category())
							.isEqualTo(ProductCategory.MINERAL);
					assertThat(response.description())
							.isEqualTo("Purple mineral specimen");
					assertThat(response.active()).isTrue();
					assertThat(response.code())
							.isEqualTo("TEST-PATCH-001");
					assertThat(response.weightGrams())
							.isEqualByComparingTo("25.500");
					assertThat(response.dimensions())
							.isEqualTo("30 x 20 x 15 mm");
					assertThat(response.languageCode()).isEqualTo("fa");
				});
	}

	/**
	 * Verifies that the POST /api/products endpoint rejects
	 * a product creation request with a blank name.
	 * ---
	 * Sends a request containing a whitespace-only product name
	 * and checks that the API returns HTTP 400 Bad Request
	 * due to validation failure.
	 */
	@Test
	void shouldRejectProductWithBlankName() {

		ProductRequest request = new ProductRequest(
				"   ",
				new BigDecimal("125.50"),
				ProductCategory.MINERAL,
				"Purple quartz crystal",
				true,
				"TEST-INVALID-001",
				new BigDecimal("25.500"),
				"30 x 20 x 15 mm"
		);

		restTestClient.post()
				.uri("/api/products")
				.body(request)
				.exchange()
				.expectStatus().isBadRequest();
	}

	/**
	 * Verifies that the POST /api/products endpoint rejects
	 * a product creation request with a negative price.
	 * ---
	 * Sends a request containing a price below the minimum
	 * permitted value and checks that the API returns
	 * HTTP 400 Bad Request due to validation failure.
	 */
	@Test
	void shouldRejectProductWithNegativePrice() {

		ProductRequest request = new ProductRequest(
				"Amethyst",
				new BigDecimal("-10.00"),
				ProductCategory.MINERAL,
				"Purple quartz crystal",
				true,
				"TEST-INVALID-002",
				new BigDecimal("25.500"),
				"30 x 20 x 15 mm"
		);

		restTestClient.post()
				.uri("/api/products")
				.body(request)
				.exchange()
				.expectStatus().isBadRequest();
	}

	/**
	 * Verifies that the POST /api/products endpoint rejects
	 * a product creation request with a missing name.
	 * ---
	 * Sends a request with a null product name and checks that
	 * the API returns HTTP 400 Bad Request because the name
	 * is required.
	 */
	@Test
	void shouldRejectProductWithMissingName() {

		ProductRequest request = new ProductRequest(
				null,
				new BigDecimal("125.50"),
				ProductCategory.MINERAL,
				"Purple quartz crystal",
				true,
				"TEST-INVALID-003",
				new BigDecimal("25.500"),
				"30 x 20 x 15 mm"
		);

		restTestClient.post()
				.uri("/api/products")
				.body(request)
				.exchange()
				.expectStatus().isBadRequest();
	}

	/**
	 * Verifies that the POST /api/products endpoint rejects
	 * a product creation request with a duplicate product code.
	 * ---
	 * Creates a product, then attempts to create another product
	 * using the same code and checks that the API returns
	 * HTTP 409 Conflict.
	 */
	@Test
	void shouldRejectProductWithDuplicateCode() {

		String productCode = "TEST-DUPLICATE-001";

		ProductRequest firstRequest = new ProductRequest(
				"Amethyst",
				new BigDecimal("125.50"),
				ProductCategory.MINERAL,
				"Purple quartz crystal",
				true,
				productCode,
				new BigDecimal("25.500"),
				"30 x 20 x 15 mm"
		);

		ProductRequest secondRequest = new ProductRequest(
				"Rose Quartz",
				new BigDecimal("85.50"),
				ProductCategory.MINERAL,
				"Pink variety of quartz",
				true,
				productCode,
				new BigDecimal("40.000"),
				"40 x 30 x 20 mm"
		);

		// Create the first product successfully.
		restTestClient.post()
				.uri("/api/products")
				.body(firstRequest)
				.exchange()
				.expectStatus().isCreated();

		// Attempt to create another product with the same code.
		restTestClient.post()
				.uri("/api/products")
				.body(secondRequest)
				.exchange()
				.expectStatus().isEqualTo(409);
	}

	/**
	 * Verifies that the PUT /api/products/{id} endpoint
	 * returns HTTP 404 Not Found when the product does not exist.
	 */
	@Test
	void shouldReturnNotFoundWhenUpdatingNonexistentProduct() {

		Long nonexistentProductId = 999999L;

		ProductUpdateRequest request = new ProductUpdateRequest(
				"Amethyst",
				new BigDecimal("125.50"),
				ProductCategory.MINERAL,
				"Purple quartz crystal",
				true,
				"TEST-NOTFOUND-001",
				new BigDecimal("25.500"),
				"30 x 20 x 15 mm"
		);

		restTestClient.put()
				.uri("/api/products/{id}", nonexistentProductId)
				.body(request)
				.exchange()
				.expectStatus().isNotFound();
	}

	/**
	 * Verifies that PATCH rejects a product name
	 * containing only whitespace.
	 */
	@Test
	void shouldRejectPatchWithBlankName() {

		ProductRequest createRequest = new ProductRequest(
				"Amethyst",
				new BigDecimal("125.50"),
				ProductCategory.MINERAL,
				"Purple quartz crystal",
				true,
				"TEST-PATCH-INVALID-001",
				new BigDecimal("25.500"),
				"30 x 20 x 15 mm"
		);

		ProductResponse createdProduct = restTestClient.post()
				.uri("/api/products")
				.body(createRequest)
				.exchange()
				.expectStatus().isCreated()
				.expectBody(ProductResponse.class)
				.returnResult()
				.getResponseBody();

		assertThat(createdProduct).isNotNull();

		Long productId = createdProduct.id();

		ProductPatchRequest patchRequest = new ProductPatchRequest(
				"   ",
				null,
				null,
				null,
				null,
				null,
				null,
				null
		);

		restTestClient.patch()
				.uri("/api/products/{id}", productId)
				.body(patchRequest)
				.exchange()
				.expectStatus().isBadRequest();
	}

	/**
	 * Verifies that PATCH rejects a negative product price.
	 */
	@Test
	void shouldRejectPatchWithNegativePrice() {

		ProductRequest createRequest = new ProductRequest(
				"Amethyst",
				new BigDecimal("125.50"),
				ProductCategory.MINERAL,
				"Purple quartz crystal",
				true,
				"TEST-PATCH-INVALID-002",
				new BigDecimal("25.500"),
				"30 x 20 x 15 mm"
		);

		ProductResponse createdProduct = restTestClient.post()
				.uri("/api/products")
				.body(createRequest)
				.exchange()
				.expectStatus().isCreated()
				.expectBody(ProductResponse.class)
				.returnResult()
				.getResponseBody();

		assertThat(createdProduct).isNotNull();

		Long productId = createdProduct.id();

		ProductPatchRequest patchRequest = new ProductPatchRequest(
				null,
				new BigDecimal("-10.00"),
				null,
				null,
				null,
				null,
				null,
				null
		);

		restTestClient.patch()
				.uri("/api/products/{id}", productId)
				.body(patchRequest)
				.exchange()
				.expectStatus().isBadRequest();
	}

	/**
	 * Verifies that PATCH returns HTTP 404 Not Found
	 * when the product does not exist.
	 */
	@Test
	void shouldReturnNotFoundWhenPatchingNonexistentProduct() {

		Long nonexistentProductId = 999999L;

		ProductPatchRequest patchRequest = new ProductPatchRequest(
				"Amethyst",
				null,
				null,
				null,
				null,
				null,
				null,
				null
		);

		restTestClient.patch()
				.uri("/api/products/{id}", nonexistentProductId)
				.body(patchRequest)
				.exchange()
				.expectStatus().isNotFound();
	}

	/**
	 * Verifies that PUT rejects an update when the new product code
	 * is already assigned to another product.
	 */
	@Test
	void shouldRejectUpdateWithDuplicateCode() {

		ProductRequest firstRequest = new ProductRequest(
				"Amethyst",
				new BigDecimal("125.50"),
				ProductCategory.MINERAL,
				"Purple quartz crystal",
				true,
				"TEST-PUT-DUPLICATE-001",
				new BigDecimal("25.500"),
				"30 x 20 x 15 mm"
		);

		ProductRequest secondRequest = new ProductRequest(
				"Rose Quartz",
				new BigDecimal("85.50"),
				ProductCategory.MINERAL,
				"Pink variety of quartz",
				true,
				"TEST-PUT-DUPLICATE-002",
				new BigDecimal("40.000"),
				"40 x 30 x 20 mm"
		);

		// Create both products.
		ProductResponse firstProduct = restTestClient.post()
				.uri("/api/products")
				.body(firstRequest)
				.exchange()
				.expectStatus().isCreated()
				.expectBody(ProductResponse.class)
				.returnResult()
				.getResponseBody();

		ProductResponse secondProduct = restTestClient.post()
				.uri("/api/products")
				.body(secondRequest)
				.exchange()
				.expectStatus().isCreated()
				.expectBody(ProductResponse.class)
				.returnResult()
				.getResponseBody();

		assertThat(firstProduct).isNotNull();
		assertThat(secondProduct).isNotNull();

		// Try to assign the first product's code to the second product.
		ProductUpdateRequest updateRequest = new ProductUpdateRequest(
				"Rose Quartz",
				new BigDecimal("95.50"),
				ProductCategory.MINERAL,
				"Updated pink quartz specimen",
				true,
				"TEST-PUT-DUPLICATE-001",
				new BigDecimal("40.000"),
				"40 x 30 x 20 mm"
		);

		restTestClient.put()
				.uri("/api/products/{id}", secondProduct.id())
				.body(updateRequest)
				.exchange()
				.expectStatus().isEqualTo(409);
	}

	/**
	 * Verifies that PATCH rejects an update when the new product code
	 * is already assigned to another product.
	 */
	@Test
	void shouldRejectPatchWithDuplicateCode() {

		ProductRequest firstRequest = new ProductRequest(
				"Amethyst",
				new BigDecimal("125.50"),
				ProductCategory.MINERAL,
				"Purple quartz crystal",
				true,
				"TEST-PATCH-DUPLICATE-001",
				new BigDecimal("25.500"),
				"30 x 20 x 15 mm"
		);

		ProductRequest secondRequest = new ProductRequest(
				"Rose Quartz",
				new BigDecimal("85.50"),
				ProductCategory.MINERAL,
				"Pink variety of quartz",
				true,
				"TEST-PATCH-DUPLICATE-002",
				new BigDecimal("40.000"),
				"40 x 30 x 20 mm"
		);

		// Create both products.
		ProductResponse firstProduct = restTestClient.post()
				.uri("/api/products")
				.body(firstRequest)
				.exchange()
				.expectStatus().isCreated()
				.expectBody(ProductResponse.class)
				.returnResult()
				.getResponseBody();

		ProductResponse secondProduct = restTestClient.post()
				.uri("/api/products")
				.body(secondRequest)
				.exchange()
				.expectStatus().isCreated()
				.expectBody(ProductResponse.class)
				.returnResult()
				.getResponseBody();

		assertThat(firstProduct).isNotNull();
		assertThat(secondProduct).isNotNull();

		// Try to assign the first product's code to the second product.
		ProductPatchRequest patchRequest = new ProductPatchRequest(
				null,
				null,
				null,
				null,
				null,
				"TEST-PATCH-DUPLICATE-001",
				null,
				null
		);

		restTestClient.patch()
				.uri("/api/products/{id}", secondProduct.id())
				.body(patchRequest)
				.exchange()
				.expectStatus().isEqualTo(409);
	}

	/**
	 * Verifies that DELETE removes a product successfully.
	 * ---
	 * Creates a product, deletes it, and then verifies
	 * that it can no longer be retrieved.
	 */
	@Test
	void shouldDeleteProduct() {

		ProductRequest request = new ProductRequest(
				"Amethyst",
				new BigDecimal("125.50"),
				ProductCategory.MINERAL,
				"Purple quartz crystal",
				true,
				"TEST-DELETE-001",
				new BigDecimal("25.500"),
				"30 x 20 x 15 mm"
		);

		// Create the product.
		ProductResponse createdProduct = restTestClient.post()
				.uri("/api/products")
				.body(request)
				.exchange()
				.expectStatus().isCreated()
				.expectBody(ProductResponse.class)
				.returnResult()
				.getResponseBody();

		assertThat(createdProduct).isNotNull();

		Long productId = createdProduct.id();
		assertThat(productId).isNotNull();

		// Delete the product.
		restTestClient.delete()
				.uri("/api/products/{id}", productId)
				.exchange()
				.expectStatus().isNoContent();

		// Verify that the product no longer exists.
		restTestClient.get()
				.uri("/api/products/{id}", productId)
				.exchange()
				.expectStatus().isNotFound();
	}

	/**
	 * Verifies that GET /api/products/{id}?lang=en
	 * returns the English translation when one exists.
	 */
	@Test
	void shouldReturnProductInEnglishWhenEnglishTranslationExists() {

		// Arrange: create a product with Persian base information.
		ProductRequest request = new ProductRequest(
				"آمتیست",
				new BigDecimal("125.50"),
				ProductCategory.MINERAL,
				"بلور بنفش کوارتز",
				true,
				"TEST-TRANSLATION-EN-001",
				new BigDecimal("25.500"),
				"30 x 20 x 15 mm"
		);

		ProductResponse createdProduct = restTestClient.post()
				.uri("/api/products")
				.body(request)
				.exchange()
				.expectStatus().isCreated()
				.expectBody(ProductResponse.class)
				.returnResult()
				.getResponseBody();

		assertThat(createdProduct).isNotNull();

		Long productId = createdProduct.id();
		assertThat(productId).isNotNull();

		// Arrange: add the English translation inside a transaction.
		TransactionTemplate transactionTemplate =
				new TransactionTemplate(transactionManager);

		transactionTemplate.executeWithoutResult(status -> {

			Product product = productRepository.findById(productId)
					.orElseThrow();

			product.addTranslation(
					new ProductTranslation(
							"en",
							"Amethyst",
							"Purple quartz crystal"
					)
			);
		});

		// Act: request the product in English.
		restTestClient.get()
				.uri("/api/products/{id}?lang=en", productId)
				.exchange()
				.expectStatus().isOk()
				.expectBody(ProductResponse.class)
				.value(response -> {

					// Assert: translated fields are returned.
					assertThat(response.name()).isEqualTo("Amethyst");
					assertThat(response.description())
							.isEqualTo("Purple quartz crystal");
					assertThat(response.languageCode()).isEqualTo("en");

					// Assert: other product information is unchanged.
					assertThat(response.id()).isEqualTo(productId);
					assertThat(response.price())
							.isEqualByComparingTo("125.50");
					assertThat(response.category())
							.isEqualTo(ProductCategory.MINERAL);
				});
	}

	/**
	 * Verifies the fallback behavior when a requested product translation
	 * does not exist.
	 * ---
	 * Creates a product with its original Persian name and description,
	 * without adding an English translation.
	 * ---
	 * Requests the product in English using the lang=en query parameter
	 * and checks that the API returns HTTP 200 OK with the original
	 * product name and description instead of failing or returning
	 * empty translated fields.
	 * ---
	 * Also verifies that the product ID, price, and category remain
	 * unchanged.
	 */
	@Test
	void shouldReturnBaseProductInformationWhenTranslationDoesNotExist() {

		// Arrange: create a product with its original Persian information.
		ProductRequest request = new ProductRequest(
				"آمتیست",
				new BigDecimal("125.50"),
				ProductCategory.MINERAL,
				"بلور بنفش کوارتز",
				true,
				"TEST-TRANSLATION-FALLBACK-001",
				new BigDecimal("25.500"),
				"30 x 20 x 15 mm"
		);

		ProductResponse createdProduct = restTestClient.post()
				.uri("/api/products")
				.body(request)
				.exchange()
				.expectStatus().isCreated()
				.expectBody(ProductResponse.class)
				.returnResult()
				.getResponseBody();

		assertThat(createdProduct).isNotNull();

		Long productId = createdProduct.id();
		assertThat(productId).isNotNull();

		// Act: request English, even though no English translation exists.
		restTestClient.get()
				.uri("/api/products/{id}?lang=en", productId)
				.exchange()
				.expectStatus().isOk()
				.expectBody(ProductResponse.class)
				.value(response -> {

					// Assert: original product information is returned.
					assertThat(response.name()).isEqualTo("آمتیست");
					assertThat(response.description())
							.isEqualTo("بلور بنفش کوارتز");

					// Assert: other product information remains unchanged.
					assertThat(response.id()).isEqualTo(productId);
					assertThat(response.price())
							.isEqualByComparingTo("125.50");
					assertThat(response.category())
							.isEqualTo(ProductCategory.MINERAL);
				});
	}

	/**
	 * Verifies that the GET /api/products/{id} endpoint rejects
	 * requests containing an unsupported language code.
	 * ---
	 * Creates a product, then requests it using the unsupported
	 * language code "fr".
	 * ---
	 * Checks that the API returns HTTP 400 Bad Request instead
	 * of returning product information in an unsupported language.
	 */
	@Test
	void shouldRejectUnsupportedLanguage() {

		ProductRequest request = new ProductRequest(
				"Amethyst",
				new BigDecimal("125.50"),
				ProductCategory.MINERAL,
				"Purple quartz crystal",
				true,
				"TEST-UNSUPPORTED-LANG-001",
				new BigDecimal("25.500"),
				"30 x 20 x 15 mm"
		);

		ProductResponse createdProduct = restTestClient.post()
				.uri("/api/products")
				.body(request)
				.exchange()
				.expectStatus().isCreated()
				.expectBody(ProductResponse.class)
				.returnResult()
				.getResponseBody();

		assertThat(createdProduct).isNotNull();

		Long productId = createdProduct.id();
		assertThat(productId).isNotNull();

		// Request the product using an unsupported language.
		restTestClient.get()
				.uri("/api/products/{id}?lang=fr", productId)
				.exchange()
				.expectStatus().isBadRequest();
	}

	/**
	 * Verifies that GET /api/products?lang=en
	 * returns English translations for products when they exist.
	 * ---
	 * Creates a product with its original Persian information,
	 * then adds an English translation inside a transaction.
	 * ---
	 * Retrieves the product collection using the lang=en query parameter
	 * and verifies that the product is returned with its translated
	 * name, description, and language code.
	 */
	@Test
	void shouldReturnAllProductsInEnglishWhenEnglishTranslationExists() {

		String productCode = "TEST-ALL-TRANSLATION-EN-001";

		// Arrange: create a product with Persian base information.
		ProductRequest request = new ProductRequest(
				"آمتیست",
				new BigDecimal("125.50"),
				ProductCategory.MINERAL,
				"بلور بنفش کوارتز",
				true,
				productCode,
				new BigDecimal("25.500"),
				"30 x 20 x 15 mm"
		);

		ProductResponse createdProduct = restTestClient.post()
				.uri("/api/products")
				.body(request)
				.exchange()
				.expectStatus().isCreated()
				.expectBody(ProductResponse.class)
				.returnResult()
				.getResponseBody();

		assertThat(createdProduct).isNotNull();

		Long productId = createdProduct.id();
		assertThat(productId).isNotNull();

		// Arrange: add the English translation inside a transaction.
		TransactionTemplate transactionTemplate =
				new TransactionTemplate(transactionManager);

		transactionTemplate.executeWithoutResult(status -> {

			Product product = productRepository.findById(productId)
					.orElseThrow();

			product.addTranslation(
					new ProductTranslation(
							"en",
							"Amethyst",
							"Purple quartz crystal"
					)
			);
		});

		// Act: retrieve all products in English.
		restTestClient.get()
				.uri("/api/products?lang=en")
				.exchange()
				.expectStatus().isOk()
				.expectBody()
				.jsonPath("$").isArray()
				.jsonPath("$[?(@.code == '%s')].name".formatted(productCode))
				.isEqualTo("Amethyst")
				.jsonPath("$[?(@.code == '%s')].description".formatted(productCode))
				.isEqualTo("Purple quartz crystal")
				.jsonPath("$[?(@.code == '%s')].languageCode".formatted(productCode))
				.isEqualTo("en")
				.jsonPath("$[?(@.code == '%s')].id".formatted(productCode))
				.isEqualTo(productId.intValue());
	}


	/**
	 * Verifies that a product image can be uploaded successfully.
	 * ---
	 * <p>Creates a product, generates a small valid PNG image,
	 * and uploads it using a multipart/form-data request.</p>
	 * ---
	 * <p>Verifies that the API returns HTTP 201 Created,
	 * the expected image metadata is available, and the
	 * physical image file is stored in the configured
	 * image storage directory.</p>
	 */
	@Test
	void shouldUploadProductImage() throws IOException {

		// Arrange: create a product.
		ProductRequest request = new ProductRequest(
				"Amethyst",
				new BigDecimal("120.00"),
				ProductCategory.GEMSTONE,
				"Purple quartz",
				true,
				"AM-001",
				new BigDecimal("25.50"),
				"3x2x1 cm"
		);

		Long productId = restTestClient.post()
				.uri("/api/products")
				.body(request)
				.exchange()
				.expectStatus().isCreated()
				.expectBody(ProductResponse.class)
				.returnResult()
				.getResponseBody()
				.id();

		// Arrange: generate a valid PNG image.
		BufferedImage image = new BufferedImage(
				100,
				100,
				BufferedImage.TYPE_INT_RGB
		);

		ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
		ImageIO.write(image, "png", outputStream);

		byte[] imageBytes = outputStream.toByteArray();

		ByteArrayResource imageResource = new ByteArrayResource(imageBytes) {
			@Override
			public String getFilename() {
				return "amethyst.png";
			}
		};

		// Arrange: prepare multipart data.
		LinkedMultiValueMap<String, Object> multipartData =
				new LinkedMultiValueMap<>();

		multipartData.add("file", imageResource);

		// Arrange: count files before uploading.
		long filesBefore;

		try (Stream<Path> files = Files.list(testImageStorageDirectory)) {
			filesBefore = files
					.filter(Files::isRegularFile)
					.count();
		}

		// Act: upload the image.
		restTestClient.post()
				.uri("/api/products/{productId}/images", productId)
				.contentType(MediaType.MULTIPART_FORM_DATA)
				.body(multipartData)
				.exchange()
				.expectStatus().isCreated();

		// Act: retrieve the product's image metadata.
		ProductImageResponse[] uploadedImages = restTestClient.get()
				.uri("/api/products/{productId}/images", productId)
				.exchange()
				.expectStatus().isOk()
				.expectBody(ProductImageResponse[].class)
				.returnResult()
				.getResponseBody();

		// Assert: verify the uploaded image metadata.
		assertThat(uploadedImages).isNotNull();
		assertThat(uploadedImages).hasSize(1);

		ProductImageResponse uploadedImage = uploadedImages[0];

		assertThat(uploadedImage.id()).isNotNull();
		assertThat(uploadedImage.originalFilename())
				.isEqualTo("amethyst.png");
		assertThat(uploadedImage.contentType())
				.isEqualTo("image/png");
		assertThat(uploadedImage.displayOrder()).isZero();
		assertThat(uploadedImage.primary()).isTrue();

		// Assert: verify physical file storage.
		try (Stream<Path> files = Files.list(testImageStorageDirectory)) {
			long filesAfter = files
					.filter(Files::isRegularFile)
					.count();

			assertThat(filesAfter).isEqualTo(filesBefore + 1);
		}
	}

	/**
	 * Verifies that an uploaded product image can be retrieved successfully.
	 * ---
	 * <p>Creates a product, generates a valid PNG image, and uploads it
	 * using a multipart/form-data request.</p>
	 * ---
	 * <p>Retrieves the uploaded image metadata to obtain its ID, then
	 * requests the image content using the image content endpoint.</p>
	 * ---
	 * <p>Verifies that the API returns HTTP 200 OK, the expected
	 * Content-Type (image/png), and the exact same image bytes
	 * that were originally uploaded.</p>
	 */
	@Test
	void shouldRetrieveProductImageContent() throws IOException {

		// Arrange: create a product.
		ProductRequest request = new ProductRequest(
				"Amethyst",
				new BigDecimal("120.00"),
				ProductCategory.GEMSTONE,
				"Purple quartz",
				true,
				"AM-CONTENT-001",
				new BigDecimal("25.50"),
				"3x2x1 cm"
		);

		Long productId = restTestClient.post()
				.uri("/api/products")
				.body(request)
				.exchange()
				.expectStatus().isCreated()
				.expectBody(ProductResponse.class)
				.returnResult()
				.getResponseBody()
				.id();

		// Arrange: generate a valid PNG image.
		BufferedImage image = new BufferedImage(
				100,
				100,
				BufferedImage.TYPE_INT_RGB
		);

		ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
		ImageIO.write(image, "png", outputStream);

		byte[] imageBytes = outputStream.toByteArray();

		ByteArrayResource imageResource = new ByteArrayResource(imageBytes) {
			@Override
			public String getFilename() {
				return "amethyst.png";
			}
		};

		// Arrange: prepare multipart data.
		LinkedMultiValueMap<String, Object> multipartData =
				new LinkedMultiValueMap<>();

		multipartData.add("file", imageResource);

		// Act: upload the image and retrieve its metadata.
		restTestClient.post()
				.uri("/api/products/{productId}/images", productId)
				.contentType(MediaType.MULTIPART_FORM_DATA)
				.body(multipartData)
				.exchange()
				.expectStatus().isCreated();

		ProductImageResponse[] uploadedImages = restTestClient.get()
				.uri("/api/products/{productId}/images", productId)
				.exchange()
				.expectStatus().isOk()
				.expectBody(ProductImageResponse[].class)
				.returnResult()
				.getResponseBody();

		assertThat(uploadedImages).isNotNull();
		assertThat(uploadedImages).hasSize(1);

		Long imageId = uploadedImages[0].id();

		// Act: retrieve the image content.
		byte[] retrievedImageBytes = restTestClient.get()
				.uri("/api/products/{productId}/images/{imageId}",
						productId, imageId)
				.exchange()
				.expectStatus().isOk()
				.expectHeader().contentType(MediaType.IMAGE_PNG)
				.expectBody(byte[].class)
				.returnResult()
				.getResponseBody();

		// Assert: verify the retrieved image bytes.
		assertThat(retrievedImageBytes)
				.isEqualTo(imageBytes);
	}


	/**
	 * Verifies that retrieving a nonexistent product image returns HTTP 404 Not Found.
	 * ---
	 * <p>Creates a product without uploading any images, then requests an image
	 * using an ID that does not exist.</p>
	 * ---
	 * <p>Verifies that the API correctly responds with HTTP 404 Not Found
	 * instead of returning a successful response or an unexpected server error.</p>
	 */
	@Test
	void shouldReturnNotFoundWhenRetrievingNonexistentProductImage() {

		// Arrange: create a product without images.
		ProductRequest request = new ProductRequest(
				"Amethyst",
				new BigDecimal("120.00"),
				ProductCategory.GEMSTONE,
				"Purple quartz",
				true,
				"AM-MISSING-IMAGE-001",
				new BigDecimal("25.50"),
				"3x2x1 cm"
		);

		Long productId = restTestClient.post()
				.uri("/api/products")
				.body(request)
				.exchange()
				.expectStatus().isCreated()
				.expectBody(ProductResponse.class)
				.returnResult()
				.getResponseBody()
				.id();

		// Act & Assert: request an image that does not exist.
		restTestClient.get()
				.uri("/api/products/{productId}/images/{imageId}",
						productId, 999999L)
				.exchange()
				.expectStatus().isNotFound();
	}


	/**
	 * Verifies that an image cannot be retrieved through a different product's ID.
	 * ---
	 * <p>Creates two products, uploads an image to the first product,
	 * and attempts to retrieve that image using the second product's ID.</p>
	 * ---
	 * <p>Verifies that the API returns HTTP 404 Not Found because the
	 * requested image does not belong to the specified product.</p>
	 */
	@Test
	void shouldReturnNotFoundWhenRetrievingImageFromAnotherProduct() throws IOException {

		// Arrange: create the first product.
		ProductRequest firstProductRequest = new ProductRequest(
				"Amethyst",
				new BigDecimal("120.00"),
				ProductCategory.GEMSTONE,
				"Purple quartz",
				true,
				"AM-OTHER-PRODUCT-001",
				new BigDecimal("25.50"),
				"3x2x1 cm"
		);

		Long firstProductId = restTestClient.post()
				.uri("/api/products")
				.body(firstProductRequest)
				.exchange()
				.expectStatus().isCreated()
				.expectBody(ProductResponse.class)
				.returnResult()
				.getResponseBody()
				.id();

		// Arrange: create the second product.
		ProductRequest secondProductRequest = new ProductRequest(
				"Quartz",
				new BigDecimal("80.00"),
				ProductCategory.MINERAL,
				"Clear quartz",
				true,
				"QU-OTHER-PRODUCT-001",
				new BigDecimal("30.00"),
				"4x3x2 cm"
		);

		Long secondProductId = restTestClient.post()
				.uri("/api/products")
				.body(secondProductRequest)
				.exchange()
				.expectStatus().isCreated()
				.expectBody(ProductResponse.class)
				.returnResult()
				.getResponseBody()
				.id();

		// Arrange: generate a valid PNG image.
		BufferedImage image = new BufferedImage(
				100,
				100,
				BufferedImage.TYPE_INT_RGB
		);

		ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
		ImageIO.write(image, "png", outputStream);

		byte[] imageBytes = outputStream.toByteArray();

		ByteArrayResource imageResource = new ByteArrayResource(imageBytes) {
			@Override
			public String getFilename() {
				return "amethyst.png";
			}
		};

		// Arrange: prepare multipart data.
		LinkedMultiValueMap<String, Object> multipartData =
				new LinkedMultiValueMap<>();

		multipartData.add("file", imageResource);

		// Act: upload the image to the first product.
		restTestClient.post()
				.uri("/api/products/{productId}/images", firstProductId)
				.contentType(MediaType.MULTIPART_FORM_DATA)
				.body(multipartData)
				.exchange()
				.expectStatus().isCreated();

		// Arrange: retrieve the uploaded image ID.
		ProductImageResponse[] uploadedImages = restTestClient.get()
				.uri("/api/products/{productId}/images", firstProductId)
				.exchange()
				.expectStatus().isOk()
				.expectBody(ProductImageResponse[].class)
				.returnResult()
				.getResponseBody();

		assertThat(uploadedImages).isNotNull();
		assertThat(uploadedImages).hasSize(1);

		Long imageId = uploadedImages[0].id();

		// Act & Assert: request the image through the second product.
		restTestClient.get()
				.uri("/api/products/{productId}/images/{imageId}",
						secondProductId, imageId)
				.exchange()
				.expectStatus().isNotFound();
	}


	/**
	 * Verifies that retrieving an image for a nonexistent product returns HTTP 404 Not Found.
	 * ---
	 * <p>Requests an image using a product ID that does not exist
	 * in the database.</p>
	 * ---
	 * <p>Verifies that the API returns HTTP 404 Not Found because
	 * the requested product cannot be found.</p>
	 */
	@Test
	void shouldReturnNotFoundWhenRetrievingImageForNonexistentProduct() {

		// Arrange: use IDs that do not exist.
		Long nonexistentProductId = 999999L;
		Long imageId = 999999L;

		// Act & Assert: request an image for the nonexistent product.
		restTestClient.get()
				.uri("/api/products/{productId}/images/{imageId}",
						nonexistentProductId, imageId)
				.exchange()
				.expectStatus().isNotFound();
	}


	/**
	 * Verifies that a product image can be deleted successfully.
	 * ---
	 * <p>Creates a product, generates a valid PNG image, and uploads it
	 * using a multipart/form-data request.</p>
	 * ---
	 * <p>Deletes the uploaded image and verifies that the API returns
	 * HTTP 204 No Content.</p>
	 * ---
	 * <p>Also verifies that the image metadata is removed from the database
	 * and the physical image file is deleted from the storage directory.</p>
	 */
	@Test
	void shouldDeleteProductImage() throws IOException {

		// Arrange: create a product.
		ProductRequest request = new ProductRequest(
				"Amethyst",
				new BigDecimal("120.00"),
				ProductCategory.GEMSTONE,
				"Purple quartz",
				true,
				"AM-DELETE-001",
				new BigDecimal("25.50"),
				"3x2x1 cm"
		);

		Long productId = restTestClient.post()
				.uri("/api/products")
				.body(request)
				.exchange()
				.expectStatus().isCreated()
				.expectBody(ProductResponse.class)
				.returnResult()
				.getResponseBody()
				.id();

		// Arrange: generate a valid PNG image.
		BufferedImage image = new BufferedImage(
				100,
				100,
				BufferedImage.TYPE_INT_RGB
		);

		ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
		ImageIO.write(image, "png", outputStream);

		byte[] imageBytes = outputStream.toByteArray();

		ByteArrayResource imageResource = new ByteArrayResource(imageBytes) {
			@Override
			public String getFilename() {
				return "amethyst.png";
			}
		};

		// Arrange: prepare multipart data.
		LinkedMultiValueMap<String, Object> multipartData =
				new LinkedMultiValueMap<>();

		multipartData.add("file", imageResource);

		// Arrange: count files before uploading.
		long filesBefore;

		try (Stream<Path> files = Files.list(testImageStorageDirectory)) {
			filesBefore = files
					.filter(Files::isRegularFile)
					.count();
		}

		// Act: upload the image.
		restTestClient.post()
				.uri("/api/products/{productId}/images", productId)
				.contentType(MediaType.MULTIPART_FORM_DATA)
				.body(multipartData)
				.exchange()
				.expectStatus().isCreated();

		// Arrange: retrieve the uploaded image metadata.
		ProductImageResponse[] uploadedImages = restTestClient.get()
				.uri("/api/products/{productId}/images", productId)
				.exchange()
				.expectStatus().isOk()
				.expectBody(ProductImageResponse[].class)
				.returnResult()
				.getResponseBody();

		assertThat(uploadedImages).isNotNull();
		assertThat(uploadedImages).hasSize(1);

		Long imageId = uploadedImages[0].id();

		// Act: delete the uploaded image.
		restTestClient.delete()
				.uri("/api/products/{productId}/images/{imageId}",
						productId, imageId)
				.exchange()
				.expectStatus().isNoContent();

		// Assert: verify that image metadata has been deleted.
		ProductImageResponse[] remainingImages = restTestClient.get()
				.uri("/api/products/{productId}/images", productId)
				.exchange()
				.expectStatus().isOk()
				.expectBody(ProductImageResponse[].class)
				.returnResult()
				.getResponseBody();

		assertThat(remainingImages).isNotNull();
		assertThat(remainingImages).isEmpty();

		// Assert: verify that the physical image file has been deleted.
		try (Stream<Path> files = Files.list(testImageStorageDirectory)) {
			long filesAfter = files
					.filter(Files::isRegularFile)
					.count();

			assertThat(filesAfter).isEqualTo(filesBefore);
		}
	}

	/**
	 * Verifies that deleting a nonexistent product image returns HTTP 404.
	 * ---
	 * <p>Creates a product without uploading any images, then attempts
	 * to delete an image that does not exist.</p>
	 * ---
	 * <p>Also verifies that the product still exists and that its image
	 * collection remains empty after the failed deletion attempt.</p>
	 */
	@Test
	void shouldReturnNotFoundWhenDeletingNonexistentProductImage() {

		// Arrange: create a product without images.
		ProductRequest request = new ProductRequest(
				"Amethyst",
				new BigDecimal("25.00"),
				ProductCategory.MINERAL,
				"Purple quartz",
				true,
				"AM-DELETE-MISSING-001",
				new BigDecimal("100.00"),
				"10x5x3 cm"
		);

		ProductResponse createdProduct = restTestClient.post()
				.uri("/api/products")
				.body(request)
				.exchange()
				.expectStatus().isCreated()
				.expectBody(ProductResponse.class)
				.returnResult()
				.getResponseBody();

		Long productId = createdProduct.id();
		Long nonexistentImageId = 999999L;

		// Act & Assert: deleting a nonexistent image should return 404.
		restTestClient.delete()
				.uri("/api/products/{productId}/images/{imageId}",
						productId, nonexistentImageId)
				.exchange()
				.expectStatus().isNotFound();

		// Assert: the product should still exist.
		restTestClient.get()
				.uri("/api/products/{id}", productId)
				.exchange()
				.expectStatus().isOk();

		// Assert: the product should still have no images.
		restTestClient.get()
				.uri("/api/products/{productId}/images", productId)
				.exchange()
				.expectStatus().isOk()
				.expectBody(ProductImageResponse[].class)
				.value(images -> assertThat(images).isEmpty());
	}

	/**
	 * Verifies that a product cannot delete an image belonging to another product.
	 * ---
	 * <p>Creates two products and uploads an image to the first product.
	 * Then attempts to delete that image using the second product's ID.</p>
	 * ---
	 * <p>Verifies that the deletion request returns HTTP 404, the original
	 * image metadata remains in the database, and the physical image file
	 * remains in the storage directory.</p>
	 */
	@Test
	void shouldReturnNotFoundWhenDeletingImageFromAnotherProduct() throws IOException {

		// Arrange: create Product A.
		ProductRequest productARequest = new ProductRequest(
				"Amethyst",
				new BigDecimal("25.00"),
				ProductCategory.MINERAL,
				"Purple quartz",
				true,
				"AM-DELETE-OWNER-001",
				new BigDecimal("100.00"),
				"10x5x3 cm"
		);

		ProductResponse productA = restTestClient.post()
				.uri("/api/products")
				.body(productARequest)
				.exchange()
				.expectStatus().isCreated()
				.expectBody(ProductResponse.class)
				.returnResult()
				.getResponseBody();

		Long productAId = productA.id();

		// Arrange: create Product B.
		ProductRequest productBRequest = new ProductRequest(
				"Quartz",
				new BigDecimal("30.00"),
				ProductCategory.MINERAL,
				"Clear quartz",
				true,
				"QU-DELETE-OWNER-001",
				new BigDecimal("150.00"),
				"12x6x4 cm"
		);

		ProductResponse productB = restTestClient.post()
				.uri("/api/products")
				.body(productBRequest)
				.exchange()
				.expectStatus().isCreated()
				.expectBody(ProductResponse.class)
				.returnResult()
				.getResponseBody();

		Long productBId = productB.id();

		// Arrange: generate a valid PNG image.
		BufferedImage image = new BufferedImage(
				100, 100, BufferedImage.TYPE_INT_RGB
		);

		ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
		ImageIO.write(image, "png", outputStream);

		byte[] imageBytes = outputStream.toByteArray();

		// Arrange: prepare the multipart upload request.
		ByteArrayResource imageResource = new ByteArrayResource(imageBytes) {
			@Override
			public String getFilename() {
				return "amethyst.png";
			}
		};

		LinkedMultiValueMap<String, Object> multipartData =
				new LinkedMultiValueMap<>();

		multipartData.add("file", imageResource);

		// Arrange: count physical files before uploading.
		long filesBeforeUpload;

		try (Stream<Path> files = Files.list(testImageStorageDirectory)) {
			filesBeforeUpload = files.count();
		}

		// Act: upload the image to Product A.
		restTestClient.post()
				.uri("/api/products/{productId}/images", productAId)
				.contentType(MediaType.MULTIPART_FORM_DATA)
				.body(multipartData)
				.exchange()
				.expectStatus().isCreated();

		// Arrange: retrieve Product A's image ID.
		ProductImageResponse[] productAImages = restTestClient.get()
				.uri("/api/products/{productId}/images", productAId)
				.exchange()
				.expectStatus().isOk()
				.expectBody(ProductImageResponse[].class)
				.returnResult()
				.getResponseBody();

		assertThat(productAImages).hasSize(1);

		Long imageId = productAImages[0].id();

		// Assert: verify that the physical image file was created.
		long filesAfterUpload;

		try (Stream<Path> files = Files.list(testImageStorageDirectory)) {
			filesAfterUpload = files.count();
		}

		assertThat(filesAfterUpload).isEqualTo(filesBeforeUpload + 1);

		// Act & Assert: Product B must not be able to delete Product A's image.
		restTestClient.delete()
				.uri("/api/products/{productId}/images/{imageId}",
						productBId, imageId)
				.exchange()
				.expectStatus().isNotFound();

		// Assert: Product A's image metadata must remain intact.
		ProductImageResponse[] remainingImages = restTestClient.get()
				.uri("/api/products/{productId}/images", productAId)
				.exchange()
				.expectStatus().isOk()
				.expectBody(ProductImageResponse[].class)
				.returnResult()
				.getResponseBody();

		assertThat(remainingImages).hasSize(1);
		assertThat(remainingImages[0].id()).isEqualTo(imageId);

		// Assert: Product B must still have no images.
		restTestClient.get()
				.uri("/api/products/{productId}/images", productBId)
				.exchange()
				.expectStatus().isOk()
				.expectBody(ProductImageResponse[].class)
				.value(images -> assertThat(images).isEmpty());

		// Assert: the physical image file must still exist.
		long filesAfterFailedDeletion;

		try (Stream<Path> files = Files.list(testImageStorageDirectory)) {
			filesAfterFailedDeletion = files.count();
		}

		assertThat(filesAfterFailedDeletion).isEqualTo(filesAfterUpload);
	}

	/**
	 * Verifies that deleting an image through a nonexistent product ID
	 * returns HTTP 404.
	 * ---
	 * <p>Creates a valid product, uploads an image to it, and then attempts
	 * to delete that image using a nonexistent product ID.</p>
	 * ---
	 * <p>Also verifies that the original image metadata remains in the
	 * database and the physical image file remains in storage.</p>
	 */
	@Test
	void shouldReturnNotFoundWhenDeletingImageForNonexistentProduct() throws IOException {

		// Arrange: create a product.
		ProductRequest request = new ProductRequest(
				"Amethyst",
				new BigDecimal("25.00"),
				ProductCategory.MINERAL,
				"Purple quartz",
				true,
				"AM-DELETE-NONEXISTENT-PRODUCT-001",
				new BigDecimal("100.00"),
				"10x5x3 cm"
		);

		ProductResponse product = restTestClient.post()
				.uri("/api/products")
				.body(request)
				.exchange()
				.expectStatus().isCreated()
				.expectBody(ProductResponse.class)
				.returnResult()
				.getResponseBody();

		Long productId = product.id();

		// Arrange: generate a valid PNG image.
		BufferedImage image = new BufferedImage(
				100, 100, BufferedImage.TYPE_INT_RGB
		);

		ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
		ImageIO.write(image, "png", outputStream);

		byte[] imageBytes = outputStream.toByteArray();

		// Arrange: prepare the multipart upload request.
		ByteArrayResource imageResource = new ByteArrayResource(imageBytes) {
			@Override
			public String getFilename() {
				return "amethyst.png";
			}
		};

		LinkedMultiValueMap<String, Object> multipartData =
				new LinkedMultiValueMap<>();

		multipartData.add("file", imageResource);

		// Arrange: count physical files before uploading.
		long filesBeforeUpload;

		try (Stream<Path> files = Files.list(testImageStorageDirectory)) {
			filesBeforeUpload = files.count();
		}

		// Act: upload the image to the valid product.
		restTestClient.post()
				.uri("/api/products/{productId}/images", productId)
				.contentType(MediaType.MULTIPART_FORM_DATA)
				.body(multipartData)
				.exchange()
				.expectStatus().isCreated();

		// Arrange: retrieve the uploaded image ID.
		ProductImageResponse[] uploadedImages = restTestClient.get()
				.uri("/api/products/{productId}/images", productId)
				.exchange()
				.expectStatus().isOk()
				.expectBody(ProductImageResponse[].class)
				.returnResult()
				.getResponseBody();

		assertThat(uploadedImages).hasSize(1);

		Long imageId = uploadedImages[0].id();

		// Arrange: verify that the physical file was created.
		long filesAfterUpload;

		try (Stream<Path> files = Files.list(testImageStorageDirectory)) {
			filesAfterUpload = files.count();
		}

		assertThat(filesAfterUpload).isEqualTo(filesBeforeUpload + 1);

		// Act & Assert: attempt deletion using a nonexistent product ID.
		Long nonexistentProductId = 999999L;

		restTestClient.delete()
				.uri("/api/products/{productId}/images/{imageId}",
						nonexistentProductId, imageId)
				.exchange()
				.expectStatus().isNotFound();

		// Assert: the original product still has its image.
		ProductImageResponse[] remainingImages = restTestClient.get()
				.uri("/api/products/{productId}/images", productId)
				.exchange()
				.expectStatus().isOk()
				.expectBody(ProductImageResponse[].class)
				.returnResult()
				.getResponseBody();

		assertThat(remainingImages).hasSize(1);
		assertThat(remainingImages[0].id()).isEqualTo(imageId);

		// Assert: the physical image file still exists.
		long filesAfterFailedDeletion;

		try (Stream<Path> files = Files.list(testImageStorageDirectory)) {
			filesAfterFailedDeletion = files.count();
		}

		assertThat(filesAfterFailedDeletion).isEqualTo(filesAfterUpload);
	}

	/**
	 * Verifies that deleting a product's primary image automatically
	 * promotes another image to primary.
	 * ---
	 * <p>Creates a product and uploads two images. The first uploaded
	 * image should become primary automatically.</p>
	 * ---
	 * <p>Deletes the primary image and verifies that the remaining image
	 * becomes primary, its metadata remains intact, and the deleted
	 * image's physical file is removed from storage.</p>
	 */
	@Test
	void shouldPromoteAnotherImageWhenPrimaryImageIsDeleted() throws IOException {

		// Arrange: create a product.
		ProductRequest request = new ProductRequest(
				"Amethyst",
				new BigDecimal("25.00"),
				ProductCategory.MINERAL,
				"Purple quartz",
				true,
				"AM-DELETE-PRIMARY-001",
				new BigDecimal("100.00"),
				"10x5x3 cm"
		);

		ProductResponse createdProduct = restTestClient.post()
				.uri("/api/products")
				.body(request)
				.exchange()
				.expectStatus().isCreated()
				.expectBody(ProductResponse.class)
				.returnResult()
				.getResponseBody();

		assertThat(createdProduct).isNotNull();

		Long productId = createdProduct.id();

		// Arrange: count physical files before uploading.
		long filesBeforeUpload;

		try (Stream<Path> files = Files.list(testImageStorageDirectory)) {
			filesBeforeUpload = files.count();
		}

		// Arrange: generate the first valid PNG image.
		BufferedImage firstImage = new BufferedImage(
				100, 100, BufferedImage.TYPE_INT_RGB
		);

		ByteArrayOutputStream firstOutputStream = new ByteArrayOutputStream();
		ImageIO.write(firstImage, "png", firstOutputStream);

		byte[] firstImageBytes = firstOutputStream.toByteArray();

		// Arrange: prepare the first multipart upload request.
		ByteArrayResource firstImageResource = new ByteArrayResource(firstImageBytes) {
			@Override
			public String getFilename() {
				return "amethyst-primary.png";
			}
		};

		LinkedMultiValueMap<String, Object> firstMultipartData =
				new LinkedMultiValueMap<>();

		firstMultipartData.add("file", firstImageResource);

		// Act: upload the first image.
		restTestClient.post()
				.uri("/api/products/{productId}/images", productId)
				.contentType(MediaType.MULTIPART_FORM_DATA)
				.body(firstMultipartData)
				.exchange()
				.expectStatus().isCreated();

		// Arrange: generate the second valid PNG image.
		BufferedImage secondImage = new BufferedImage(
				100, 100, BufferedImage.TYPE_INT_RGB
		);

		ByteArrayOutputStream secondOutputStream = new ByteArrayOutputStream();
		ImageIO.write(secondImage, "png", secondOutputStream);

		byte[] secondImageBytes = secondOutputStream.toByteArray();

		// Arrange: prepare the second multipart upload request.
		ByteArrayResource secondImageResource = new ByteArrayResource(secondImageBytes) {
			@Override
			public String getFilename() {
				return "amethyst-secondary.png";
			}
		};

		LinkedMultiValueMap<String, Object> secondMultipartData =
				new LinkedMultiValueMap<>();

		secondMultipartData.add("file", secondImageResource);

		// Act: upload the second image.
		restTestClient.post()
				.uri("/api/products/{productId}/images", productId)
				.contentType(MediaType.MULTIPART_FORM_DATA)
				.body(secondMultipartData)
				.exchange()
				.expectStatus().isCreated();

		// Arrange: retrieve both uploaded images.
		ProductImageResponse[] uploadedImages = restTestClient.get()
				.uri("/api/products/{productId}/images", productId)
				.exchange()
				.expectStatus().isOk()
				.expectBody(ProductImageResponse[].class)
				.returnResult()
				.getResponseBody();

		assertThat(uploadedImages).hasSize(2);

		// Assert: the first image should be primary.
		assertThat(uploadedImages[0].originalFilename())
				.isEqualTo("amethyst-primary.png");
		assertThat(uploadedImages[0].primary()).isTrue();

		// Assert: the second image should not be primary.
		assertThat(uploadedImages[1].originalFilename())
				.isEqualTo("amethyst-secondary.png");
		assertThat(uploadedImages[1].primary()).isFalse();

		Long primaryImageId = uploadedImages[0].id();
		Long secondaryImageId = uploadedImages[1].id();

		// Assert: both physical image files should exist.
		long filesAfterUpload;

		try (Stream<Path> files = Files.list(testImageStorageDirectory)) {
			filesAfterUpload = files.count();
		}

		assertThat(filesAfterUpload).isEqualTo(filesBeforeUpload + 2);

		// Act: delete the primary image.
		restTestClient.delete()
				.uri("/api/products/{productId}/images/{imageId}",
						productId, primaryImageId)
				.exchange()
				.expectStatus().isNoContent();

		// Assert: only the second image should remain.
		ProductImageResponse[] remainingImages = restTestClient.get()
				.uri("/api/products/{productId}/images", productId)
				.exchange()
				.expectStatus().isOk()
				.expectBody(ProductImageResponse[].class)
				.returnResult()
				.getResponseBody();

		assertThat(remainingImages).hasSize(1);

		// Assert: the remaining image is the original second image.
		assertThat(remainingImages[0].id()).isEqualTo(secondaryImageId);
		assertThat(remainingImages[0].originalFilename())
				.isEqualTo("amethyst-secondary.png");

		// Assert: the remaining image has been promoted to primary.
		assertThat(remainingImages[0].primary()).isTrue();

		// Assert: the deleted image's physical file was removed.
		long filesAfterDeletion;

		try (Stream<Path> files = Files.list(testImageStorageDirectory)) {
			filesAfterDeletion = files.count();
		}

		assertThat(filesAfterDeletion).isEqualTo(filesAfterUpload - 1);
	}

	/**
	 * Verifies that a product's only image can be deleted successfully.
	 * ---
	 * <p>Creates a product, uploads a single image, and verifies that
	 * the uploaded image is automatically marked as primary.</p>
	 * ---
	 * <p>Deletes the image and verifies that the product has no remaining
	 * images, the physical image file is removed, and the product itself
	 * still exists.</p>
	 */
	@Test
	void shouldDeleteOnlyProductImage() throws IOException {

		// Arrange: create a product.
		ProductRequest request = new ProductRequest(
				"Amethyst",
				new BigDecimal("25.00"),
				ProductCategory.MINERAL,
				"Purple quartz",
				true,
				"AM-DELETE-ONLY-IMAGE-001",
				new BigDecimal("100.00"),
				"10x5x3 cm"
		);

		ProductResponse createdProduct = restTestClient.post()
				.uri("/api/products")
				.body(request)
				.exchange()
				.expectStatus().isCreated()
				.expectBody(ProductResponse.class)
				.returnResult()
				.getResponseBody();

		assertThat(createdProduct).isNotNull();

		Long productId = createdProduct.id();

		// Arrange: count physical files before uploading.
		long filesBeforeUpload;

		try (Stream<Path> files = Files.list(testImageStorageDirectory)) {
			filesBeforeUpload = files.count();
		}

		// Arrange: generate a valid PNG image.
		BufferedImage image = new BufferedImage(
				100, 100, BufferedImage.TYPE_INT_RGB
		);

		ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
		ImageIO.write(image, "png", outputStream);

		byte[] imageBytes = outputStream.toByteArray();

		// Arrange: prepare the multipart upload request.
		ByteArrayResource imageResource = new ByteArrayResource(imageBytes) {
			@Override
			public String getFilename() {
				return "amethyst-only.png";
			}
		};

		LinkedMultiValueMap<String, Object> multipartData =
				new LinkedMultiValueMap<>();

		multipartData.add("file", imageResource);

		// Act: upload the only image.
		restTestClient.post()
				.uri("/api/products/{productId}/images", productId)
				.contentType(MediaType.MULTIPART_FORM_DATA)
				.body(multipartData)
				.exchange()
				.expectStatus().isCreated();

		// Arrange: retrieve the uploaded image metadata.
		ProductImageResponse[] uploadedImages = restTestClient.get()
				.uri("/api/products/{productId}/images", productId)
				.exchange()
				.expectStatus().isOk()
				.expectBody(ProductImageResponse[].class)
				.returnResult()
				.getResponseBody();

		assertThat(uploadedImages).hasSize(1);

		Long imageId = uploadedImages[0].id();

		// Assert: the only image should automatically be primary.
		assertThat(uploadedImages[0].primary()).isTrue();
		assertThat(uploadedImages[0].originalFilename())
				.isEqualTo("amethyst-only.png");

		// Assert: the physical image file was created.
		long filesAfterUpload;

		try (Stream<Path> files = Files.list(testImageStorageDirectory)) {
			filesAfterUpload = files.count();
		}

		assertThat(filesAfterUpload).isEqualTo(filesBeforeUpload + 1);

		// Act: delete the only image.
		restTestClient.delete()
				.uri("/api/products/{productId}/images/{imageId}",
						productId, imageId)
				.exchange()
				.expectStatus().isNoContent();

		// Assert: the product should have no remaining images.
		restTestClient.get()
				.uri("/api/products/{productId}/images", productId)
				.exchange()
				.expectStatus().isOk()
				.expectBody(ProductImageResponse[].class)
				.value(images -> assertThat(images).isEmpty());

		// Assert: the product itself should still exist.
		restTestClient.get()
				.uri("/api/products/{id}", productId)
				.exchange()
				.expectStatus().isOk();

		// Assert: the physical image file should be deleted.
		long filesAfterDeletion;

		try (Stream<Path> files = Files.list(testImageStorageDirectory)) {
			filesAfterDeletion = files.count();
		}

		assertThat(filesAfterDeletion).isEqualTo(filesBeforeUpload);
	}


	/**
	 * Verifies that deleting a non-primary image does not affect
	 * the primary image of the product.
	 * ---
	 * <p>Creates a product and uploads two images. The first image
	 * should automatically become primary. After deleting the second
	 * image, the first image must remain primary and accessible.</p>
	 * ---
	 * <p>Also verifies that only the deleted image's physical file
	 * is removed from storage.</p>
	 */
	@Test
	void shouldDeleteNonPrimaryImageWithoutAffectingPrimaryImage() throws IOException {

		// Arrange: create a product.
		ProductRequest request = new ProductRequest(
				"Amethyst",
				new BigDecimal("25.00"),
				ProductCategory.MINERAL,
				"Purple quartz",
				true,
				"AM-DELETE-NON-PRIMARY-001",
				new BigDecimal("100.00"),
				"10x5x3 cm"
		);

		ProductResponse createdProduct = restTestClient.post()
				.uri("/api/products")
				.body(request)
				.exchange()
				.expectStatus().isCreated()
				.expectBody(ProductResponse.class)
				.returnResult()
				.getResponseBody();

		assertThat(createdProduct).isNotNull();

		Long productId = createdProduct.id();

		// Arrange: count physical files before uploading.
		long filesBeforeUpload;

		try (Stream<Path> files = Files.list(testImageStorageDirectory)) {
			filesBeforeUpload = files.count();
		}

		// Arrange: generate a valid PNG image.
		BufferedImage image = new BufferedImage(
				100, 100, BufferedImage.TYPE_INT_RGB
		);

		ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
		ImageIO.write(image, "png", outputStream);

		byte[] imageBytes = outputStream.toByteArray();

		// Arrange: prepare the first image upload.
		ByteArrayResource primaryImageResource = new ByteArrayResource(imageBytes) {
			@Override
			public String getFilename() {
				return "amethyst-primary.png";
			}
		};

		LinkedMultiValueMap<String, Object> primaryImageData =
				new LinkedMultiValueMap<>();

		primaryImageData.add("file", primaryImageResource);

		// Act: upload the first image.
		restTestClient.post()
				.uri("/api/products/{productId}/images", productId)
				.contentType(MediaType.MULTIPART_FORM_DATA)
				.body(primaryImageData)
				.exchange()
				.expectStatus().isCreated();

		// Arrange: prepare the second image upload.
		ByteArrayResource secondaryImageResource = new ByteArrayResource(imageBytes) {
			@Override
			public String getFilename() {
				return "amethyst-secondary.png";
			}
		};

		LinkedMultiValueMap<String, Object> secondaryImageData =
				new LinkedMultiValueMap<>();

		secondaryImageData.add("file", secondaryImageResource);

		// Act: upload the second image.
		restTestClient.post()
				.uri("/api/products/{productId}/images", productId)
				.contentType(MediaType.MULTIPART_FORM_DATA)
				.body(secondaryImageData)
				.exchange()
				.expectStatus().isCreated();

		// Arrange: retrieve both uploaded images.
		ProductImageResponse[] uploadedImages = restTestClient.get()
				.uri("/api/products/{productId}/images", productId)
				.exchange()
				.expectStatus().isOk()
				.expectBody(ProductImageResponse[].class)
				.returnResult()
				.getResponseBody();

		assertThat(uploadedImages).hasSize(2);

		Long primaryImageId = uploadedImages[0].id();
		Long secondaryImageId = uploadedImages[1].id();

		// Assert: verify the initial primary-image selection.
		assertThat(uploadedImages[0].originalFilename())
				.isEqualTo("amethyst-primary.png");
		assertThat(uploadedImages[0].primary()).isTrue();

		assertThat(uploadedImages[1].originalFilename())
				.isEqualTo("amethyst-secondary.png");
		assertThat(uploadedImages[1].primary()).isFalse();

		// Assert: both physical image files should exist.
		long filesAfterUpload;

		try (Stream<Path> files = Files.list(testImageStorageDirectory)) {
			filesAfterUpload = files.count();
		}

		assertThat(filesAfterUpload).isEqualTo(filesBeforeUpload + 2);

		// Act: delete the non-primary image.
		restTestClient.delete()
				.uri("/api/products/{productId}/images/{imageId}",
						productId, secondaryImageId)
				.exchange()
				.expectStatus().isNoContent();

		// Assert: only the original primary image should remain.
		ProductImageResponse[] remainingImages = restTestClient.get()
				.uri("/api/products/{productId}/images", productId)
				.exchange()
				.expectStatus().isOk()
				.expectBody(ProductImageResponse[].class)
				.returnResult()
				.getResponseBody();

		assertThat(remainingImages).hasSize(1);

		assertThat(remainingImages[0].id()).isEqualTo(primaryImageId);
		assertThat(remainingImages[0].originalFilename())
				.isEqualTo("amethyst-primary.png");
		assertThat(remainingImages[0].primary()).isTrue();

		// Assert: the original primary image remains accessible.
		restTestClient.get()
				.uri("/api/products/{productId}/images/{imageId}",
						productId, primaryImageId)
				.exchange()
				.expectStatus().isOk();

		// Assert: exactly one physical image file was deleted.
		long filesAfterDeletion;

		try (Stream<Path> files = Files.list(testImageStorageDirectory)) {
			filesAfterDeletion = files.count();
		}

		assertThat(filesAfterDeletion).isEqualTo(filesBeforeUpload + 1);
	}


	/**
	 * Verifies that deleting an image does not automatically normalize
	 * the display orders of the remaining images.
	 * ---
	 * <p>Creates a product and uploads three images with display orders
	 * 0, 1, and 2. After deleting the middle image, the remaining images
	 * must retain their original display orders of 0 and 2.</p>
	 * ---
	 * <p>Also verifies that only the deleted image's physical file
	 * is removed from storage.</p>
	 */
	@Test
	void shouldPreserveDisplayOrderAfterDeletingMiddleImage() throws IOException {

		// Arrange: create a product.
		ProductRequest request = new ProductRequest(
				"Amethyst",
				new BigDecimal("25.00"),
				ProductCategory.MINERAL,
				"Purple quartz",
				true,
				"AM-DISPLAY-ORDER-DELETE-001",
				new BigDecimal("100.00"),
				"10x5x3 cm"
		);

		ProductResponse createdProduct = restTestClient.post()
				.uri("/api/products")
				.body(request)
				.exchange()
				.expectStatus().isCreated()
				.expectBody(ProductResponse.class)
				.returnResult()
				.getResponseBody();

		assertThat(createdProduct).isNotNull();

		Long productId = createdProduct.id();

		// Arrange: count physical files before uploading.
		long filesBeforeUpload;

		try (Stream<Path> files = Files.list(testImageStorageDirectory)) {
			filesBeforeUpload = files.count();
		}

		// Arrange: generate a valid PNG image.
		BufferedImage image = new BufferedImage(
				100, 100, BufferedImage.TYPE_INT_RGB
		);

		ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
		ImageIO.write(image, "png", outputStream);

		byte[] imageBytes = outputStream.toByteArray();

		// Arrange: prepare the first image upload.
		ByteArrayResource firstImageResource = new ByteArrayResource(imageBytes) {
			@Override
			public String getFilename() {
				return "amethyst-front.png";
			}
		};

		LinkedMultiValueMap<String, Object> firstImageData =
				new LinkedMultiValueMap<>();

		firstImageData.add("file", firstImageResource);

		// Act: upload the first image.
		restTestClient.post()
				.uri("/api/products/{productId}/images", productId)
				.contentType(MediaType.MULTIPART_FORM_DATA)
				.body(firstImageData)
				.exchange()
				.expectStatus().isCreated();

		// Arrange: prepare the second image upload.
		ByteArrayResource secondImageResource = new ByteArrayResource(imageBytes) {
			@Override
			public String getFilename() {
				return "amethyst-side.png";
			}
		};

		LinkedMultiValueMap<String, Object> secondImageData =
				new LinkedMultiValueMap<>();

		secondImageData.add("file", secondImageResource);

		// Act: upload the second image.
		restTestClient.post()
				.uri("/api/products/{productId}/images", productId)
				.contentType(MediaType.MULTIPART_FORM_DATA)
				.body(secondImageData)
				.exchange()
				.expectStatus().isCreated();

		// Arrange: prepare the third image upload.
		ByteArrayResource thirdImageResource = new ByteArrayResource(imageBytes) {
			@Override
			public String getFilename() {
				return "amethyst-back.png";
			}
		};

		LinkedMultiValueMap<String, Object> thirdImageData =
				new LinkedMultiValueMap<>();

		thirdImageData.add("file", thirdImageResource);

		// Act: upload the third image.
		restTestClient.post()
				.uri("/api/products/{productId}/images", productId)
				.contentType(MediaType.MULTIPART_FORM_DATA)
				.body(thirdImageData)
				.exchange()
				.expectStatus().isCreated();

		// Arrange: retrieve all three uploaded images.
		ProductImageResponse[] uploadedImages = restTestClient.get()
				.uri("/api/products/{productId}/images", productId)
				.exchange()
				.expectStatus().isOk()
				.expectBody(ProductImageResponse[].class)
				.returnResult()
				.getResponseBody();

		assertThat(uploadedImages).hasSize(3);

		// Assert: verify the initial display orders.
		assertThat(uploadedImages)
				.extracting(ProductImageResponse::displayOrder)
				.containsExactlyInAnyOrder(0, 1, 2);

		// Assert: identify the middle image.
		ProductImageResponse middleImage = uploadedImages[1];

		assertThat(middleImage.originalFilename())
				.isEqualTo("amethyst-side.png");
		assertThat(middleImage.displayOrder()).isEqualTo(1);

		Long middleImageId = middleImage.id();

		// Assert: all three physical image files should exist.
		long filesAfterUpload;

		try (Stream<Path> files = Files.list(testImageStorageDirectory)) {
			filesAfterUpload = files.count();
		}

		assertThat(filesAfterUpload).isEqualTo(filesBeforeUpload + 3);

		// Act: delete the middle image.
		restTestClient.delete()
				.uri("/api/products/{productId}/images/{imageId}",
						productId, middleImageId)
				.exchange()
				.expectStatus().isNoContent();

		// Assert: retrieve the remaining images.
		ProductImageResponse[] remainingImages = restTestClient.get()
				.uri("/api/products/{productId}/images", productId)
				.exchange()
				.expectStatus().isOk()
				.expectBody(ProductImageResponse[].class)
				.returnResult()
				.getResponseBody();

		assertThat(remainingImages).hasSize(2);

		// Assert: the remaining display orders must still be 0 and 2.
		assertThat(remainingImages)
				.extracting(ProductImageResponse::displayOrder)
				.containsExactlyInAnyOrder(0, 2);

		// Assert: the first image retains its original display order.
		assertThat(remainingImages)
				.anySatisfy(remainingImage -> {
					assertThat(remainingImage.originalFilename())
							.isEqualTo("amethyst-front.png");
					assertThat(remainingImage.displayOrder()).isEqualTo(0);
				});

		// Assert: the third image retains its original display order.
		assertThat(remainingImages)
				.anySatisfy(remainingImage -> {
					assertThat(remainingImage.originalFilename())
							.isEqualTo("amethyst-back.png");
					assertThat(remainingImage.displayOrder()).isEqualTo(2);
				});

		// Assert: only one physical image file was deleted.
		long filesAfterDeletion;

		try (Stream<Path> files = Files.list(testImageStorageDirectory)) {
			filesAfterDeletion = files.count();
		}

		assertThat(filesAfterDeletion).isEqualTo(filesBeforeUpload + 2);
	}


	/**
	 * Verifies that uploading a new image after deleting an existing image
	 * assigns a display order greater than the maximum existing display order.
	 * ---
	 * <p>Creates a product and uploads three images with display orders
	 * 0, 1, and 2. After deleting the middle image, a new image is uploaded.
	 * The new image must receive display order 3 rather than reusing 1.</p>
	 * ---
	 * <p>Also verifies that the existing images retain their display orders
	 * and that physical file cleanup and storage work correctly.</p>
	 */
	@Test
	void shouldAssignNextDisplayOrderWhenUploadingAfterDeletion() throws IOException {

		// Arrange: create a product.
		ProductRequest request = new ProductRequest(
				"Amethyst",
				new BigDecimal("25.00"),
				ProductCategory.MINERAL,
				"Purple quartz",
				true,
				"AM-UPLOAD-AFTER-DELETE-001",
				new BigDecimal("100.00"),
				"10x5x3 cm"
		);

		ProductResponse createdProduct = restTestClient.post()
				.uri("/api/products")
				.body(request)
				.exchange()
				.expectStatus().isCreated()
				.expectBody(ProductResponse.class)
				.returnResult()
				.getResponseBody();

		assertThat(createdProduct).isNotNull();

		Long productId = createdProduct.id();

		// Arrange: count physical files before uploading.
		long filesBeforeUpload;

		try (Stream<Path> files = Files.list(testImageStorageDirectory)) {
			filesBeforeUpload = files.count();
		}

		// Arrange: generate a valid PNG image.
		BufferedImage image = new BufferedImage(
				100, 100, BufferedImage.TYPE_INT_RGB
		);

		ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
		ImageIO.write(image, "png", outputStream);

		byte[] imageBytes = outputStream.toByteArray();

		// Arrange: prepare the first image upload.
		ByteArrayResource firstImageResource = new ByteArrayResource(imageBytes) {
			@Override
			public String getFilename() {
				return "amethyst-0.png";
			}
		};

		LinkedMultiValueMap<String, Object> firstImageData =
				new LinkedMultiValueMap<>();

		firstImageData.add("file", firstImageResource);

		// Act: upload the first image.
		restTestClient.post()
				.uri("/api/products/{productId}/images", productId)
				.contentType(MediaType.MULTIPART_FORM_DATA)
				.body(firstImageData)
				.exchange()
				.expectStatus().isCreated();

		// Arrange: prepare the second image upload.
		ByteArrayResource secondImageResource = new ByteArrayResource(imageBytes) {
			@Override
			public String getFilename() {
				return "amethyst-1.png";
			}
		};

		LinkedMultiValueMap<String, Object> secondImageData =
				new LinkedMultiValueMap<>();

		secondImageData.add("file", secondImageResource);

		// Act: upload the second image.
		restTestClient.post()
				.uri("/api/products/{productId}/images", productId)
				.contentType(MediaType.MULTIPART_FORM_DATA)
				.body(secondImageData)
				.exchange()
				.expectStatus().isCreated();

		// Arrange: prepare the third image upload.
		ByteArrayResource thirdImageResource = new ByteArrayResource(imageBytes) {
			@Override
			public String getFilename() {
				return "amethyst-2.png";
			}
		};

		LinkedMultiValueMap<String, Object> thirdImageData =
				new LinkedMultiValueMap<>();

		thirdImageData.add("file", thirdImageResource);

		// Act: upload the third image.
		restTestClient.post()
				.uri("/api/products/{productId}/images", productId)
				.contentType(MediaType.MULTIPART_FORM_DATA)
				.body(thirdImageData)
				.exchange()
				.expectStatus().isCreated();

		// Arrange: retrieve the three uploaded images.
		ProductImageResponse[] uploadedImages = restTestClient.get()
				.uri("/api/products/{productId}/images", productId)
				.exchange()
				.expectStatus().isOk()
				.expectBody(ProductImageResponse[].class)
				.returnResult()
				.getResponseBody();

		assertThat(uploadedImages).hasSize(3);

		// Assert: verify the initial display orders.
		assertThat(uploadedImages)
				.extracting(ProductImageResponse::displayOrder)
				.containsExactlyInAnyOrder(0, 1, 2);

		// Arrange: identify the middle image.
		ProductImageResponse middleImage = uploadedImages[1];

		assertThat(middleImage.originalFilename())
				.isEqualTo("amethyst-1.png");
		assertThat(middleImage.displayOrder()).isEqualTo(1);

		Long middleImageId = middleImage.id();

		// Assert: verify that three physical files exist.
		long filesAfterInitialUpload;

		try (Stream<Path> files = Files.list(testImageStorageDirectory)) {
			filesAfterInitialUpload = files.count();
		}

		assertThat(filesAfterInitialUpload).isEqualTo(filesBeforeUpload + 3);

		// Act: delete the middle image.
		restTestClient.delete()
				.uri("/api/products/{productId}/images/{imageId}",
						productId, middleImageId)
				.exchange()
				.expectStatus().isNoContent();

		// Assert: verify that the remaining images retain orders 0 and 2.
		ProductImageResponse[] remainingImages = restTestClient.get()
				.uri("/api/products/{productId}/images", productId)
				.exchange()
				.expectStatus().isOk()
				.expectBody(ProductImageResponse[].class)
				.returnResult()
				.getResponseBody();

		assertThat(remainingImages).hasSize(2);

		assertThat(remainingImages)
				.extracting(ProductImageResponse::displayOrder)
				.containsExactlyInAnyOrder(0, 2);

		// Arrange: prepare a new image upload.
		ByteArrayResource newImageResource = new ByteArrayResource(imageBytes) {
			@Override
			public String getFilename() {
				return "amethyst-new.png";
			}
		};

		LinkedMultiValueMap<String, Object> newImageData =
				new LinkedMultiValueMap<>();

		newImageData.add("file", newImageResource);

		// Act: upload a new image after deletion.
		restTestClient.post()
				.uri("/api/products/{productId}/images", productId)
				.contentType(MediaType.MULTIPART_FORM_DATA)
				.body(newImageData)
				.exchange()
				.expectStatus().isCreated();

		// Assert: retrieve the final image collection.
		ProductImageResponse[] finalImages = restTestClient.get()
				.uri("/api/products/{productId}/images", productId)
				.exchange()
				.expectStatus().isOk()
				.expectBody(ProductImageResponse[].class)
				.returnResult()
				.getResponseBody();

		assertThat(finalImages).hasSize(3);

		// Assert: the new image must receive display order 3.
		assertThat(finalImages)
				.extracting(ProductImageResponse::displayOrder)
				.containsExactlyInAnyOrder(0, 2, 3);

		assertThat(finalImages)
				.anySatisfy(finalImage -> {
					assertThat(finalImage.originalFilename())
							.isEqualTo("amethyst-new.png");
					assertThat(finalImage.displayOrder()).isEqualTo(3);
				});

		// Assert: the original images retain their display orders.
		assertThat(finalImages)
				.anySatisfy(finalImage -> {
					assertThat(finalImage.originalFilename())
							.isEqualTo("amethyst-0.png");
					assertThat(finalImage.displayOrder()).isEqualTo(0);
				});

		assertThat(finalImages)
				.anySatisfy(finalImage -> {
					assertThat(finalImage.originalFilename())
							.isEqualTo("amethyst-2.png");
					assertThat(finalImage.displayOrder()).isEqualTo(2);
				});

		// Assert: there should be three physical image files again.
		long filesAfterFinalUpload;

		try (Stream<Path> files = Files.list(testImageStorageDirectory)) {
			filesAfterFinalUpload = files.count();
		}

		assertThat(filesAfterFinalUpload).isEqualTo(filesBeforeUpload + 3);
	}


	/**
	 * Verifies that uploading a new image does not change the existing
	 * primary image after the previous primary image has been deleted.
	 * ---
	 * <p>Creates a product and uploads two images. The first image
	 * automatically becomes primary. After deleting it, the second
	 * image must be promoted to primary.</p>
	 * ---
	 * <p>Then uploads a third image and verifies that the promoted
	 * second image remains primary while the newly uploaded image
	 * remains non-primary.</p>
	 */
	@Test
	void shouldPreservePromotedPrimaryImageWhenUploadingAnotherImage() throws IOException {

		// Arrange: create a product.
		ProductRequest request = new ProductRequest(
				"Amethyst",
				new BigDecimal("25.00"),
				ProductCategory.MINERAL,
				"Purple quartz",
				true,
				"AM-PRESERVE-PRIMARY-001",
				new BigDecimal("100.00"),
				"10x5x3 cm"
		);

		ProductResponse createdProduct = restTestClient.post()
				.uri("/api/products")
				.body(request)
				.exchange()
				.expectStatus().isCreated()
				.expectBody(ProductResponse.class)
				.returnResult()
				.getResponseBody();

		assertThat(createdProduct).isNotNull();

		Long productId = createdProduct.id();

		// Arrange: generate a valid PNG image.
		BufferedImage image = new BufferedImage(
				100, 100, BufferedImage.TYPE_INT_RGB
		);

		ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
		ImageIO.write(image, "png", outputStream);

		byte[] imageBytes = outputStream.toByteArray();

		// Arrange: prepare the first image upload.
		ByteArrayResource firstImageResource = new ByteArrayResource(imageBytes) {
			@Override
			public String getFilename() {
				return "amethyst-primary.png";
			}
		};

		LinkedMultiValueMap<String, Object> firstImageData =
				new LinkedMultiValueMap<>();

		firstImageData.add("file", firstImageResource);

		// Act: upload the first image.
		restTestClient.post()
				.uri("/api/products/{productId}/images", productId)
				.contentType(MediaType.MULTIPART_FORM_DATA)
				.body(firstImageData)
				.exchange()
				.expectStatus().isCreated();

		// Arrange: prepare the second image upload.
		ByteArrayResource secondImageResource = new ByteArrayResource(imageBytes) {
			@Override
			public String getFilename() {
				return "amethyst-secondary.png";
			}
		};

		LinkedMultiValueMap<String, Object> secondImageData =
				new LinkedMultiValueMap<>();

		secondImageData.add("file", secondImageResource);

		// Act: upload the second image.
		restTestClient.post()
				.uri("/api/products/{productId}/images", productId)
				.contentType(MediaType.MULTIPART_FORM_DATA)
				.body(secondImageData)
				.exchange()
				.expectStatus().isCreated();

		// Arrange: retrieve both uploaded images.
		ProductImageResponse[] uploadedImages = restTestClient.get()
				.uri("/api/products/{productId}/images", productId)
				.exchange()
				.expectStatus().isOk()
				.expectBody(ProductImageResponse[].class)
				.returnResult()
				.getResponseBody();

		assertThat(uploadedImages).hasSize(2);

		Long originalPrimaryImageId = uploadedImages[0].id();
		Long secondaryImageId = uploadedImages[1].id();

		// Assert: verify the initial primary-image selection.
		assertThat(uploadedImages[0].originalFilename())
				.isEqualTo("amethyst-primary.png");
		assertThat(uploadedImages[0].primary()).isTrue();

		assertThat(uploadedImages[1].originalFilename())
				.isEqualTo("amethyst-secondary.png");
		assertThat(uploadedImages[1].primary()).isFalse();

		// Act: delete the original primary image.
		restTestClient.delete()
				.uri("/api/products/{productId}/images/{imageId}",
						productId, originalPrimaryImageId)
				.exchange()
				.expectStatus().isNoContent();

		// Assert: verify that the second image has been promoted.
		ProductImageResponse[] imagesAfterDeletion = restTestClient.get()
				.uri("/api/products/{productId}/images", productId)
				.exchange()
				.expectStatus().isOk()
				.expectBody(ProductImageResponse[].class)
				.returnResult()
				.getResponseBody();

		assertThat(imagesAfterDeletion).hasSize(1);

		assertThat(imagesAfterDeletion[0].id()).isEqualTo(secondaryImageId);
		assertThat(imagesAfterDeletion[0].originalFilename())
				.isEqualTo("amethyst-secondary.png");
		assertThat(imagesAfterDeletion[0].primary()).isTrue();

		// Arrange: prepare a third image upload.
		ByteArrayResource thirdImageResource = new ByteArrayResource(imageBytes) {
			@Override
			public String getFilename() {
				return "amethyst-third.png";
			}
		};

		LinkedMultiValueMap<String, Object> thirdImageData =
				new LinkedMultiValueMap<>();

		thirdImageData.add("file", thirdImageResource);

		// Act: upload the third image.
		restTestClient.post()
				.uri("/api/products/{productId}/images", productId)
				.contentType(MediaType.MULTIPART_FORM_DATA)
				.body(thirdImageData)
				.exchange()
				.expectStatus().isCreated();

		// Assert: retrieve the final image collection.
		ProductImageResponse[] finalImages = restTestClient.get()
				.uri("/api/products/{productId}/images", productId)
				.exchange()
				.expectStatus().isOk()
				.expectBody(ProductImageResponse[].class)
				.returnResult()
				.getResponseBody();

		assertThat(finalImages).hasSize(2);

		// Assert: the promoted image must remain primary.
		assertThat(finalImages)
				.anySatisfy(finalImage -> {
					assertThat(finalImage.id()).isEqualTo(secondaryImageId);
					assertThat(finalImage.originalFilename())
							.isEqualTo("amethyst-secondary.png");
					assertThat(finalImage.primary()).isTrue();
				});

		// Assert: the newly uploaded image must not become primary.
		assertThat(finalImages)
				.anySatisfy(finalImage -> {
					assertThat(finalImage.originalFilename())
							.isEqualTo("amethyst-third.png");
					assertThat(finalImage.primary()).isFalse();
				});

		// Assert: exactly two images remain, with only one primary image.
		assertThat(finalImages)
				.filteredOn(ProductImageResponse::primary)
				.hasSize(1);
	}


	/**
	 * Verifies that a product with at least one image always has
	 * exactly one primary image.
	 * ---
	 * <p>Uploads three images and verifies that exactly one is primary.
	 * Then repeatedly deletes the current primary image and verifies
	 * that another image is promoted each time.</p>
	 * ---
	 * <p>At the end, one image should remain and it must be primary.</p>
	 */
	@Test
	void shouldMaintainExactlyOnePrimaryImageAfterRepeatedDeletions() throws IOException {

		// Arrange: create a product.
		ProductRequest request = new ProductRequest(
				"Amethyst",
				new BigDecimal("25.00"),
				ProductCategory.MINERAL,
				"Purple quartz",
				true,
				"AM-EXACTLY-ONE-PRIMARY-001",
				new BigDecimal("100.00"),
				"10x5x3 cm"
		);

		ProductResponse createdProduct = restTestClient.post()
				.uri("/api/products")
				.body(request)
				.exchange()
				.expectStatus().isCreated()
				.expectBody(ProductResponse.class)
				.returnResult()
				.getResponseBody();

		assertThat(createdProduct).isNotNull();

		Long productId = createdProduct.id();

		// Arrange: generate a valid PNG image.
		BufferedImage image = new BufferedImage(
				100, 100, BufferedImage.TYPE_INT_RGB
		);

		ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
		ImageIO.write(image, "png", outputStream);

		byte[] imageBytes = outputStream.toByteArray();

		// Arrange: prepare the first image upload.
		ByteArrayResource firstImageResource = new ByteArrayResource(imageBytes) {
			@Override
			public String getFilename() {
				return "amethyst-first.png";
			}
		};

		LinkedMultiValueMap<String, Object> firstImageData =
				new LinkedMultiValueMap<>();

		firstImageData.add("file", firstImageResource);

		// Act: upload the first image.
		restTestClient.post()
				.uri("/api/products/{productId}/images", productId)
				.contentType(MediaType.MULTIPART_FORM_DATA)
				.body(firstImageData)
				.exchange()
				.expectStatus().isCreated();

		// Arrange: prepare the second image upload.
		ByteArrayResource secondImageResource = new ByteArrayResource(imageBytes) {
			@Override
			public String getFilename() {
				return "amethyst-second.png";
			}
		};

		LinkedMultiValueMap<String, Object> secondImageData =
				new LinkedMultiValueMap<>();

		secondImageData.add("file", secondImageResource);

		// Act: upload the second image.
		restTestClient.post()
				.uri("/api/products/{productId}/images", productId)
				.contentType(MediaType.MULTIPART_FORM_DATA)
				.body(secondImageData)
				.exchange()
				.expectStatus().isCreated();

		// Arrange: prepare the third image upload.
		ByteArrayResource thirdImageResource = new ByteArrayResource(imageBytes) {
			@Override
			public String getFilename() {
				return "amethyst-third.png";
			}
		};

		LinkedMultiValueMap<String, Object> thirdImageData =
				new LinkedMultiValueMap<>();

		thirdImageData.add("file", thirdImageResource);

		// Act: upload the third image.
		restTestClient.post()
				.uri("/api/products/{productId}/images", productId)
				.contentType(MediaType.MULTIPART_FORM_DATA)
				.body(thirdImageData)
				.exchange()
				.expectStatus().isCreated();

		// Assert: retrieve all three images.
		ProductImageResponse[] uploadedImages = restTestClient.get()
				.uri("/api/products/{productId}/images", productId)
				.exchange()
				.expectStatus().isOk()
				.expectBody(ProductImageResponse[].class)
				.returnResult()
				.getResponseBody();

		assertThat(uploadedImages).hasSize(3);

		// Assert: exactly one image must be primary.
		assertThat(uploadedImages)
				.filteredOn(ProductImageResponse::primary)
				.hasSize(1);

		// Arrange: identify the original primary image.
		ProductImageResponse originalPrimaryImage = uploadedImages[0];

		assertThat(originalPrimaryImage.primary()).isTrue();

		Long originalPrimaryImageId = originalPrimaryImage.id();

		// Act: delete the original primary image.
		restTestClient.delete()
				.uri("/api/products/{productId}/images/{imageId}",
						productId, originalPrimaryImageId)
				.exchange()
				.expectStatus().isNoContent();

		// Assert: retrieve the remaining images.
		ProductImageResponse[] imagesAfterFirstDeletion = restTestClient.get()
				.uri("/api/products/{productId}/images", productId)
				.exchange()
				.expectStatus().isOk()
				.expectBody(ProductImageResponse[].class)
				.returnResult()
				.getResponseBody();

		assertThat(imagesAfterFirstDeletion).hasSize(2);

		// Assert: exactly one remaining image must be primary.
		assertThat(imagesAfterFirstDeletion)
				.filteredOn(ProductImageResponse::primary)
				.hasSize(1);

		// Arrange: identify the newly promoted primary image.
		ProductImageResponse promotedImage = imagesAfterFirstDeletion[0].primary()
				? imagesAfterFirstDeletion[0]
				: imagesAfterFirstDeletion[1];

		Long promotedImageId = promotedImage.id();

		// Assert: the promoted image must not be the deleted image.
		assertThat(promotedImageId).isNotEqualTo(originalPrimaryImageId);

		// Act: delete the newly promoted primary image.
		restTestClient.delete()
				.uri("/api/products/{productId}/images/{imageId}",
						productId, promotedImageId)
				.exchange()
				.expectStatus().isNoContent();

		// Assert: retrieve the final remaining image.
		ProductImageResponse[] finalImages = restTestClient.get()
				.uri("/api/products/{productId}/images", productId)
				.exchange()
				.expectStatus().isOk()
				.expectBody(ProductImageResponse[].class)
				.returnResult()
				.getResponseBody();

		assertThat(finalImages).hasSize(1);

		// Assert: the final remaining image must be primary.
		assertThat(finalImages[0].primary()).isTrue();

		// Assert: exactly one primary image must remain.
		assertThat(finalImages)
				.filteredOn(ProductImageResponse::primary)
				.hasSize(1);
	}



	/**
	 * Verifies that uploading an empty image file is rejected.
	 * ---
	 * The application should return 400 Bad Request and must not create
	 * either an image metadata record or a physical file.
	 */
	@Test
	void shouldRejectEmptyImageFile() throws IOException {

		// Arrange: create a product
		ProductRequest request = new ProductRequest(
				"Amethyst",
				new BigDecimal("25.00"),
				ProductCategory.MINERAL,
				"Purple quartz",
				true,
				"AMETHYST-EMPTY-TEST",
				new BigDecimal("10.00"),
				"2x3x4 cm"
		);

		ProductResponse product = restTestClient.post()
				.uri("/api/products")
				.contentType(MediaType.APPLICATION_JSON)
				.body(request)
				.exchange()
				.expectStatus().isCreated()
				.expectBody(ProductResponse.class)
				.returnResult()
				.getResponseBody();

		assertThat(product).isNotNull();

		long productId = product.id();

		// Record the number of physical files before the upload
		long filesBeforeUpload;

		try (Stream<Path> files = Files.list(testImageStorageDirectory)) {
			filesBeforeUpload = files.count();
		}

		// Create an empty multipart file
		ByteArrayResource emptyFile = new ByteArrayResource(new byte[0]) {
			@Override
			public String getFilename() {
				return "empty.png";
			}
		};

		LinkedMultiValueMap<String, Object> multipartBody =
				new LinkedMultiValueMap<>();

		multipartBody.add("file", emptyFile);

		// Act & Assert: the upload should be rejected
		restTestClient.post()
				.uri("/api/products/{productId}/images", productId)
				.contentType(MediaType.MULTIPART_FORM_DATA)
				.body(multipartBody)
				.exchange()
				.expectStatus().isBadRequest();

		// Assert: no image metadata should have been created
		restTestClient.get()
				.uri("/api/products/{productId}/images", productId)
				.exchange()
				.expectStatus().isOk()
				.expectBody()
				.json("[]");

		// Assert: no physical file should have been created
		try (Stream<Path> files = Files.list(testImageStorageDirectory)) {
			assertThat(files.count()).isEqualTo(filesBeforeUpload);
		}
	}


	/**
	 * Verifies that uploading a file with an unsupported content type is rejected.
	 * ---
	 * The application should return 400 Bad Request and must not create
	 * either an image metadata record or a physical file.
	 */
	@Test
	void shouldRejectUnsupportedImageFormat() throws IOException {

		// Arrange: create a product
		ProductRequest request = new ProductRequest(
				"Amethyst",
				new BigDecimal("25.00"),
				ProductCategory.MINERAL,
				"Purple quartz",
				true,
				"AMETHYST-UNSUPPORTED-TEST",
				new BigDecimal("10.00"),
				"2x3x4 cm"
		);

		ProductResponse product = restTestClient.post()
				.uri("/api/products")
				.contentType(MediaType.APPLICATION_JSON)
				.body(request)
				.exchange()
				.expectStatus().isCreated()
				.expectBody(ProductResponse.class)
				.returnResult()
				.getResponseBody();

		assertThat(product).isNotNull();

		long productId = product.id();

		// Record the number of physical files before the upload
		long filesBeforeUpload;

		try (Stream<Path> files = Files.list(testImageStorageDirectory)) {
			filesBeforeUpload = files.count();
		}

		// Create a text file with an unsupported content type
		ByteArrayResource unsupportedFile = new ByteArrayResource(
				"This is not an image.".getBytes(java.nio.charset.StandardCharsets.UTF_8)
		) {
			@Override
			public String getFilename() {
				return "document.txt";
			}
		};

		LinkedMultiValueMap<String, Object> multipartBody =
				new LinkedMultiValueMap<>();

		multipartBody.add("file", unsupportedFile);

		// Act & Assert: the upload should be rejected
		restTestClient.post()
				.uri("/api/products/{productId}/images", productId)
				.contentType(MediaType.MULTIPART_FORM_DATA)
				.body(multipartBody)
				.exchange()
				.expectStatus().isBadRequest();

		// Assert: no image metadata should have been created
		restTestClient.get()
				.uri("/api/products/{productId}/images", productId)
				.exchange()
				.expectStatus().isOk()
				.expectBody()
				.json("[]");

		// Assert: no physical file should have been created
		try (Stream<Path> files = Files.list(testImageStorageDirectory)) {
			assertThat(files.count()).isEqualTo(filesBeforeUpload);
		}
	}

	/**
	 * Verifies that uploading a corrupted image file is rejected.
	 * ---
	 * The file has a valid PNG signature and IHDR header, but is missing
	 * its image data. The application should return 400 Bad Request and
	 * must not create either an image metadata record or a physical file.
	 */
	@Test
	void shouldRejectCorruptedImageFile() throws IOException {

		// Arrange: create a product
		ProductRequest request = new ProductRequest(
				"Amethyst",
				new BigDecimal("25.00"),
				ProductCategory.MINERAL,
				"Purple quartz",
				true,
				"AMETHYST-CORRUPTED-TEST",
				new BigDecimal("10.00"),
				"2x3x4 cm"
		);

		ProductResponse product = restTestClient.post()
				.uri("/api/products")
				.contentType(MediaType.APPLICATION_JSON)
				.body(request)
				.exchange()
				.expectStatus().isCreated()
				.expectBody(ProductResponse.class)
				.returnResult()
				.getResponseBody();

		assertThat(product).isNotNull();

		long productId = product.id();

		// Record the number of physical files before the upload
		long filesBeforeUpload;

		try (Stream<Path> files = Files.list(testImageStorageDirectory)) {
			filesBeforeUpload = files.count();
		}

		// Create a corrupted PNG:
		// It contains a valid PNG signature and IHDR chunk,
		// but no image data (IDAT) or image-ending chunk (IEND).
		byte[] corruptedPng = java.util.Base64.getDecoder().decode(
				"iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAIAAACQd1Pe"
		);

		ByteArrayResource corruptedFile =
				new ByteArrayResource(corruptedPng) {
					@Override
					public String getFilename() {
						return "corrupted.png";
					}
				};

		LinkedMultiValueMap<String, Object> multipartBody =
				new LinkedMultiValueMap<>();

		multipartBody.add("file", corruptedFile);

		// Act & Assert: the upload should be rejected
		restTestClient.post()
				.uri("/api/products/{productId}/images", productId)
				.contentType(MediaType.MULTIPART_FORM_DATA)
				.body(multipartBody)
				.exchange()
				.expectStatus().isBadRequest();

		// Assert: no image metadata should have been created
		restTestClient.get()
				.uri("/api/products/{productId}/images", productId)
				.exchange()
				.expectStatus().isOk()
				.expectBody()
				.json("[]");

		// Assert: no physical file should have been created
		try (Stream<Path> files = Files.list(testImageStorageDirectory)) {
			assertThat(files.count()).isEqualTo(filesBeforeUpload);
		}
	}

	/**
	 * Verifies that uploading a valid PNG image with an unsupported
	 * file extension is rejected.
	 * ---
	 * The application should return 400 Bad Request and must not create
	 * either an image metadata record or a physical file.
	 */
	@Test
	void shouldRejectUnsupportedImageExtension() throws IOException {

		// Arrange: create a product
		ProductRequest request = new ProductRequest(
				"Amethyst",
				new BigDecimal("25.00"),
				ProductCategory.MINERAL,
				"Purple quartz",
				true,
				"AMETHYST-UNSUPPORTED-EXTENSION-TEST",
				new BigDecimal("10.00"),
				"2x3x4 cm"
		);

		ProductResponse product = restTestClient.post()
				.uri("/api/products")
				.contentType(MediaType.APPLICATION_JSON)
				.body(request)
				.exchange()
				.expectStatus().isCreated()
				.expectBody(ProductResponse.class)
				.returnResult()
				.getResponseBody();

		assertThat(product).isNotNull();

		long productId = product.id();

		// Arrange: generate a valid PNG image
		BufferedImage image = new BufferedImage(
				100,
				100,
				BufferedImage.TYPE_INT_RGB
		);

		ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
		ImageIO.write(image, "png", outputStream);

		byte[] imageBytes = outputStream.toByteArray();

		// Deliberately use an unsupported extension
		ByteArrayResource imageResource = new ByteArrayResource(imageBytes) {
			@Override
			public String getFilename() {
				return "image.gif";
			}
		};

		// Arrange: prepare multipart data
		LinkedMultiValueMap<String, Object> multipartData =
				new LinkedMultiValueMap<>();

		multipartData.add("file", imageResource);

		// Record the number of physical files before uploading
		long filesBefore;

		try (Stream<Path> files = Files.list(testImageStorageDirectory)) {
			filesBefore = files
					.filter(Files::isRegularFile)
					.count();
		}

		// Act & Assert: the upload should be rejected
		restTestClient.post()
				.uri("/api/products/{productId}/images", productId)
				.contentType(MediaType.MULTIPART_FORM_DATA)
				.body(multipartData)
				.exchange()
				.expectStatus().isBadRequest();

		// Assert: no image metadata should have been created
		restTestClient.get()
				.uri("/api/products/{productId}/images", productId)
				.exchange()
				.expectStatus().isOk()
				.expectBody()
				.json("[]");

		// Assert: no physical file should have been created
		try (Stream<Path> files = Files.list(testImageStorageDirectory)) {
			long filesAfter = files
					.filter(Files::isRegularFile)
					.count();

			assertThat(filesAfter).isEqualTo(filesBefore);
		}
	}

	/**
	 * Verifies that uploading a valid PNG image with a JPEG extension is rejected.
	 * ---
	 * The application should return 400 Bad Request and must not create
	 * either an image metadata record or a physical file.
	 */
	@Test
	void shouldRejectImageWhenExtensionDoesNotMatchContentType() throws IOException {

		// Arrange: create a product
		ProductRequest request = new ProductRequest(
				"Amethyst",
				new BigDecimal("25.00"),
				ProductCategory.MINERAL,
				"Purple quartz",
				true,
				"AMETHYST-MISMATCHED-EXTENSION-TEST",
				new BigDecimal("10.00"),
				"2x3x4 cm"
		);

		ProductResponse product = restTestClient.post()
				.uri("/api/products")
				.contentType(MediaType.APPLICATION_JSON)
				.body(request)
				.exchange()
				.expectStatus().isCreated()
				.expectBody(ProductResponse.class)
				.returnResult()
				.getResponseBody();

		assertThat(product).isNotNull();

		long productId = product.id();

		// Arrange: generate a valid PNG image
		BufferedImage image = new BufferedImage(
				100,
				100,
				BufferedImage.TYPE_INT_RGB
		);

		ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
		ImageIO.write(image, "png", outputStream);

		byte[] imageBytes = outputStream.toByteArray();

		// Deliberately give the PNG image a JPEG extension
		ByteArrayResource imageResource = new ByteArrayResource(imageBytes) {
			@Override
			public String getFilename() {
				return "image.jpg";
			}
		};

		// Arrange: prepare multipart data
		LinkedMultiValueMap<String, Object> multipartData =
				new LinkedMultiValueMap<>();

		multipartData.add("file", imageResource);

		// Record the number of physical files before uploading
		long filesBefore;

		try (Stream<Path> files = Files.list(testImageStorageDirectory)) {
			filesBefore = files
					.filter(Files::isRegularFile)
					.count();
		}

		// Act & Assert: the upload should be rejected
		restTestClient.post()
				.uri("/api/products/{productId}/images", productId)
				.contentType(MediaType.MULTIPART_FORM_DATA)
				.body(multipartData)
				.exchange()
				.expectStatus().isBadRequest();

		// Assert: no image metadata should have been created
		restTestClient.get()
				.uri("/api/products/{productId}/images", productId)
				.exchange()
				.expectStatus().isOk()
				.expectBody()
				.json("[]");

		// Assert: no physical file should have been created
		try (Stream<Path> files = Files.list(testImageStorageDirectory)) {
			long filesAfter = files
					.filter(Files::isRegularFile)
					.count();

			assertThat(filesAfter).isEqualTo(filesBefore);
		}
	}

	/**
	 * Verifies that the metadata of an uploaded product image can be updated.
	 * ---
	 * The test uploads two images and verifies that the first image is initially
	 * the primary image. It then updates the second image's display order and
	 * makes it the new primary image.
	 * ---
	 * The application should return 200 OK and correctly update the image
	 * metadata. The previous primary image should no longer be primary,
	 * and exactly one image should remain primary.
	 */
	@Test
	void shouldUpdateProductImageMetadata() throws IOException {

		// Arrange: create a product.
		ProductRequest request = new ProductRequest(
				"Amethyst",
				new BigDecimal("25.00"),
				ProductCategory.MINERAL,
				"Purple quartz",
				true,
				"AM-IMAGE-PATCH-001",
				new BigDecimal("10.00"),
				"2x3x4 cm"
		);

		ProductResponse product = restTestClient.post()
				.uri("/api/products")
				.body(request)
				.exchange()
				.expectStatus().isCreated()
				.expectBody(ProductResponse.class)
				.returnResult()
				.getResponseBody();

		assertThat(product).isNotNull();

		Long productId = product.id();

		// Arrange: generate a valid PNG image.
		BufferedImage image = new BufferedImage(
				100, 100, BufferedImage.TYPE_INT_RGB
		);

		ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
		ImageIO.write(image, "png", outputStream);

		byte[] imageBytes = outputStream.toByteArray();

		// Arrange: upload the first image.
		ByteArrayResource firstImageResource = new ByteArrayResource(imageBytes) {
			@Override
			public String getFilename() {
				return "amethyst-first.png";
			}
		};

		LinkedMultiValueMap<String, Object> firstImageData =
				new LinkedMultiValueMap<>();

		firstImageData.add("file", firstImageResource);

		restTestClient.post()
				.uri("/api/products/{productId}/images", productId)
				.contentType(MediaType.MULTIPART_FORM_DATA)
				.body(firstImageData)
				.exchange()
				.expectStatus().isCreated();

		// Arrange: upload the second image.
		ByteArrayResource secondImageResource = new ByteArrayResource(imageBytes) {
			@Override
			public String getFilename() {
				return "amethyst-second.png";
			}
		};

		LinkedMultiValueMap<String, Object> secondImageData =
				new LinkedMultiValueMap<>();

		secondImageData.add("file", secondImageResource);

		restTestClient.post()
				.uri("/api/products/{productId}/images", productId)
				.contentType(MediaType.MULTIPART_FORM_DATA)
				.body(secondImageData)
				.exchange()
				.expectStatus().isCreated();

		// Arrange: retrieve both uploaded images.
		ProductImageResponse[] uploadedImages = restTestClient.get()
				.uri("/api/products/{productId}/images", productId)
				.exchange()
				.expectStatus().isOk()
				.expectBody(ProductImageResponse[].class)
				.returnResult()
				.getResponseBody();

		assertThat(uploadedImages).hasSize(2);

		ProductImageResponse firstImage = uploadedImages[0];
		ProductImageResponse secondImage = uploadedImages[1];

		assertThat(firstImage.primary()).isTrue();
		assertThat(secondImage.primary()).isFalse();

		Long secondImageId = secondImage.id();

		// Arrange: prepare the metadata update.
		ProductImageUpdateRequest updateRequest =
				new ProductImageUpdateRequest(5, true);

		// Act: update the second image's metadata.
		ProductImageResponse updatedImage = restTestClient.patch()
				.uri("/api/products/{productId}/images/{imageId}",
						productId, secondImageId)
				.body(updateRequest)
				.exchange()
				.expectStatus().isOk()
				.expectBody(ProductImageResponse.class)
				.returnResult()
				.getResponseBody();

		// Assert: the requested image was updated.
		assertThat(updatedImage).isNotNull();
		assertThat(updatedImage.id()).isEqualTo(secondImageId);
		assertThat(updatedImage.originalFilename())
				.isEqualTo("amethyst-second.png");
		assertThat(updatedImage.displayOrder()).isEqualTo(5);
		assertThat(updatedImage.primary()).isTrue();

		// Assert: retrieve the final image collection.
		ProductImageResponse[] finalImages = restTestClient.get()
				.uri("/api/products/{productId}/images", productId)
				.exchange()
				.expectStatus().isOk()
				.expectBody(ProductImageResponse[].class)
				.returnResult()
				.getResponseBody();

		assertThat(finalImages).hasSize(2);

		// Assert: the second image is now primary.
		assertThat(finalImages)
				.anySatisfy(finalImage -> {
					assertThat(finalImage.id()).isEqualTo(secondImageId);
					assertThat(finalImage.primary()).isTrue();
					assertThat(finalImage.displayOrder()).isEqualTo(5);
				});

		// Assert: the previous primary image is no longer primary.
		assertThat(finalImages)
				.anySatisfy(finalImage -> {
					assertThat(finalImage.id()).isEqualTo(firstImage.id());
					assertThat(finalImage.primary()).isFalse();
					assertThat(finalImage.displayOrder()).isEqualTo(0);
				});

		// Assert: exactly one image is primary.
		assertThat(finalImages)
				.filteredOn(ProductImageResponse::primary)
				.hasSize(1);
	}


	/**
	 * Verifies that deleting a product also deletes its associated image metadata
	 * and physical image files.
	 * ---
	 * The test creates a product and uploads two images associated with it.
	 * It then deletes the product and verifies that the product and its image
	 * metadata are removed from the database.
	 * ---
	 * The application should return 204 No Content for the deletion request,
	 * and the physical image files should also be deleted from storage
	 * after the database transaction commits.
	 */
	@Test
	void shouldDeleteProductAndItsAssociatedImages() throws IOException {

		// Arrange: create a product.
		ProductRequest request = new ProductRequest(
				"Amethyst",
				new BigDecimal("120.00"),
				ProductCategory.GEMSTONE,
				"Purple quartz",
				true,
				"AM-DELETE-001",
				new BigDecimal("25.000"),
				"5x3x2 cm"
		);

		ProductResponse product = restTestClient.post()
				.uri("/api/products")
				.body(request)
				.exchange()
				.expectStatus().isCreated()
				.expectBody(ProductResponse.class)
				.returnResult()
				.getResponseBody();

		assertThat(product).isNotNull();

		Long productId = product.id();

		// Record existing files so this test only checks its own uploads.
		Set<Path> filesBeforeUpload = findStoredFiles();

		// Generate a valid PNG image.
		byte[] imageBytes = createTestImage();

		// Upload two images for this product.
		for (int i = 1; i <= 2; i++) {

			String filename = "amethyst-" + i + ".png";

			ByteArrayResource imageResource = new ByteArrayResource(imageBytes) {
				@Override
				public String getFilename() {
					return filename;
				}
			};

			LinkedMultiValueMap<String, Object> multipartData =
					new LinkedMultiValueMap<>();

			multipartData.add("file", imageResource);

			restTestClient.post()
					.uri("/api/products/" + productId + "/images")
					.body(multipartData)
					.exchange()
					.expectStatus().isCreated();
		}

		// Identify the files uploaded by this test.
		Set<Path> filesAfterUpload = findStoredFiles();

		Set<Path> uploadedFiles = filesAfterUpload.stream()
				.filter(path -> !filesBeforeUpload.contains(path))
				.collect(Collectors.toSet());

		assertThat(uploadedFiles).hasSize(2);

		// Act: delete the product.
		restTestClient.delete()
				.uri("/api/products/" + productId)
				.exchange()
				.expectStatus().isNoContent();

		// Assert: the product no longer exists.
		restTestClient.get()
				.uri("/api/products/" + productId)
				.exchange()
				.expectStatus().isNotFound();

		// Assert: image metadata has been deleted from PostgreSQL.
		Integer remainingImages = jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM product_images WHERE product_id = ?",
				Integer.class,
				productId
		);

		assertThat(remainingImages).isZero();

		// Assert: the physical image files have been deleted.
		for (Path uploadedFile : uploadedFiles) {
			assertThat(Files.exists(uploadedFile)).isFalse();
		}
	}


	/**
	 * Verifies that the physical image file is deleted when the database
	 * transaction responsible for saving its metadata is rolled back.
	 * ---
	 * The test creates a product, starts a database transaction, and
	 * uploads a valid image through ProductImageService.
	 * ---
	 * The transaction is then deliberately marked for rollback.
	 * ---
	 * The application should remove the image metadata from the database
	 * and delete the physical image file after the rollback.
	 */
	@Test
	void shouldDeleteUploadedImageFileWhenDatabaseTransactionRollsBack()
			throws IOException {

		// Arrange: create a product.
		ProductRequest request = new ProductRequest(
				"Amethyst",
				new BigDecimal("120.00"),
				ProductCategory.GEMSTONE,
				"Purple quartz",
				true,
				"AM-ROLLBACK-001",
				new BigDecimal("25.50"),
				"3x2x1 cm"
		);

		ProductResponse createdProduct = restTestClient.post()
				.uri("/api/products")
				.body(request)
				.exchange()
				.expectStatus().isCreated()
				.expectBody(ProductResponse.class)
				.returnResult()
				.getResponseBody();

		assertThat(createdProduct).isNotNull();

		Long productId = createdProduct.id();

		// Arrange: prepare a valid image.
		MockMultipartFile imageFile = new MockMultipartFile(
				"file",
				"rollback-test.png",
				"image/png",
				createTestImage()
		);

		// Record the files that already exist before uploading.
		Set<Path> filesBeforeUpload = findStoredFiles();

		// This reference will hold the new physical file paths.
		AtomicReference<Set<Path>> uploadedFiles =
				new AtomicReference<>(Set.of());

		// Create a programmatically controlled database transaction.
		TransactionTemplate transactionTemplate =
				new TransactionTemplate(transactionManager);

		// Act: upload the image inside the transaction.
		transactionTemplate.executeWithoutResult(status -> {

			try {
				productImageService.uploadImage(productId, imageFile);

				// Find the physical file created by this upload.
				Set<Path> filesAfterUpload = findStoredFiles();

				Set<Path> newFiles = filesAfterUpload.stream()
						.filter(path -> !filesBeforeUpload.contains(path))
						.collect(Collectors.toSet());

				uploadedFiles.set(newFiles);

			} catch (IOException exception) {
				throw new UncheckedIOException(exception);
			}

			// Deliberately roll back this transaction.
			status.setRollbackOnly();
		});

		// Assert: exactly one physical file was created before rollback.
		assertThat(uploadedFiles.get()).hasSize(1);

		// Assert: image metadata was not saved in the database.
		Integer remainingImages = jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM product_images WHERE product_id = ?",
				Integer.class,
				productId
		);

		assertThat(remainingImages).isZero();

		// Assert: the physical image file was deleted after rollback.
		for (Path uploadedFile : uploadedFiles.get()) {
			assertThat(Files.exists(uploadedFile)).isFalse();
		}
	}


	/**
	 * Verifies that retrieving a nonexistent product returns HTTP 404 Not Found.
	 * ---
	 * Sends a GET request using a product ID that does not exist
	 * in the database.
	 * ---
	 * The application should return HTTP 404 Not Found instead
	 * of returning a successful response or an unexpected server error.
	 */
	@Test
	void shouldReturnNotFoundWhenRetrievingNonexistentProduct() {

		// Arrange: use a product ID that does not exist.
		Long nonexistentProductId = 999999L;

		// Act & Assert: request the nonexistent product.
		restTestClient.get()
				.uri("/api/products/{id}", nonexistentProductId)
				.exchange()
				.expectStatus().isNotFound();
	}


	/**
	 * Verifies that deleting a nonexistent product returns HTTP 404 Not Found.
	 * ---
	 * Sends a DELETE request using a product ID that does not exist
	 * in the database.
	 * ---
	 * The application should return HTTP 404 Not Found instead
	 * of returning HTTP 204 No Content or an unexpected server error.
	 */
	@Test
	void shouldReturnNotFoundWhenDeletingNonexistentProduct() {

		// Arrange: use a product ID that does not exist.
		Long nonexistentProductId = 999999L;

		// Act & Assert: attempt to delete the nonexistent product.
		restTestClient.delete()
				.uri("/api/products/{id}", nonexistentProductId)
				.exchange()
				.expectStatus().isNotFound();
	}

	/**
	 * Verifies that uploading an image for a nonexistent product
	 * returns HTTP 404 Not Found.
	 * ---
	 * Sends a valid PNG image using a multipart/form-data request
	 * to a product ID that does not exist in the database.
	 * ---
	 * The application should return HTTP 404 Not Found.
	 * No image metadata should be persisted, and no physical
	 * image file should be created in the storage directory.
	 */
	@Test
	void shouldReturnNotFoundWhenUploadingImageForNonexistentProduct()
			throws IOException {

		// Arrange: use a product ID that does not exist.
		Long nonexistentProductId = 999999L;

		// Arrange: generate a valid PNG image.
		byte[] imageBytes = createTestImage();

		ByteArrayResource imageResource = new ByteArrayResource(imageBytes) {
			@Override
			public String getFilename() {
				return "nonexistent-product.png";
			}
		};

		// Arrange: prepare multipart data.
		LinkedMultiValueMap<String, Object> multipartData =
				new LinkedMultiValueMap<>();

		multipartData.add("file", imageResource);

		// Arrange: record the existing database and storage state.
		long imagesBefore = jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM product_images",
				Long.class
		);

		Set<Path> filesBefore = findStoredFiles();

		// Act & Assert: attempt to upload the image.
		restTestClient.post()
				.uri(
						"/api/products/{productId}/images",
						nonexistentProductId
				)
				.contentType(MediaType.MULTIPART_FORM_DATA)
				.body(multipartData)
				.exchange()
				.expectStatus().isNotFound();

		// Assert: no image metadata should have been inserted.
		long imagesAfter = jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM product_images",
				Long.class
		);

		assertThat(imagesAfter).isEqualTo(imagesBefore);

		// Assert: no physical image file should have been created.
		assertThat(findStoredFiles()).isEqualTo(filesBefore);
	}

	/**
	 * Verifies that a product cannot update image metadata
	 * for an image belonging to another product.
	 * ---
	 * Creates two products and uploads an image to the first product.
	 * Then attempts to update that image using the second product's ID.
	 * ---
	 * The application should return HTTP 404 Not Found.
	 * The original image metadata must remain unchanged.
	 */
	@Test
	void shouldReturnNotFoundWhenUpdatingImageFromAnotherProduct()
			throws IOException {

		// Arrange: create Product A.
		ProductRequest productARequest = new ProductRequest(
				"Amethyst",
				new BigDecimal("25.00"),
				ProductCategory.MINERAL,
				"Purple quartz",
				true,
				"AM-PATCH-OWNER-001",
				new BigDecimal("100.00"),
				"10x5x3 cm"
		);

		ProductResponse productA = restTestClient.post()
				.uri("/api/products")
				.body(productARequest)
				.exchange()
				.expectStatus().isCreated()
				.expectBody(ProductResponse.class)
				.returnResult()
				.getResponseBody();

		Long productAId = productA.id();

		// Arrange: create Product B.
		ProductRequest productBRequest = new ProductRequest(
				"Quartz",
				new BigDecimal("30.00"),
				ProductCategory.MINERAL,
				"Clear quartz",
				true,
				"QU-PATCH-OWNER-001",
				new BigDecimal("150.00"),
				"12x6x4 cm"
		);

		ProductResponse productB = restTestClient.post()
				.uri("/api/products")
				.body(productBRequest)
				.exchange()
				.expectStatus().isCreated()
				.expectBody(ProductResponse.class)
				.returnResult()
				.getResponseBody();

		Long productBId = productB.id();

		// Arrange: generate a valid PNG image.
		byte[] imageBytes = createTestImage();

		ByteArrayResource imageResource = new ByteArrayResource(imageBytes) {
			@Override
			public String getFilename() {
				return "amethyst.png";
			}
		};

		// Arrange: prepare multipart data.
		LinkedMultiValueMap<String, Object> multipartData =
				new LinkedMultiValueMap<>();

		multipartData.add("file", imageResource);

		// Act: upload the image to Product A.
		restTestClient.post()
				.uri("/api/products/{productId}/images", productAId)
				.contentType(MediaType.MULTIPART_FORM_DATA)
				.body(multipartData)
				.exchange()
				.expectStatus().isCreated();

		// Arrange: retrieve Product A's image.
		ProductImageResponse[] images = restTestClient.get()
				.uri("/api/products/{productId}/images", productAId)
				.exchange()
				.expectStatus().isOk()
				.expectBody(ProductImageResponse[].class)
				.returnResult()
				.getResponseBody();

		assertThat(images).hasSize(1);

		ProductImageResponse originalImage = images[0];

		// Arrange: prepare a metadata update.
		ProductImageUpdateRequest updateRequest =
				new ProductImageUpdateRequest(5, false);

		// Act & Assert: Product B must not update Product A's image.
		restTestClient.patch()
				.uri(
						"/api/products/{productId}/images/{imageId}",
						productBId,
						originalImage.id()
				)
				.body(updateRequest)
				.exchange()
				.expectStatus().isNotFound();

		// Assert: retrieve Product A's image again.
		ProductImageResponse[] finalImages = restTestClient.get()
				.uri("/api/products/{productId}/images", productAId)
				.exchange()
				.expectStatus().isOk()
				.expectBody(ProductImageResponse[].class)
				.returnResult()
				.getResponseBody();

		// Assert: the original metadata remains unchanged.
		assertThat(finalImages).hasSize(1);
		assertThat(finalImages[0].id()).isEqualTo(originalImage.id());
		assertThat(finalImages[0].displayOrder())
				.isEqualTo(originalImage.displayOrder());
		assertThat(finalImages[0].primary())
				.isEqualTo(originalImage.primary());
	}


	/**
	 * Verifies that requesting an image whose database metadata exists
	 * but whose physical file is missing returns HTTP 404.
	 * ---
	 * The test creates a product and uploads an image.
	 * It then deletes the physical image file directly, without
	 * deleting its database metadata.
	 * ---
	 * Finally, it requests the image and verifies that the application
	 * returns 404 while the database metadata remains intact.
	 */
	@Test
	void shouldReturnNotFoundWhenPhysicalImageFileIsMissing() throws IOException {

		// Arrange: create a product.
		ProductRequest productRequest = new ProductRequest(
				"Amethyst",
				new BigDecimal("25.00"),
				ProductCategory.MINERAL,
				"Purple quartz",
				true,
				"AM-MISSING-FILE-001",
				new BigDecimal("100.00"),
				"10x5x3 cm"
		);

		ProductResponse product = restTestClient.post()
				.uri("/api/products")
				.contentType(MediaType.APPLICATION_JSON)
				.body(productRequest)
				.exchange()
				.expectStatus().isCreated()
				.expectBody(ProductResponse.class)
				.returnResult()
				.getResponseBody();

		assertThat(product).isNotNull();

		Long productId = product.id();

		// Arrange: prepare a valid image.
		byte[] imageBytes = createTestImage();

		ByteArrayResource imageResource = new ByteArrayResource(imageBytes) {
			@Override
			public String getFilename() {
				return "missing-file.png";
			}
		};

		LinkedMultiValueMap<String, Object> multipartData =
				new LinkedMultiValueMap<>();

		multipartData.add("file", imageResource);

		// Record existing physical files before uploading.
		Set<Path> filesBeforeUpload = findStoredFiles();

		// Act: upload the image.
		restTestClient.post()
				.uri("/api/products/{productId}/images", productId)
				.contentType(MediaType.MULTIPART_FORM_DATA)
				.body(multipartData)
				.exchange()
				.expectStatus().isCreated();

		// Arrange: retrieve the uploaded image metadata.
		ProductImageResponse[] images = restTestClient.get()
				.uri("/api/products/{productId}/images", productId)
				.exchange()
				.expectStatus().isOk()
				.expectBody(ProductImageResponse[].class)
				.returnResult()
				.getResponseBody();

		assertThat(images).isNotNull();
		assertThat(images).hasSize(1);

		Long imageId = images[0].id();

		// Find the physical file created by this upload.
		Set<Path> filesAfterUpload = findStoredFiles();

		Set<Path> uploadedFiles = new HashSet<>(filesAfterUpload);
		uploadedFiles.removeAll(filesBeforeUpload);

		assertThat(uploadedFiles).hasSize(1);

		Path imagePath = uploadedFiles.iterator().next();

		// Act: delete the physical file directly.
		Files.delete(imagePath);

		assertThat(Files.exists(imagePath)).isFalse();

		// Act & Assert: requesting the image should return 404.
		restTestClient.get()
				.uri(
						"/api/products/{productId}/images/{imageId}",
						productId,
						imageId
				)
				.exchange()
				.expectStatus().isNotFound();

		// Assert: database metadata must still exist.
		Integer metadataCount = jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM product_images WHERE id = ?",
				Integer.class,
				imageId
		);

		assertThat(metadataCount).isEqualTo(1);
	}


	/**
	 * Verifies that rolling back a product deletion preserves both
	 * the product's database records and its physical image files.
	 * ---
	 * The test creates a product and uploads an image.
	 * It then calls deleteProduct() inside a transaction that is
	 * deliberately marked for rollback.
	 * ---
	 * The product, image metadata, and physical image file
	 * should all remain intact after the rollback.
	 */
	@Test
	void shouldPreserveProductImagesWhenProductDeletionIsRolledBack() throws IOException {

		// Arrange: create a product.
		ProductRequest productRequest = new ProductRequest(
				"Amethyst",
				new BigDecimal("25.00"),
				ProductCategory.MINERAL,
				"Purple quartz",
				true,
				"AM-DELETE-ROLLBACK-001",
				new BigDecimal("100.00"),
				"10x5x3 cm"
		);

		ProductResponse product = restTestClient.post()
				.uri("/api/products")
				.contentType(MediaType.APPLICATION_JSON)
				.body(productRequest)
				.exchange()
				.expectStatus().isCreated()
				.expectBody(ProductResponse.class)
				.returnResult()
				.getResponseBody();

		assertThat(product).isNotNull();

		Long productId = product.id();

		// Arrange: prepare a valid image.
		byte[] imageBytes = createTestImage();

		ByteArrayResource imageResource = new ByteArrayResource(imageBytes) {
			@Override
			public String getFilename() {
				return "rollback-test.png";
			}
		};

		LinkedMultiValueMap<String, Object> multipartData =
				new LinkedMultiValueMap<>();

		multipartData.add("file", imageResource);

		// Record existing physical files.
		Set<Path> filesBeforeUpload = findStoredFiles();

		// Act: upload an image.
		restTestClient.post()
				.uri("/api/products/{productId}/images", productId)
				.contentType(MediaType.MULTIPART_FORM_DATA)
				.body(multipartData)
				.exchange()
				.expectStatus().isCreated();

		// Find the physical image file.
		Set<Path> filesAfterUpload = findStoredFiles();

		Set<Path> uploadedFiles = new HashSet<>(filesAfterUpload);
		uploadedFiles.removeAll(filesBeforeUpload);

		assertThat(uploadedFiles).hasSize(1);

		Path imagePath = uploadedFiles.iterator().next();

		// Verify that image metadata was created.
		Integer metadataCountBefore = jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM product_images WHERE product_id = ?",
				Integer.class,
				productId
		);

		assertThat(metadataCountBefore).isEqualTo(1);

		// Act: delete the product inside a transaction that rolls back.
		TransactionTemplate transactionTemplate =
				new TransactionTemplate(transactionManager);

		transactionTemplate.executeWithoutResult(status -> {

			productService.deleteProduct(productId);

			// Deliberately roll back the transaction.
			status.setRollbackOnly();
		});

		// Assert: the product must still exist.
		assertThat(productRepository.existsById(productId)).isTrue();

		// Assert: image metadata must still exist.
		Integer metadataCountAfter = jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM product_images WHERE product_id = ?",
				Integer.class,
				productId
		);

		assertThat(metadataCountAfter).isEqualTo(1);

		// Assert: the physical image file must still exist.
		assertThat(Files.exists(imagePath)).isTrue();
	}

	/**
	 * Verifies that the primary status cannot be removed from the only
	 * primary image of a product.
	 * ---
	 * The API should return 409 Conflict and leave the image metadata
	 * unchanged when this business rule is violated.
	 */
	@Test
	void shouldNotAllowUnsettingTheOnlyPrimaryImage() throws IOException {

		// Arrange: create a product
		Product product = productRepository.saveAndFlush(
				new Product(
						null,
						"Amethyst",
						new BigDecimal("25.00"),
						ProductCategory.MINERAL,
						"Purple quartz",
						true,
						"AM-ONLY-PRIMARY-001",
						new BigDecimal("100.00"),
						"10x5x3 cm"
				)
		);

		Long productId = product.getId();

		// Arrange: create the first image
		ByteArrayResource firstImage = new ByteArrayResource(createTestImage()) {
			@Override
			public String getFilename() {
				return "amethyst-first.png";
			}
		};

		LinkedMultiValueMap<String, Object> firstMultipartData =
				new LinkedMultiValueMap<>();

		firstMultipartData.add("file", firstImage);

		// Upload the first image
		restTestClient.post()
				.uri("/api/products/{productId}/images", productId)
				.contentType(MediaType.MULTIPART_FORM_DATA)
				.body(firstMultipartData)
				.exchange()
				.expectStatus().isCreated();

		// Arrange: create the second image
		ByteArrayResource secondImage = new ByteArrayResource(createTestImage()) {
			@Override
			public String getFilename() {
				return "amethyst-second.png";
			}
		};

		LinkedMultiValueMap<String, Object> secondMultipartData =
				new LinkedMultiValueMap<>();

		secondMultipartData.add("file", secondImage);

		// Upload the second image
		restTestClient.post()
				.uri("/api/products/{productId}/images", productId)
				.contentType(MediaType.MULTIPART_FORM_DATA)
				.body(secondMultipartData)
				.exchange()
				.expectStatus().isCreated();

		// Retrieve the image metadata through the GET endpoint
		ProductImageResponse[] imagesBefore =
				restTestClient.get()
						.uri("/api/products/{productId}/images", productId)
						.exchange()
						.expectStatus().isOk()
						.expectBody(ProductImageResponse[].class)
						.returnResult()
						.getResponseBody();

		assertThat(imagesBefore).isNotNull();
		assertThat(imagesBefore).hasSize(2);

		// Verify that exactly one image is primary
		assertThat(imagesBefore)
				.filteredOn(ProductImageResponse::primary)
				.hasSize(1);

		// Find the primary image and obtain its ID
		ProductImageResponse primaryImage =
				Arrays.stream(imagesBefore)
						.filter(ProductImageResponse::primary)
						.findFirst()
						.orElseThrow();

		Long primaryImageId = primaryImage.id();

		assertThat(primaryImageId).isNotNull();

		// Act: attempt to unset the only primary image
		restTestClient.patch()
				.uri(
						"/api/products/{productId}/images/{imageId}",
						productId,
						primaryImageId
				)
				.contentType(MediaType.APPLICATION_JSON)
				.body(new ProductImageUpdateRequest(null, false))
				.exchange()
				.expectStatus().isEqualTo(HttpStatus.CONFLICT);

		// Retrieve the metadata again
		ProductImageResponse[] imagesAfter =
				restTestClient.get()
						.uri("/api/products/{productId}/images", productId)
						.exchange()
						.expectStatus().isOk()
						.expectBody(ProductImageResponse[].class)
						.returnResult()
						.getResponseBody();

		// Assert: metadata must remain unchanged
		assertThat(imagesAfter).isNotNull();
		assertThat(imagesAfter).containsExactly(imagesBefore);

		// Assert: the original primary image must still be primary
		assertThat(imagesAfter)
				.filteredOn(ProductImageResponse::primary)
				.hasSize(1);
	}


	/**
	 * Verifies that attempting to update a nonexistent image returns
	 * 404 Not Found and does not modify the product's existing images.
	 */
	@Test
	void shouldReturnNotFoundWhenUpdatingNonexistentImage() throws IOException {

		// Arrange: create a product
		Product product = productRepository.saveAndFlush(
				new Product(
						null,
						"Amethyst",
						new BigDecimal("25.00"),
						ProductCategory.MINERAL,
						"Purple quartz",
						true,
						"AM-NONEXISTENT-IMAGE-001",
						new BigDecimal("100.00"),
						"10x5x3 cm"
				)
		);

		Long productId = product.getId();

		// Arrange: prepare a valid image
		ByteArrayResource imageResource =
				new ByteArrayResource(createTestImage()) {
					@Override
					public String getFilename() {
						return "amethyst.png";
					}
				};

		LinkedMultiValueMap<String, Object> multipartData =
				new LinkedMultiValueMap<>();

		multipartData.add("file", imageResource);

		// Upload an existing image
		restTestClient.post()
				.uri("/api/products/{productId}/images", productId)
				.contentType(MediaType.MULTIPART_FORM_DATA)
				.body(multipartData)
				.exchange()
				.expectStatus().isCreated();

		// Retrieve the existing image collection
		ProductImageResponse[] imagesBefore =
				restTestClient.get()
						.uri("/api/products/{productId}/images", productId)
						.exchange()
						.expectStatus().isOk()
						.expectBody(ProductImageResponse[].class)
						.returnResult()
						.getResponseBody();

		assertThat(imagesBefore).isNotNull();
		assertThat(imagesBefore).hasSize(1);

		// Use an image ID that does not exist
		Long nonexistentImageId = Long.MAX_VALUE;

		// Act: attempt to update the nonexistent image
		restTestClient.patch()
				.uri(
						"/api/products/{productId}/images/{imageId}",
						productId,
						nonexistentImageId
				)
				.contentType(MediaType.APPLICATION_JSON)
				.body(new ProductImageUpdateRequest(null, false))
				.exchange()
				.expectStatus().isNotFound();

		// Retrieve the collection again
		ProductImageResponse[] imagesAfter =
				restTestClient.get()
						.uri("/api/products/{productId}/images", productId)
						.exchange()
						.expectStatus().isOk()
						.expectBody(ProductImageResponse[].class)
						.returnResult()
						.getResponseBody();

		// Assert: the collection remains unchanged
		assertThat(imagesAfter).isNotNull();
		assertThat(imagesAfter).containsExactly(imagesBefore);
	}


	/**
	 * Verifies that deleting an image inside a transaction that is
	 * subsequently rolled back preserves its database metadata
	 * and physical image file.
	 */
	@Test
	void shouldPreserveImageWhenImageDeletionIsRolledBack() throws IOException {

		// Arrange: create a product
		Product product = productRepository.saveAndFlush(
				new Product(
						null,
						"Amethyst",
						new BigDecimal("25.00"),
						ProductCategory.MINERAL,
						"Purple quartz",
						true,
						"AM-ROLLBACK-IMAGE-001",
						new BigDecimal("100.00"),
						"10x5x3 cm"
				)
		);

		Long productId = product.getId();

		// Capture existing files before uploading
		Set<Path> filesBeforeUpload = findStoredFiles();

		// Prepare and upload an image
		ByteArrayResource imageResource = new ByteArrayResource(createTestImage()) {
			@Override
			public String getFilename() {
				return "amethyst.png";
			}
		};

		LinkedMultiValueMap<String, Object> multipartData =
				new LinkedMultiValueMap<>();

		multipartData.add("file", imageResource);

		restTestClient.post()
				.uri("/api/products/{productId}/images", productId)
				.contentType(MediaType.MULTIPART_FORM_DATA)
				.body(multipartData)
				.exchange()
				.expectStatus().isCreated();

		// Retrieve the generated image ID from the database
		Long imageId = jdbcTemplate.queryForObject(
				"SELECT id FROM product_images WHERE product_id = ?",
				Long.class,
				productId
		);

		assertThat(imageId).isNotNull();

		// Identify the physical file created by this upload
		Set<Path> filesAfterUpload = findStoredFiles();

		Set<Path> uploadedFiles = new HashSet<>(filesAfterUpload);
		uploadedFiles.removeAll(filesBeforeUpload);

		assertThat(uploadedFiles).hasSize(1);

		Path imagePath = uploadedFiles.iterator().next();

		// Verify initial metadata
		Integer metadataCountBefore = jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM product_images WHERE id = ?",
				Integer.class,
				imageId
		);

		assertThat(metadataCountBefore).isEqualTo(1);
		assertThat(Files.exists(imagePath)).isTrue();

		// Act: delete the image and roll back the transaction
		TransactionTemplate transactionTemplate =
				new TransactionTemplate(transactionManager);

		transactionTemplate.executeWithoutResult(status -> {
			productImageService.deleteImage(productId, imageId);
			status.setRollbackOnly();
		});

		// Assert: metadata is preserved
		Integer metadataCountAfter = jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM product_images WHERE id = ?",
				Integer.class,
				imageId
		);

		assertThat(metadataCountAfter).isEqualTo(1);

		// Assert: physical file is preserved
		assertThat(Files.exists(imagePath)).isTrue();
	}






	@TestConfiguration(proxyBeanMethods = false)
	static class TestcontainersConfiguration {

		@Bean
		@ServiceConnection
		PostgreSQLContainer postgresContainer() {
			return new PostgreSQLContainer("postgres:16-alpine")
					.withDatabaseName("mineral_store_test")
					.withUsername("test")
					.withPassword("test");
		}

		@Bean(destroyMethod = "cleanup")
		TestImageStorageCleanup testImageStorageCleanup() {
			return new TestImageStorageCleanup(testImageStorageDirectory);
		}
	}

	static class TestImageStorageCleanup {

		private final Path directory;

		TestImageStorageCleanup(Path directory) {
			this.directory = directory;
		}

		void cleanup() throws IOException {
			if (directory == null || Files.notExists(directory)) {
				return;
			}

			try (Stream<Path> paths = Files.walk(directory)) {
				for (Path path : paths
						.sorted(Comparator.reverseOrder())
						.toList()) {
					Files.deleteIfExists(path);
				}
			}
		}
	}
}
