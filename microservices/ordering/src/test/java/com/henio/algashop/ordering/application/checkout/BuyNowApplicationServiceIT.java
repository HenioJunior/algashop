package com.henio.algashop.ordering.application.checkout;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.henio.algashop.ordering.domain.model.customer.CustomerTestDataBuilder;
import com.henio.algashop.ordering.domain.model.customer.Customers;
import com.henio.algashop.ordering.domain.model.order.OrderId;
import com.henio.algashop.ordering.domain.model.order.OrderStatus;
import com.henio.algashop.ordering.domain.model.order.Orders;
import com.henio.algashop.ordering.domain.model.product.Product;
import com.henio.algashop.ordering.domain.model.product.ProductTestDataBuilder;
import io.hypersistence.tsid.TSID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.assertj.core.api.Assertions.assertThat;


@SpringBootTest
@Transactional
class BuyNowApplicationServiceIT {

    @Autowired
    private BuyNowApplicationService buyNowApplicationService;

    @Autowired
    private Orders orders;

    @Autowired
    private Customers customers;

    private WireMockServer rapidexWireMock;
    private WireMockServer productCatalogWireMock;


    @BeforeEach
    public void setup() {
        initWireMock();

        if (!customers.exists(CustomerTestDataBuilder.DEFAULT_CUSTOMER_ID)) {
            customers.add(
                    CustomerTestDataBuilder.existingCustomer().build()
            );
        }
    }

    @AfterEach
    void tearDown() {
        rapidexWireMock.stop();
        productCatalogWireMock.stop();
    }

    @Test
    public void shouldBuyNow() {
        Product product = ProductTestDataBuilder.aProduct()
                .inStock(true)
                .build();
        UUID productId = product.id().value();

        stubProductCatalog(product);
        stubRapidex();

        BuyNowInput input = BuyNowInputTestDataBuilder
                .aBuyNowInput()
                .productId(productId)
                .build();

        String orderId = buyNowApplicationService.buyNow(input);

        OrderId createdOrderId = new OrderId(TSID.from(orderId));

        assertThat(orders.ofId(createdOrderId))
                .hasValueSatisfying(order -> {
                    assertThat(order.status())
                            .isEqualTo(OrderStatus.PLACED);

                    assertThat(order.items())
                            .hasSize(1);
                });

        productCatalogWireMock.verify(
                getRequestedFor(urlEqualTo(
                        "/api/v1/products/" + product.id().value()
                ))
        );

        rapidexWireMock.verify(
                postRequestedFor(urlEqualTo("/api/delivery-cost"))
        );
    }

    private void initWireMock() {
        rapidexWireMock = new WireMockServer(
                options()
                        .port(8782)
                        .http2PlainDisabled(true)
                        .globalTemplating(true)
        );

        productCatalogWireMock = new WireMockServer(
                options()
                        .port(8783)
                        .http2PlainDisabled(true)
                        .globalTemplating(true)
        );

        rapidexWireMock.start();
        productCatalogWireMock.start();
    }

    private void stubProductCatalog(Product product) {
        productCatalogWireMock.stubFor(
                get(urlEqualTo(
                        "/api/v1/products/" + product.id().value()
                ))
                        .willReturn(okJson("""
                            {
                                "id": "%s",
                                "name": "Notebook",
                                "brand": "Dell",
                                "regularPrice": 1500.00,
                                "salePrice": 1200.00,
                                "inStock": true,
                                "enabled": true,
                                "description": "Notebook Dell"
                            }
                            """.formatted(product.id().value())))
        );
    }

    private void stubRapidex() {
        rapidexWireMock.stubFor(
                post(urlEqualTo("/api/delivery-cost"))
                        .willReturn(okJson("""
                                {
                                    "deliveryCost": 10.00,
                                    "estimatedDaysToDeliver": 3
                                }
                                """))
        );
    }
}