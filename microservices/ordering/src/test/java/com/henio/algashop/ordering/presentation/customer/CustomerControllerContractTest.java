
package com.henio.algashop.ordering.presentation.customer;

import com.henio.algashop.ordering.application.commons.AddressData;
import com.henio.algashop.ordering.application.customer.management.CustomerInput;
import com.henio.algashop.ordering.application.customer.management.CustomerManagementApplicationService;
import com.henio.algashop.ordering.application.customer.management.CustomerUpdateInput;
import com.henio.algashop.ordering.application.customer.query.*;
import com.henio.algashop.ordering.application.shoppingcart.query.ShoppingCartQueryService;
import com.henio.algashop.ordering.domain.model.customer.CustomerId;
import com.henio.algashop.ordering.domain.model.customer.exception.CustomerEmailIsInUseException;
import com.henio.algashop.ordering.domain.model.customer.exception.CustomerNotFoundException;
import com.henio.algashop.ordering.domain.model.shared.DomainException;
import io.restassured.module.mockmvc.RestAssuredMockMvc;
import io.restassured.module.mockmvc.response.ValidatableMockMvcResponse;
import io.restassured.module.mockmvc.specification.MockMvcRequestSpecification;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@WebMvcTest(controllers = CustomerController.class)
class CustomerControllerContractTest {

    private static final String CUSTOMERS_ENDPOINT =
            "/api/v1/customers";

    private static final String CUSTOMER_BY_ID_ENDPOINT =
            CUSTOMERS_ENDPOINT + "/{customerId}";

    private static final DateTimeFormatter DATE_FORMATTER =
            DateTimeFormatter.ISO_OFFSET_DATE_TIME;

    private static final String CREATE_CUSTOMER_JSON = """
            {
              "firstName": "John",
              "lastName": "Doe",
              "email": "johndoe@email.com",
              "document": "12345",
              "phone": "1191234564",
              "birthDate": "1991-07-05",
              "promotionNotificationsAllowed": false,
              "address": {
                "street": "Bourbon Street",
                "number": "2000",
                "complement": "apt 122",
                "neighborhood": "North Ville",
                "city": "Yostfort",
                "state": "South Carolina",
                "zipCode": "12321"
              }
            }
            """;

    private static final String INVALID_CREATE_CUSTOMER_JSON = """
            {
              "firstName": "",
              "lastName": "",
              "email": "johndoe@email.com",
              "document": "12345",
              "phone": "1191234564",
              "birthDate": "1991-07-05",
              "promotionNotificationsAllowed": false,
              "address": {
                "street": "Bourbon Street",
                "number": "2000",
                "complement": "apt 122",
                "neighborhood": "North Ville",
                "city": "Yostfort",
                "state": "South Carolina",
                "zipCode": "12321"
              }
            }
            """;

    private static final String UPDATE_CUSTOMER_JSON = """
            {
              "firstName": "John",
              "lastName": "Mc Doe",
              "phone": "4391234564",
              "email": "johndoe@gmail.com",
              "promotionNotificationsAllowed": false,
              "address": {
                "street": "Bourbon Street",
                "number": "2000",
                "complement": "apt 122",
                "neighborhood": "North Ville",
                "city": "Yostfort",
                "state": "South Carolina",
                "zipCode": "12321"
              }
            }
            """;

    private static final String INVALID_UPDATE_CUSTOMER_JSON = """
            {
              "firstName": "",
              "lastName": "",
              "email": "",
              "phone": "1191234564",
              "promotionNotificationsAllowed": false,
              "address": {
                "street": "Bourbon Street",
                "number": "2000",
                "complement": "apt 122",
                "neighborhood": "North Ville",
                "city": "Yostfort",
                "state": "South Carolina",
                "zipCode": "12321"
              }
            }
            """;

    @Autowired
    private WebApplicationContext context;

    @MockitoBean
    private CustomerManagementApplicationService customerManagementApplicationService;

    @MockitoBean
    private CustomerQueryService customerQueryService;

    @MockitoBean
    private ShoppingCartQueryService shoppingCartQueryService;

    @BeforeEach
    void setup() {
        RestAssuredMockMvc.mockMvc(
                MockMvcBuilders.webAppContextSetup(context)
                        .defaultResponseCharacterEncoding(StandardCharsets.UTF_8)
                        .build()
        );

        RestAssuredMockMvc
                .enableLoggingOfRequestAndResponseIfValidationFails();
    }

    @AfterEach
    void tearDown() {
        RestAssuredMockMvc.reset();
    }

    // CREATE

    @Test
    void createCustomerContract() {
        CustomerOutput customerOutput =
                CustomerOutputTestDataBuilder.existing().build();

        CustomerId customerId =
                new CustomerId(customerOutput.getId());

        when(customerManagementApplicationService.create(any(CustomerInput.class)))
                .thenReturn(customerId);

        when(customerQueryService.findById(customerId.value()))
                .thenReturn(customerOutput);

        var response = request()
                .body(CREATE_CUSTOMER_JSON)
                .when()
                .post(CUSTOMERS_ENDPOINT)
                .then()
                .statusCode(HttpStatus.CREATED.value())
                .contentType(MediaType.APPLICATION_JSON_VALUE)
                .header(
                        "Location",
                        endsWith(CUSTOMERS_ENDPOINT + "/" + customerId.value())
                );

        response.body(
                "id", is(customerId.value().toString()),
                "registeredAt", notNullValue(),
                "firstName", is("John"),
                "lastName", is("Doe"),
                "email", is("johndoe@email.com"),
                "document", is("12345"),
                "phone", is("1191234564"),
                "birthDate", is("1991-07-05"),
                "promotionNotificationsAllowed", is(false),
                "loyaltyPoints", is(0),
                "address.street", is("Bourbon Street"),
                "address.number", is("2000"),
                "address.complement", is("apt 122"),
                "address.neighborhood", is("North Ville"),
                "address.city", is("Yostfort"),
                "address.state", is("South Carolina"),
                "address.zipCode", is("12321")
        );

        verify(customerManagementApplicationService)
                .create(any(CustomerInput.class));

        verify(customerQueryService)
                .findById(customerId.value());
    }

    @Test
    void createCustomerError400Contract() {
        var response = request()
                .body(INVALID_CREATE_CUSTOMER_JSON)
                .when()
                .post(CUSTOMERS_ENDPOINT)
                .then();

        assertValidationProblem(response);

        verifyNoInteractions(customerManagementApplicationService);
    }

    @ParameterizedTest(name = "Create customer - HTTP {1}")
    @MethodSource("createCustomerErrorScenarios")
    void createCustomerErrorContract(
            Class<? extends RuntimeException> exception,
            HttpStatus status,
            String type) {

        when(customerManagementApplicationService.create(any(CustomerInput.class)))
                .thenThrow(exception);

        var response = request()
                .body(CREATE_CUSTOMER_JSON)
                .when()
                .post(CUSTOMERS_ENDPOINT)
                .then();

        assertProblem(response, status, type);
    }

    private static Stream<Arguments> createCustomerErrorScenarios() {
        return Stream.of(
                Arguments.of(
                        CustomerEmailIsInUseException.class,
                        HttpStatus.CONFLICT,
                        "/errors/conflict"
                ),
                Arguments.of(
                        DomainException.class,
                        HttpStatus.UNPROCESSABLE_CONTENT,
                        "/errors/unprocessable-content"
                ),
                Arguments.of(
                        RuntimeException.class,
                        HttpStatus.INTERNAL_SERVER_ERROR,
                        "/errors/internal"
                )
        );
    }

    // FIND

    @Test
    void findByIdCustomer() {
        CustomerOutput customer =
                CustomerOutputTestDataBuilder.existing().build();

        when(customerQueryService.findById(customer.getId()))
                .thenReturn(customer);

        var response = request()
                .when()
                .get(CUSTOMER_BY_ID_ENDPOINT, customer.getId())
                .then()
                .statusCode(HttpStatus.OK.value())
                .contentType(MediaType.APPLICATION_JSON_VALUE);

        assertCustomerOutput(response, customer);
    }

    @Test
    void findByIdError404Customer() {
        CustomerId customerId = new CustomerId();

        when(customerQueryService.findById(customerId.value()))
                .thenThrow(new CustomerNotFoundException(customerId));

        var response = request()
                .when()
                .get(CUSTOMER_BY_ID_ENDPOINT, customerId.value())
                .then();

        assertProblem(
                response,
                HttpStatus.NOT_FOUND,
                "/errors/not-found"
        );
    }

    @Test
    void findCustomersContract() {
        int sizeLimit = 5;
        int pageNumber = 0;

        CustomerSummaryOutput customer1 =
                CustomerSummaryOutputTestDataBuilder.existing().build();

        CustomerSummaryOutput customer2 =
                CustomerSummaryOutputTestDataBuilder.existingAlt1().build();

        when(customerQueryService.filter(any(CustomerFilter.class)))
                .thenReturn(new PageImpl<>(
                        List.of(customer1, customer2),
                        PageRequest.of(pageNumber, sizeLimit),
                        2
                ));

        var response = request()
                .queryParam("size", sizeLimit)
                .queryParam("page", pageNumber)
                .when()
                .get(CUSTOMERS_ENDPOINT)
                .then()
                .statusCode(HttpStatus.OK.value())
                .contentType(MediaType.APPLICATION_JSON_VALUE)
                .body(
                        "number", is(pageNumber),
                        "size", is(sizeLimit),
                        "totalPages", is(1),
                        "totalElements", is(2),
                        "content", hasSize(2)
                );

        assertCustomerSummary(response, "content[0]", customer1);
        assertCustomerSummary(response, "content[1]", customer2);
    }

    // UPDATE

    @Test
    void updateCustomerContract() {
        UUID customerId = new CustomerId().value();

        request()
                .body(UPDATE_CUSTOMER_JSON)
                .when()
                .put(CUSTOMER_BY_ID_ENDPOINT, customerId)
                .then()
                .statusCode(HttpStatus.NO_CONTENT.value())
                .body(is(emptyOrNullString()));

        verify(customerManagementApplicationService)
                .update(
                        eq(customerId),
                        any(CustomerUpdateInput.class)
                );
    }

    @Test
    void updateCustomerError400Contract() {
        UUID customerId = new CustomerId().value();

        var response = request()
                .body(INVALID_UPDATE_CUSTOMER_JSON)
                .when()
                .put(CUSTOMER_BY_ID_ENDPOINT, customerId)
                .then();

        assertValidationProblem(response);

        verifyNoInteractions(customerManagementApplicationService);
    }

    @ParameterizedTest(name = "Update customer - HTTP {0}")
    @MethodSource("updateCustomerErrorScenarios")
    void updateCustomerErrorContract(
            HttpStatus status,
            String type) {

        UUID customerId = new CustomerId().value();

        RuntimeException exception =
                status == HttpStatus.NOT_FOUND
                        ? new CustomerNotFoundException(new CustomerId(customerId))
                        : new RuntimeException();

        doThrow(exception)
                .when(customerManagementApplicationService)
                .update(
                        eq(customerId),
                        any(CustomerUpdateInput.class)
                );

        var response = request()
                .body(UPDATE_CUSTOMER_JSON)
                .when()
                .put(CUSTOMER_BY_ID_ENDPOINT, customerId)
                .then();

        assertProblem(response, status, type);

        response.body("detail", notNullValue());
    }

    private static Stream<Arguments> updateCustomerErrorScenarios() {
        return Stream.of(
                Arguments.of(
                        HttpStatus.NOT_FOUND,
                        "/errors/not-found"
                ),
                Arguments.of(
                        HttpStatus.INTERNAL_SERVER_ERROR,
                        "/errors/internal"
                )
        );
    }

    // DELETE

    @Test
    void deleteCustomerContract() {
        UUID customerId = new CustomerId().value();

        request()
                .when()
                .delete(CUSTOMER_BY_ID_ENDPOINT, customerId)
                .then()
                .statusCode(HttpStatus.NO_CONTENT.value())
                .body(is(emptyOrNullString()));

        verify(customerManagementApplicationService)
                .archive(customerId);
    }

    @Test
    void deleteCustomerErrorContract404() {
        UUID customerId = new CustomerId().value();

        doThrow(new CustomerNotFoundException(new CustomerId(customerId)))
                .when(customerManagementApplicationService)
                .archive(customerId);

        var response = request()
                .when()
                .delete(CUSTOMER_BY_ID_ENDPOINT, customerId)
                .then();

        assertProblem(
                response,
                HttpStatus.NOT_FOUND,
                "/errors/not-found"
        );

        response.body("detail", notNullValue());
    }

    // REQUEST

    private MockMvcRequestSpecification request() {
        return RestAssuredMockMvc.given()
                .accept(MediaType.APPLICATION_JSON_VALUE)
                .contentType(MediaType.APPLICATION_JSON_VALUE);
    }

    // ASSERTIONS

    private void assertProblem(
            ValidatableMockMvcResponse response,
            HttpStatus status,
            String type) {

        response
                .statusCode(status.value())
                .contentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE)
                .body(
                        "status", is(status.value()),
                        "type", is(type),
                        "title", notNullValue(),
                        "instance", notNullValue()
                );
    }

    private void assertValidationProblem(
            ValidatableMockMvcResponse response) {

        assertProblem(
                response,
                HttpStatus.BAD_REQUEST,
                "/errors/invalid-fields"
        );

        response.body(
                "detail", notNullValue(),
                "fields", notNullValue()
        );
    }

    private void assertCustomerOutput(
            ValidatableMockMvcResponse response,
            CustomerOutput customer) {

        response.body(
                "id", is(customer.getId().toString()),
                "firstName", is(customer.getFirstName()),
                "lastName", is(customer.getLastName()),
                "email", is(customer.getEmail()),
                "document", is(customer.getDocument()),
                "phone", is(customer.getPhone()),
                "birthDate", is(customer.getBirthDate().toString()),
                "loyaltyPoints", is(customer.getLoyaltyPoints()),
                "promotionNotificationsAllowed",
                is(customer.getPromotionNotificationsAllowed()),
                "archived", is(customer.getArchived()),
                "registeredAt",
                is(DATE_FORMATTER.format(customer.getRegisteredAt()))
        );

        assertAddress(response, customer.getAddress());
    }

    private void assertCustomerSummary(
            ValidatableMockMvcResponse response,
            String path,
            CustomerSummaryOutput customer) {

        response.body(
                path + ".id", is(customer.getId().toString()),
                path + ".firstName", is(customer.getFirstName()),
                path + ".lastName", is(customer.getLastName()),
                path + ".email", is(customer.getEmail()),
                path + ".document", is(customer.getDocument()),
                path + ".phone", is(customer.getPhone()),
                path + ".birthDate", is(customer.getBirthDate().toString()),
                path + ".loyaltyPoints", is(customer.getLoyaltyPoints()),
                path + ".promotionNotificationsAllowed",
                is(customer.getPromotionNotificationsAllowed()),
                path + ".archived", is(customer.getArchived()),
                path + ".registeredAt",
                is(DATE_FORMATTER.format(customer.getRegisteredAt()))
        );
    }

    private void assertAddress(
            ValidatableMockMvcResponse response,
            AddressData address) {

        response.body(
                "address.street", is(address.getStreet()),
                "address.number", is(address.getNumber()),
                "address.complement", is(address.getComplement()),
                "address.neighborhood", is(address.getNeighborhood()),
                "address.city", is(address.getCity()),
                "address.state", is(address.getState()),
                "address.zipCode", is(address.getZipCode())
        );
    }
}
