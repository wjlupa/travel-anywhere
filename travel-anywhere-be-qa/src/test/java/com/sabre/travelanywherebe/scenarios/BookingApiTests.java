package com.sabre.travelanywherebe.scenarios;

import io.restassured.RestAssured;
import io.restassured.response.Response;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import java.util.UUID;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

public class BookingApiTests {
    private static final String BOOKING_PATH = "/booking";

    @BeforeClass
    public void configureApi() {
        RestAssured.baseURI = System.getProperty("apiBaseUrl", "http://localhost:8080");
    }

    @Test
    public void testCreateBookingHappyPath() {
        BookingRequestPayload payload = BookingRequestPayload.defaultValidPayload()
                .setEmail("qa+" + UUID.randomUUID() + "@sabre.com");
        Response response = RestAssured.given()
                .contentType("application/json")
                .body(payload)
                .post(BOOKING_PATH);
        assertEquals(200, response.getStatusCode());
        assertTrue(response.getBody().asString().contains("Booking created successfully"));
    }

    @DataProvider(name = "invalidEmailProvider")
    public Object[][] invalidEmailProvider() {
        return new Object[][] {
                { null, "email is null" },
                { "plainaddress", "missing @ and domain" },
                { "@missingusername.com", "missing username before @" },
                { "username@.com", "domain starts with a dot" },
                { "username@domain..com", "double dot in domain" },
                { "username with spaces@domain.com", "email contains spaces" }
        };

    // KNOWN FAILURE: the BE accepts these emails (returns 200).
    @DataProvider(name = "knownFailingInvalidEmailProvider")
    public Object[][] knownFailingInvalidEmailProvider() {
        return new Object[][] {
                // - "": defect in the BE. Email is required, but @NotNull @Email accepts an empty string.
                { "", "empty email string" },
                // - "username@domain": valid according to RFC 5322 and Jakarta @Email. The expectation needs to be confirmed in the requirements.
                { "username@domain", "missing top-level domain" }
        };
    }

    @Test(dataProvider = "knownFailingInvalidEmailProvider", groups = "known-failure",
            description = "KNOWN FAILURE: BE accepts these emails, see comment on the data provider")
    public void testCreateBookingWithInvalidEmailShouldFailKnownIssue(String invalidEmail, String description) {
        testCreateBookingWithInvalidEmailShouldFail(invalidEmail, description);
    }

    @Test(dataProvider = "invalidEmailProvider")
    public void testCreateBookingWithInvalidEmailShouldFail(String invalidEmail, String description) {
        BookingRequestPayload payload = BookingRequestPayload.defaultValidPayload()
                .setEmail(invalidEmail);

        Response response = RestAssured.given()
                .contentType("application/json")
                .body(payload)
                .post(BOOKING_PATH);

        assertEquals(response.getStatusCode(), 400,
                "Expected status 400 for invalid email case: " + description);
    }


    @Test
    public void testGetBookings() {
        Response response = RestAssured.get(BOOKING_PATH);
        assertEquals(200, response.getStatusCode());
        assertTrue(response.jsonPath().getList("$") != null,
                "GET /booking should return a JSON array, including when it is empty");
    }
}
