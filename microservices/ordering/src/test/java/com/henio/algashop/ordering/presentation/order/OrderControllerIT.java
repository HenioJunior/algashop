package com.henio.algashop.ordering.presentation.order;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.henio.algashop.ordering.application.checkout.BuyNowInput;
import com.henio.algashop.ordering.application.checkout.BuyNowInputTestDataBuilder;
import com.henio.algashop.ordering.application.order.query.OrderDetailOutput;
import com.henio.algashop.ordering.domain.model.customer.CustomerTestDataBuilder;
import com.henio.algashop.ordering.domain.model.order.OrderId;
import com.henio.algashop.ordering.infrastructure.persistence.order.OrderPersistenceEntityRepository;
import com.henio.algashop.ordering.utils.AlgaShopResourceUtils;
import io.restassured.RestAssured;
import io.restassured.path.json.config.JsonPathConfig;
import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.jdbc.Sql;

import java.util.UUID;

import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static io.restassured.config.JsonConfig.jsonConfig;
import static io.restassured.config.LogConfig.logConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Sql(
        scripts = "classpath:db/testData/afterMigrate.sql",
        executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS
)
@Sql(
        scripts = "classpath:db/clean/clean-database.sql",
        executionPhase = Sql.ExecutionPhase.AFTER_TEST_CLASS
)
class OrderControllerIT {

    private static final String ORDERS_ENDPOINT = "/api/v1/orders";

    private static final String ORDER_WITH_PRODUCT =
            "application/vnd.order-with-product.v1+json";

    private static final String ORDER_WITH_SHOPPING_CART =
            "application/vnd.order-with-shopping-cart.v1+json";

    private static final UUID VALID_CUSTOMER_ID =
            CustomerTestDataBuilder.DEFAULT_CUSTOMER_ID.value();

    private static final UUID VALID_PRODUCT_ID =
            UUID.fromString("fffe6ec2-7103-48b3-8e4f-3b58e43fb75a");

    @LocalServerPort
    private int port;

    @Autowired
    private OrderPersistenceEntityRepository orderRepository;

    private static WireMockServer wireMockProductCatalog;
    private static WireMockServer wireMockRapidex;

    @BeforeAll
    static void startWireMock() {
        wireMockRapidex = new WireMockServer(
                options()
                        .port(8782)
                        .http2PlainDisabled(true)
                        .usingFilesUnderClasspath("wiremock/rapidex")
                        .globalTemplating(true)
        );

        wireMockProductCatalog = new WireMockServer(
                options()
                        .port(8783)
                        .http2PlainDisabled(true)
                        .usingFilesUnderClasspath("wiremock/product-catalog")
                        .globalTemplating(true)
        );

        wireMockRapidex.start();
        wireMockProductCatalog.start();

        assertThat(wireMockRapidex.listAllStubMappings().getMappings())
                .as("Rapidex mappings")
                .hasSize(1);

        assertThat(wireMockProductCatalog.listAllStubMappings().getMappings())
                .as("Product Catalog mappings")
                .hasSize(2);
    }

    @BeforeEach
    void setup() {
        wireMockRapidex.resetAll();
        wireMockProductCatalog.resetAll();
    }

    @AfterAll
    static void stopWireMock() {
        if (wireMockRapidex != null) {
            wireMockRapidex.stop();
        }

        if (wireMockProductCatalog != null) {
            wireMockProductCatalog.stop();
        }
    }

    @Test
    void shouldCreateOrderUsingProduct() {
        String json = createOrderWithProductJson(
                VALID_CUSTOMER_ID,
                VALID_PRODUCT_ID
        );

        String createdOrderId = request()
                .contentType(ORDER_WITH_PRODUCT)
                .body(json)
                .when()
                .post(ORDERS_ENDPOINT)
                .then()
                .contentType(MediaType.APPLICATION_JSON_VALUE)
                .statusCode(HttpStatus.CREATED.value())
                .body(
                        "id", not(emptyOrNullString()),
                        "customer.id", is(VALID_CUSTOMER_ID.toString())
                )
                .extract()
                .jsonPath()
                .getString("id");

        assertOrderExists(createdOrderId);
    }

    @Test
    void shouldCreateOrderUsingProduct_DTO() {
        BuyNowInput input = BuyNowInputTestDataBuilder
                .aBuyNowInput()
                .productId(VALID_PRODUCT_ID)
                .customerId(VALID_CUSTOMER_ID)
                .build();

        OrderDetailOutput output = request()
                .contentType(ORDER_WITH_PRODUCT)
                .body(input)
                .when()
                .post(ORDERS_ENDPOINT)
                .then()
                .contentType(MediaType.APPLICATION_JSON_VALUE)
                .statusCode(HttpStatus.CREATED.value())
                .extract()
                .as(OrderDetailOutput.class);

        assertThat(output.getCustomer()).isNotNull();

        assertThat(output.getCustomer().getId())
                .isEqualTo(VALID_CUSTOMER_ID);

        assertOrderExists(output.getId());
    }

    @Test
    void shouldNotCreateOrderUsingProductWhenProductAPIIsUnavailable() {
        wireMockProductCatalog.stop();

        try {
            String json = createOrderWithProductJson(
                    VALID_CUSTOMER_ID,
                    VALID_PRODUCT_ID
            );

            request()
                    .contentType(ORDER_WITH_PRODUCT)
                    .body(json)
                    .when()
                    .post(ORDERS_ENDPOINT)
                    .then()
                    .contentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE)
                    .statusCode(HttpStatus.GATEWAY_TIMEOUT.value());

        } finally {
            wireMockProductCatalog.start();
        }
    }

    @Test
    void shouldNotCreateOrderUsingProductWhenProductNotExists() {
        String json = AlgaShopResourceUtils.readContent(
                "json/create-order-with-invalid-product.json"
        );

        request()
                .contentType(ORDER_WITH_PRODUCT)
                .body(json)
                .when()
                .post(ORDERS_ENDPOINT)
                .then()
                .contentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE)
                .statusCode(HttpStatus.UNPROCESSABLE_CONTENT.value());
    }

    @Test
    void shouldNotCreateOrderUsingProductWhenCustomerWasNotFound() {
        String json = createOrderWithProductJson(
                UUID.randomUUID(),
                VALID_PRODUCT_ID
        );

        request()
                .contentType(ORDER_WITH_PRODUCT)
                .body(json)
                .when()
                .post(ORDERS_ENDPOINT)
                .then()
                .contentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE)
                .statusCode(HttpStatus.UNPROCESSABLE_CONTENT.value());
    }

    @Test
    void shouldCreateOrderUsingShoppingCart() {
        String json = AlgaShopResourceUtils.readContent(
                "json/create-order-with-shopping-cart.json"
        );

        OrderDetailOutput output = request()
                .contentType(ORDER_WITH_SHOPPING_CART)
                .body(json)
                .when()
                .post(ORDERS_ENDPOINT)
                .then()
                .contentType(MediaType.APPLICATION_JSON_VALUE)
                .statusCode(HttpStatus.CREATED.value())
                .body(
                        "id", not(emptyOrNullString()),
                        "customer.id", is(VALID_CUSTOMER_ID.toString())
                )
                .extract()
                .as(OrderDetailOutput.class);

        assertThat(output.getCustomer().getId())
                .isEqualTo(VALID_CUSTOMER_ID);

        assertOrderExists(output.getId());
    }

    private RequestSpecification request() {
        return RestAssured.given()
                .port(port)
                .accept(MediaType.APPLICATION_JSON_VALUE)
                .config(
                        RestAssured.config()
                                .jsonConfig(jsonConfig()
                                        .numberReturnType(
                                                JsonPathConfig.NumberReturnType.BIG_DECIMAL
                                        ))
                                .logConfig(logConfig()
                                        .enableLoggingOfRequestAndResponseIfValidationFails())
                );
    }

    private String createOrderWithProductJson(
            UUID customerId,
            UUID productId
    ) {
        return AlgaShopResourceUtils
                .readContent("json/create-order-with-product.json")
                .replace("${customerId}", customerId.toString())
                .replace("${productId}", productId.toString());
    }

    private void assertOrderExists(String orderId) {
        assertThat(orderId).isNotBlank();

        long id = new OrderId(orderId).value().toLong();

        assertThat(orderRepository.existsById(id)).isTrue();
    }
}