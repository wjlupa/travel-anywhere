package com.sabre.travelanywherebe.scenarios;

import io.restassured.RestAssured;
import io.restassured.response.Response;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertTrue;

public class BookingApiTests {
    private static final String BOOKING_PATH = "/booking";

    @BeforeClass
    public void configureApi() {
        RestAssured.baseURI = System.getProperty("apiBaseUrl", "http://localhost:8080");
    }

    @Test
    public void createsBookingAndRetrievesItByName() {
        String unique = UUID.randomUUID().toString();
        String firstName = "Api" + unique.replace("-", "").substring(0, 10);
        BookingRequestPayload payload = payload(unique).setFirstName(firstName);

        Response response = post(payload);
        assertEquals(response.getStatusCode(), 200);
        String body = response.getBody().asString();
        assertTrue(body.contains("Booking created successfully with ID:"));
        String bookingId = body.substring(body.lastIndexOf(':') + 1).trim();
        assertFalse(bookingId.isEmpty());

        Response getResponse = RestAssured.given().queryParam("name", firstName).get(BOOKING_PATH);
        assertEquals(getResponse.getStatusCode(), 200);
        List<Map<String, Object>> results = getResponse.jsonPath().getList("$");
        assertNotNull(results);
        assertEquals(results.size(), 1);
        assertEquals(results.get(0).get("id"), bookingId);
        assertEquals(results.get(0).get("email"), payload.getEmail());
    }

    // KNOWN DEFECT: booking-api.yml promises a JSON object with an id, but the BE responds with plain text.
    @Test(groups = "known-defect", description = "KNOWN DEFECT: POST /booking must return the documented JSON id")
    public void postResponseMatchesOpenApiJsonContract() {
        Response response = post(payload(UUID.randomUUID().toString()));
        assertEquals(response.getStatusCode(), 200);
        assertTrue(response.getContentType().contains("application/json"));
        assertNotNull(response.jsonPath().getString("id"));
    }

    @DataProvider(name = "invalidBookingProvider")
    public Object[][] invalidBookingProvider() {
        LocalDate today = LocalDate.now();
        return new Object[][]{
                {"hotelId", null, "missing hotelId", null},
                {"hotelName", null, "missing hotelName", null},
                {"firstName", null, "missing firstName", null},
                {"lastName", null, "missing lastName", null},
                {"birthDate", null, "missing birthDate", null},
                {"email", null, "missing email", null},
                {"startDate", null, "missing startDate", null},
                {"endDate", null, "missing endDate", null},
                {"numberOfGuests", null, "missing numberOfGuests", null},
                {"hotelId", "", "empty hotelId", null},
                {"email", "not-an-email", "malformed email", null},
                {"startDate", today.minusDays(1).toString(), "start date yesterday", null},
                {"endDate", today.plusDays(2).toString(), "end before start", null},
                {"birthDate", "31-12-2000", "invalid date format", null},
                {"startDate", "not-a-date", "unparseable date", null},
                {"hotelName", "H", "hotelName one character", null},
                {"firstName", "A", "firstName one character", null},
                {"lastName", "B", "lastName one character", null},
                {"lastName", "L".repeat(41), "lastName over UI and BE boundary", null},
                {"startDate", today.toString(), "start date today", 200},
                {"endDate", today.plusDays(30).toString(), "end equals start", null}
        };
    }

    @Test(dataProvider = "invalidBookingProvider")
    public void rejectsInvalidBookingFieldsAndDoesNotSave(String field, Object invalidValue, String caseName,
                                                            Integer expectedStatus) {
        String unique = UUID.randomUUID().toString();
        BookingRequestPayload valid = payload(unique);
        Object body;
        if ("endDate".equals(field) && "end equals start".equals(caseName)) {
            valid.setEndDate(valid.getStartDate());
            body = valid;
        } else {
            body = payloadMap(valid, field, invalidValue);
        }

        int status = expectedStatus == null ? 400 : expectedStatus;
        Response response = RestAssured.given().contentType("application/json").body(body).post(BOOKING_PATH);
        assertEquals(response.getStatusCode(), status, "Unexpected status for " + caseName);
        if (status == 400) {
            assertNotSaved(unique);
        }
    }

    @Test
    public void rejectsNonJsonRequestBody() {
        String unique = UUID.randomUUID().toString();
        Response response = RestAssured.given().contentType("application/json").body("this is not json").post(BOOKING_PATH);
        assertEquals(response.getStatusCode(), 400);
        assertNotSaved(unique);
    }

    @Test
    public void acceptsMinimumNameLengthsMaximumApiLastNameAndOneNightStay() {
        String unique = UUID.randomUUID().toString();
        LocalDate start = LocalDate.now().plusDays(20);
        BookingRequestPayload boundary = payload(unique)
                .setHotelName("HT")
                .setFirstName("FN")
                .setLastName("L".repeat(32))
                .setStartDate(start.toString())
                .setEndDate(start.plusDays(1).toString());
        assertEquals(post(boundary).getStatusCode(), 200);
    }

    @DataProvider(name = "lastNameUnclearLengthProvider")
    public Object[][] lastNameUnclearLengthProvider() {
        return new Object[][]{{33}, {40}};
    }

    // REQUIREMENTS UNCLEAR: BE OpenAPI caps lastName at 32 characters while UI and user story permit 40.
    @Test(dataProvider = "lastNameUnclearLengthProvider", groups = "requirements-unclear",
            description = "REQUIREMENTS UNCLEAR: lastName lengths up to 40 should be accepted per UI requirement")
    public void acceptsLastNameUpToUiLimit(int length) {
        Response response = post(payload(UUID.randomUUID().toString()).setLastName("L".repeat(length)));
        assertEquals(response.getStatusCode(), 200, "Expected requirement's 40-character lastName limit");
    }

    // KNOWN DEFECT: email is required, but the generated @NotNull/@Email validation accepts an empty string.
    @Test(groups = "known-defect", description = "KNOWN DEFECT: empty email should be rejected")
    public void rejectsEmptyEmail() {
        String unique = UUID.randomUUID().toString();
        Response response = post(payload(unique).setEmail(""));
        assertEquals(response.getStatusCode(), 400);
        assertNotSaved(unique);
    }

    // REQUIREMENTS UNCLEAR: Jakarta @Email accepts username@domain; the requirement does not specify a dotted domain.
    @Test(groups = "requirements-unclear",
            description = "REQUIREMENTS UNCLEAR: username@domain is accepted by Jakarta @Email")
    public void acceptsEmailWithoutDottedDomain() {
        Response response = post(payload(UUID.randomUUID().toString()).setEmail("username@domain"));
        assertEquals(response.getStatusCode(), 200);
    }

    // REQUIREMENTS UNCLEAR: UI requires a past birth date, while the BE requirements and OpenAPI do not define this rule.
    @Test(groups = "requirements-unclear",
            description = "REQUIREMENTS UNCLEAR: future birthDate should be rejected per the UI requirement")
    public void testCreateBookingWithBirthDateInFutureRequirementsUnclear() {
        String unique = UUID.randomUUID().toString();
        Response response = post(payload(unique).setBirthDate(LocalDate.now().plusDays(1).toString()));
        assertEquals(response.getStatusCode(), 400, "Expected future birthDate to be rejected per the UI requirement");
        assertNotSaved(unique);
    }

    @DataProvider(name = "guestCountProvider")
    public Object[][] guestCountProvider() {
        return new Object[][]{{1, 200}, {10, 200}, {0, 400}, {-1, 400}, {11, 400}};
    }

    @Test(dataProvider = "guestCountProvider")
    public void validatesGuestCountBoundaries(Integer guestCount, int expectedStatus) {
        String unique = UUID.randomUUID().toString();
        Response response = post(payload(unique).setNumberOfGuests(guestCount));
        assertEquals(response.getStatusCode(), expectedStatus);
        if (expectedStatus == 400) assertNotSaved(unique);
    }

    @Test
    public void rejectsMissingAndTextGuestCount() {
        String unique = UUID.randomUUID().toString();
        assertEquals(RestAssured.given().contentType("application/json")
                .body(payloadMap(payload(unique), "numberOfGuests", null)).post(BOOKING_PATH).getStatusCode(), 400);
        assertNotSaved(unique);

        for (Object invalid : new Object[]{"two"}) {
            String caseId = UUID.randomUUID().toString();
            Response response = RestAssured.given().contentType("application/json")
                    .body(payloadMap(payload(caseId), "numberOfGuests", invalid)).post(BOOKING_PATH);
            assertEquals(response.getStatusCode(), 400, "Expected 400 for numberOfGuests=" + invalid);
            assertNotSaved(caseId);
        }
    }

    // KNOWN DEFECT: Jackson truncates fractional JSON numbers to Integer before Bean Validation sees them.
    @Test(groups = "known-defect",
            description = "KNOWN DEFECT: fractional numberOfGuests must be rejected instead of truncated")
    public void testCreateBookingWithFractionalNumberOfGuestsShouldFailKnownDefect() {
        String unique = UUID.randomUUID().toString();
        Response response = RestAssured.given().contentType("application/json")
                .body(payloadMap(payload(unique), "numberOfGuests", 2.5)).post(BOOKING_PATH);
        assertEquals(response.getStatusCode(), 400);
        assertNotSaved(unique);
    }

    @Test
    public void overlappingBookingReturns409AndIsNotStored() {
        String unique = UUID.randomUUID().toString();
        String firstName = "Conflict" + unique.replace("-", "").substring(0, 10);
        BookingRequestPayload initial = payload(unique).setFirstName(firstName);
        assertEquals(post(initial).getStatusCode(), 200);

        BookingRequestPayload overlap = payload(unique).setFirstName(firstName)
                .setStartDate(LocalDate.parse(initial.getStartDate()).plusDays(2).toString());
        Response response = post(overlap);
        assertEquals(response.getStatusCode(), 409);
        assertTrue(response.getBody().asString().contains("A booking already exists"));
        assertEquals(getByName(firstName).jsonPath().getList("$").size(), 1);
    }

    // REQUIREMENTS UNCLEAR: checkout day is expected to be available for the next check-in under hotel convention.
    @Test(groups = "requirements-unclear",
            description = "REQUIREMENTS UNCLEAR: shared checkout/check-in date should not conflict")
    public void allowsSharedCheckoutAndCheckinDate() {
        String unique = UUID.randomUUID().toString();
        LocalDate start = LocalDate.now().plusDays(20);
        LocalDate end = start.plusDays(3);
        assertEquals(post(payload(unique).setStartDate(start.toString()).setEndDate(end.toString())).getStatusCode(), 200);
        Response next = post(payload(unique).setStartDate(end.toString()).setEndDate(end.plusDays(2).toString()));
        assertEquals(next.getStatusCode(), 200);
    }

    @Test
    public void getBookingNameFilterSupportsEmptyPartialAndNoMatches() {
        String unique = UUID.randomUUID().toString();
        String firstName = "Filter" + unique.replace("-", "").substring(0, 10);
        assertEquals(post(payload(unique).setFirstName(firstName)).getStatusCode(), 200);

        Response all = getByName("");
        assertEquals(all.getStatusCode(), 200);
        assertTrue(all.jsonPath().getList("$").size() >= 1);

        Response partial = getByName(firstName.substring(0, 8));
        assertEquals(partial.getStatusCode(), 200);
        assertTrue(partial.jsonPath().getList("$").stream()
                .anyMatch(item -> ((Map<?, ?>) item).get("firstName").equals(firstName)));

        Response none = getByName("no-such-name-" + UUID.randomUUID());
        assertEquals(none.getStatusCode(), 200);
        assertTrue(none.jsonPath().getList("$").isEmpty());
    }

    private static BookingRequestPayload payload(String unique) {
        return BookingRequestPayload.defaultValidPayload()
                .setFirstName("Qa" + unique.replace("-", "").substring(0, 8))
                .setEmail("qa+" + unique + "@example.com");
    }

    private static Map<String, Object> payloadMap(BookingRequestPayload payload, String field, Object value) {
        Map<String, Object> map = Map.of(
                "hotelId", payload.getHotelId(), "hotelName", payload.getHotelName(),
                "firstName", payload.getFirstName(), "lastName", payload.getLastName(),
                "birthDate", payload.getBirthDate(), "email", payload.getEmail(),
                "startDate", payload.getStartDate(), "endDate", payload.getEndDate(),
                "numberOfGuests", payload.getNumberOfGuests());
        java.util.HashMap<String, Object> mutable = new java.util.HashMap<>(map);
        mutable.put(field, value);
        return mutable;
    }

    private static Response post(BookingRequestPayload payload) {
        return RestAssured.given().contentType("application/json").body(payload).post(BOOKING_PATH);
    }

    private static Response getByName(String name) {
        return RestAssured.given().queryParam("name", name).get(BOOKING_PATH);
    }

    private static void assertNotSaved(String unique) {
        Response response = getByName("Qa" + unique.replace("-", "").substring(0, 8));
        assertEquals(response.getStatusCode(), 200);
        assertTrue(response.jsonPath().getList("$").isEmpty(), "Rejected request must not be stored");
    }
}
