
package com.aref.mineral_store;


import org.junit.jupiter.api.Test;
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

import org.testcontainers.postgresql.PostgreSQLContainer;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;

import com.aref.mineral_store.product.ProductCategory;
import com.aref.mineral_store.product.dto.ProductRequest;
import com.aref.mineral_store.product.dto.ProductResponse;
import com.aref.mineral_store.product.dto.ProductUpdateRequest;
import com.aref.mineral_store.product.dto.ProductPatchRequest;
import com.aref.mineral_store.product.Product;
import com.aref.mineral_store.product.ProductRepository;
import com.aref.mineral_store.product.translation.ProductTranslation;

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
