package com.henio.algashop.ordering.domain.model.order.shipping;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.henio.algashop.ordering.domain.model.commons.Money;
import com.henio.algashop.ordering.domain.model.commons.ZipCode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.LocalDate;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class ShippingCostServiceIT {

    @Autowired
    private ShippingCostService shippingCostService;

    @Autowired
    private OriginAddressService originAddressService;

    private WireMockServer rapidexWireMock;

    @BeforeEach
    void setup() {
        initWireMock();
        stubRapidex();
    }

    @AfterEach
    void tearDown() {
        if (rapidexWireMock != null) {
            rapidexWireMock.stop();
        }
    }

    @Test
    void shouldCalculate() {
        ZipCode origin = originAddressService
                .originAddress().zipCode();

        ZipCode destination = new ZipCode("12345");

        var calculation = shippingCostService.calculate(
                new ShippingCostService.CalculationRequest(
                        origin,
                        destination
                )
        );

        assertThat(calculation.cost())
                .isEqualTo(new Money("10.00"));

        assertThat(calculation.expectedDate())
                .isEqualTo(LocalDate.now().plusDays(3));

        rapidexWireMock.verify(
                1,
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

        rapidexWireMock.start();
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