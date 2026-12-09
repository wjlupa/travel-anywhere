package com.sabre.profilesui.qa;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Request;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.WaitForSelectorState;
import com.sabre.profilesui.qa.components.MockedPlaywrightRunner;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.testng.Assert.*;

/**
 * UI integration tests (test plan: "Integracyjne UI" 1-5). Only the UI on :3000 runs for real;
 * Sabre and the BE are mocked with {@code page.route}, so error and empty states can be triggered on demand.
 * <p>
 * Failing tests are grouped per test-plan.md: {@code known-defect} (confirmed bug, the test asserts the correct
 * behaviour) and {@code requirements-unclear} (the test asserts our interpretation). Each has an entry in errors.txt.
 */
public class MockedUiTests extends MockedPlaywrightRunner {

    /** Map center and zoom from the UI (InitialLocation in data/ConstValues.tsx, zoom in app/page.tsx). */
    private static final double MAP_CENTER_LAT = 50.066767;
    private static final double MAP_CENTER_LNG = 19.911600;
    private static final int MAP_ZOOM = 13;
    /** About 3 px at zoom 13. Leaflet rounds the pixel origin, so the clicked point is not exact. */
    private static final double COORDINATE_TOLERANCE = 0.0006;

    private static final List<String> CATEGORIES = List.of("HOTEL", "AIR", "RAIL", "CAR");

    /** Fixed geo search results per category: 2 hotels, 1 airport, 1 rail station, 3 car rentals. */
    private static final Map<String, List<MockLocation>> GEO_RESULTS = Map.of(
            "HOTEL", List.of(
                    new MockLocation("100000001", "Mock Hotel Rynek", 50.0617, 19.9373, 0.6, "Rynek Glowny 1"),
                    new MockLocation("100000002", "Mock Hotel Wawel", 50.0540, 19.9354, 1.2, "Grodzka 60")),
            "AIR", List.of(
                    new MockLocation("KRK", "Mock Airport Balice", 50.0777, 19.7848, 9.1, null)),
            "RAIL", List.of(
                    new MockLocation("VKR", "Mock Station Glowny", 50.0675, 19.9472, 2.5, null)),
            "CAR", List.of(
                    new MockLocation("CAR-1", "Mock Car Rental One", 50.0650, 19.9200, 0.7, "Pawia 5"),
                    new MockLocation("CAR-2", "Mock Car Rental Two", 50.0700, 19.9000, 0.9, "Lubicz 1"),
                    new MockLocation("CAR-3", "Mock Car Rental Three", 50.0600, 19.9100, 0.8, "Kapelanka 2")));

    /** Results of a second search, different from {@link #GEO_RESULTS}, to check that they replace the first ones. */
    private static final Map<String, List<MockLocation>> SECOND_GEO_RESULTS = Map.of(
            "HOTEL", List.of(new MockLocation("200000001", "Second Search Hotel", 50.0750, 19.8900, 0.4, "Bronowicka 1")),
            "AIR", List.of(),
            "RAIL", List.of(),
            "CAR", List.of(new MockLocation("CAR-9", "Second Search Car Rental", 50.0760, 19.8950, 0.5, null)));

    /** Real Sabre cert bodies (trimmed). */
    private static final String SABRE_500_BODY = """
            {"errorCode":"ERR.GEO_PLATFORM.INTERNAL_ERROR","message":"Error occurred while invoking service",\
            "status":"Incomplete","type":"Application","timeStamp":"2026-12-09T15:56:56Z"}""";
    private static final String SABRE_401_BODY = """
            {"message":"Authentication failed due to invalid credentials","timeStamp":"2026-12-09T15:56:57.043+0000",\
            "type":"Application","status":"Incomplete","errorCode":"ERR.2SG.SEC.INVALID_CREDENTIALS"}""";
    /** Spring Boot's default body for a Bean Validation 400 (no reason in it). */
    private static final String BE_BEAN_VALIDATION_400_BODY =
            "{\"timestamp\":\"2026-12-09T16:00:00.000+00:00\",\"status\":400,\"error\":\"Bad Request\",\"path\":\"/booking\"}";

    private static final String MOCK_HOTEL_ID = "100000001";
    private static final String MOCK_HOTEL_NAME = "Mock Hotel Rynek";

    private record MockLocation(String id, String name, double lat, double lng, double distance, String street) {
    }

    // =============================================================================================
    // 1. Map click sends the clicked position to Sabre and shows the results with markers.
    // =============================================================================================

    @Test(description = "Integracyjne UI 1: map click sends the clicked (off-center) position to Sabre "
            + "and shows results with markers")
    public void shouldSendClickedPositionToSabreAndShowResultsWithMarkers() {
        List<JsonObject> geoRequests = mockGeoSearch(List.of(GEO_RESULTS));
        openMap();

        // Boundary: click away from the map center, so the test proves the clicked point is sent, not the center.
        double[] clicked = clickMapAtOffset(120, -80);
        waitForSearchToFinish(geoRequests, CATEGORIES.size());

        assertSearchRequests(geoRequests, clicked);
        int total = count(GEO_RESULTS);
        assertThat(page.locator(".location")).hasCount(total);
        for (List<MockLocation> locations : GEO_RESULTS.values()) {
            for (MockLocation location : locations) {
                assertThat(page.locator(".location h6", new Page.LocatorOptions().setHasText(location.name())))
                        .isVisible();
            }
        }
        // One icon marker per result, plus one default marker at the clicked point.
        assertThat(categoryMarkers()).hasCount(total);
        assertThat(clickedPointMarker()).hasCount(1);
    }

    @Test(description = "Integracyjne UI 1 (boundary): a second map click replaces results and markers "
            + "instead of adding to them")
    public void shouldReplaceResultsAndMarkerOnSecondMapClick() {
        List<JsonObject> geoRequests = mockGeoSearch(List.of(GEO_RESULTS, SECOND_GEO_RESULTS));
        openMap();
        clickMapAtOffset(120, -80);
        waitForSearchToFinish(geoRequests, CATEGORIES.size());
        assertThat(page.locator(".location")).hasCount(count(GEO_RESULTS));

        double[] secondClick = clickMapAtOffset(-150, 100);
        waitForSearchToFinish(geoRequests, 2 * CATEGORIES.size());

        assertSearchRequests(geoRequests.subList(CATEGORIES.size(), geoRequests.size()), secondClick);
        Locator locations = page.locator(".location");
        assertThat(locations).hasCount(count(SECOND_GEO_RESULTS));
        assertThat(locations.locator("h6")).hasText(new String[]{"Second Search Hotel", "Second Search Car Rental"});
        assertThat(page.getByText("Mock Hotel Rynek")).hasCount(0);
        assertThat(categoryMarkers()).hasCount(count(SECOND_GEO_RESULTS));
        assertThat(clickedPointMarker()).hasCount(1);
    }

    // =============================================================================================
    // 2. Category filter updates the list and the markers; only hotels have the Order button.
    // =============================================================================================

    @DataProvider
    public Object[][] categories() {
        return CATEGORIES.stream().map(category -> new Object[]{category}).toArray(Object[][]::new);
    }

    @Test(dataProvider = "categories",
            description = "Integracyjne UI 2: one category selected shows only its results and markers; "
                    + "Order only for hotels; unchecking and checking again restores the category")
    public void shouldShowOnlySelectedCategoryInListAndOnMap(String category) {
        List<JsonObject> geoRequests = mockGeoSearch(List.of(GEO_RESULTS));
        openMap();
        clickMapAtOffset(0, 0);
        waitForSearchToFinish(geoRequests, CATEGORIES.size());
        assertThat(page.locator(".location")).hasCount(count(GEO_RESULTS));

        for (String other : CATEGORIES) {
            if (!other.equals(category)) {
                categoryCheckbox(other).uncheck();
            }
        }

        List<MockLocation> expected = GEO_RESULTS.get(category);
        Locator locations = page.locator(".location");
        assertThat(locations).hasCount(expected.size());
        assertThat(locations.locator("h6")).hasText(
                expected.stream().map(MockLocation::name).toArray(String[]::new));
        assertThat(locations.locator(".category")).hasText(
                Collections.nCopies(expected.size(), "Category: " + category).toArray(String[]::new));
        assertThat(categoryMarkers()).hasCount(expected.size());
        assertThat(categoryMarkers(category)).hasCount(expected.size());

        // Negative for AIR, RAIL and CAR: no Order button.
        int expectedOrderButtons = "HOTEL".equals(category) ? expected.size() : 0;
        assertThat(orderButtons()).hasCount(expectedOrderButtons);

        // Boundary: unchecking and checking the category again restores its results.
        categoryCheckbox(category).uncheck();
        assertThat(locations).hasCount(0);
        assertThat(categoryMarkers()).hasCount(0);
        categoryCheckbox(category).check();
        assertThat(locations).hasCount(expected.size());
        assertThat(categoryMarkers()).hasCount(expected.size());
    }

    @Test(description = "Integracyjne UI 2 (boundary): all categories unchecked leaves no results in the list "
            + "and on the map")
    public void shouldShowNothingWhenAllCategoriesAreUnchecked() {
        List<JsonObject> geoRequests = mockGeoSearch(List.of(GEO_RESULTS));
        openMap();
        clickMapAtOffset(0, 0);
        waitForSearchToFinish(geoRequests, CATEGORIES.size());

        CATEGORIES.forEach(category -> categoryCheckbox(category).uncheck());

        assertThat(page.locator(".location")).hasCount(0);
        assertThat(categoryMarkers()).hasCount(0);
        assertThat(orderButtons()).hasCount(0);
        // The clicked point stays marked, it is not a result.
        assertThat(clickedPointMarker()).hasCount(1);

        CATEGORIES.forEach(category -> categoryCheckbox(category).check());
        assertThat(page.locator(".location")).hasCount(count(GEO_RESULTS));
    }

    @Test(description = "Integracyjne UI 2 (boundary): a category without results shows an empty list, "
            + "other categories are not affected")
    public void shouldShowEmptyListForCategoryWithoutResults() {
        Map<String, List<MockLocation>> noRail = new HashMap<>(GEO_RESULTS);
        noRail.put("RAIL", List.of());
        List<JsonObject> geoRequests = mockGeoSearch(List.of(noRail));
        openMap();
        clickMapAtOffset(0, 0);
        waitForSearchToFinish(geoRequests, CATEGORIES.size());
        assertThat(page.locator(".location")).hasCount(count(noRail));

        CATEGORIES.stream().filter(category -> !category.equals("RAIL"))
                .forEach(category -> categoryCheckbox(category).uncheck());

        assertThat(page.locator(".location")).hasCount(0);
        assertThat(categoryMarkers()).hasCount(0);
        assertThat(alerts()).hasCount(0);

        categoryCheckbox("HOTEL").check();
        assertThat(page.locator(".location")).hasCount(GEO_RESULTS.get("HOTEL").size());
    }

    // =============================================================================================
    // 3. Empty Sabre response shows "No results found...", a Sabre error shows an error message.
    // =============================================================================================

    @Test(description = "Integracyjne UI 3 (boundary): empty Sabre response (GeoSearchResult: []) shows "
            + "'No results found', not an error")
    public void shouldShowNoResultsWhenSabreReturnsNothing() {
        Map<String, List<MockLocation>> empty = new HashMap<>();
        CATEGORIES.forEach(category -> empty.put(category, List.of()));
        List<JsonObject> geoRequests = mockGeoSearch(List.of(empty));
        openMap();

        clickMapAtOffset(0, 0);
        waitForSearchToFinish(geoRequests, CATEGORIES.size());

        // The same panel is shown before any search, so first make sure all four searches really happened.
        assertEquals(geoRequests.size(), CATEGORIES.size(), "One Sabre request per category");
        assertThat(page.getByText("No results found. Click on map to select different location.")).isVisible();
        assertThat(page.locator(".location")).hasCount(0);
        assertThat(categoryMarkers()).hasCount(0);
        assertThat(alerts()).hasCount(0);
    }

    @DataProvider
    public Object[][] sabreErrors() {
        return new Object[][]{
                {500, SABRE_500_BODY},
                {401, SABRE_401_BODY},
        };
    }

    @Test(dataProvider = "sabreErrors",
            description = "Integracyjne UI 3 (negative): Sabre 500 or 401 shows the error message from "
                    + "location-search.md instead of results")
    public void shouldShowErrorWhenSabreFails(int status, String body) {
        List<String> geoRequests = new CopyOnWriteArrayList<>();
        page.route(GEO_SEARCH_URL, route -> {
            if (!"OPTIONS".equals(route.request().method())) {
                geoRequests.add(route.request().postData());
            }
            fulfill(route, status, body);
        });
        openMap();

        clickMapAtOffset(0, 0);

        assertThat(alerts()).hasText("Failed to fetch locations. You may not be logged in.");
        assertFalse(geoRequests.isEmpty(), "Sabre was called");
        assertThat(page.locator(".location")).hasCount(0);
        assertThat(categoryMarkers()).hasCount(0);
    }

    // =============================================================================================
    // 4. An invalid form sends no POST; a BE error shows a message and keeps the entered data.
    // =============================================================================================

    @Test(description = "Integracyjne UI 4 (negative): invalid booking form does not send POST /booking "
            + "and keeps the entered data")
    public void shouldNotSendBookingWhenFormIsInvalid() {
        mockHotelDetails();
        List<Request> bookingPosts = mockBookingPost(200, "Booking created successfully with ID: mock");
        openBookingForm();

        Map<String, String> values = validFormValues();
        values.put("Email", "not-an-email");
        values.put("Number Of Guests", "0");
        fillBookingForm(values);
        submitButton().click();

        assertThat(page.locator(".emailGroup .invalid-feedback")).hasText("Invalid email address");
        assertThat(page.locator(".numberOfGuestsGroup .invalid-feedback")).hasText("At least one guest is required");
        assertNoBookingPost(bookingPosts);
        assertFormKeeps(values);
    }

    @DataProvider
    public Object[][] bookingErrors() {
        return new Object[][]{
                {400, "400 BAD_REQUEST \"End date must be after start date\""},
                {409, "409 CONFLICT \"A booking already exists for this email within the specified date range.\""},
        };
    }

    @Test(dataProvider = "bookingErrors",
            description = "Integracyjne UI 4 (negative): BE 400 or 409 shows an error alert and keeps the entered data")
    public void shouldShowErrorAndKeepDataWhenBookingFails(int status, String body) {
        mockHotelDetails();
        List<Request> bookingPosts = mockBookingPost(status, body);
        openBookingForm();

        Map<String, String> values = validFormValues();
        fillBookingForm(values);
        submitButton().click();

        assertThat(alerts()).containsText("Error during booking creation.");
        assertEquals(bookingPosts.size(), 1, "Exactly one POST /booking");
        JsonObject sent = JsonParser.parseString(bookingPosts.get(0).postData()).getAsJsonObject();
        assertEquals(sent.get("hotelId").getAsString(), MOCK_HOTEL_ID);
        assertEquals(sent.get("hotelName").getAsString(), MOCK_HOTEL_NAME);
        assertEquals(sent.get("email").getAsString(), values.get("Email"));
        assertEquals(sent.get("numberOfGuests").getAsInt(), Integer.parseInt(values.get("Number Of Guests")));
        assertFormKeeps(values);
    }

    // REQUIREMENTS UNCLEAR: errors.txt "Przy 400 albo 409 z BE formularz pokazuje ogólny komunikat i gubi powód".
    // hotel-booking.md does not say what to show when saving fails. Our interpretation: the user sees the reason
    // returned by the BE (e.g. the date conflict). The UI shows only "Error during booking creation.".
    @Test(dataProvider = "bookingErrors", groups = "requirements-unclear",
            description = "REQUIREMENTS UNCLEAR: BE 400/409 reason should be shown to the user "
                    + "(errors.txt: 'Przy 400 albo 409 z BE formularz pokazuje ogólny komunikat i gubi powód')")
    public void shouldShowBackendReasonWhenBookingFails(int status, String body) {
        mockHotelDetails();
        mockBookingPost(status, body);
        openBookingForm();

        fillBookingForm(validFormValues());
        submitButton().click();

        String reason = body.substring(body.indexOf('"') + 1, body.lastIndexOf('"'));
        assertThat(alerts()).containsText(reason);
    }

    // KNOWN DEFECT: errors.txt "Puste pola formularza pokazują "Required" zamiast komunikatów ze schematu".
    // Formik turns '' into undefined before Zod validation, so the schema's own messages never appear.
    @Test(groups = "known-defect",
            description = "KNOWN DEFECT: empty form should show the schema messages, not 'Required' "
                    + "(errors.txt: 'Puste pola formularza pokazują \"Required\" zamiast komunikatów ze schematu')")
    public void shouldShowSchemaMessagesForEmptyRequiredFields() {
        mockHotelDetails();
        List<Request> bookingPosts = mockBookingPost(200, "Booking created successfully with ID: mock");
        openBookingForm();

        submitButton().click();

        assertThat(page.locator(".firstNameGroup .invalid-feedback")).hasText("First name is required");
        assertThat(page.locator(".lastNameGroup .invalid-feedback")).hasText("Last name is required");
        assertThat(page.locator(".emailGroup .invalid-feedback")).hasText("Invalid email address");
        assertNoBookingPost(bookingPosts);
    }

    @Test(description = "Integracyjne UI 4 (boundary): names at the BE limits (first name 2 characters, "
            + "last name 32 characters) are booked")
    public void shouldBookNamesAtBackendLimits() {
        mockHotelDetails();
        List<JsonObject> created = mockRealisticBookingBackend();
        openBookingForm();

        Map<String, String> values = validFormValues();
        values.put("First name", "Jo");
        values.put("Last name", "K".repeat(32));
        fillBookingForm(values);
        submitButton().click();

        page.waitForURL("**/bookings");
        assertEquals(created.size(), 1);
        assertEquals(created.get(0).get("lastName").getAsString(), "K".repeat(32));
        assertThat(page.locator(".hotelName")).hasText(MOCK_HOTEL_NAME);
    }

    @DataProvider
    public Object[][] lastNamesLongerThanBackendLimit() {
        return new Object[][]{{33}, {40}};
    }

    // REQUIREMENTS UNCLEAR: errors.txt "Maksymalna długość nazwiska: 40 w wymaganiu i UI, 32 w specyfikacji BE".
    // hotel-booking.md allows 40 characters, booking-api.yml only 32. Our interpretation: the requirement (40) wins,
    // so the booking is accepted. The BE mock applies booking-api.yml (maxLength 32), as the real BE does.
    @Test(dataProvider = "lastNamesLongerThanBackendLimit", groups = "requirements-unclear",
            description = "REQUIREMENTS UNCLEAR: last name of 33-40 characters passes the UI and should be booked "
                    + "(errors.txt: 'Maksymalna długość nazwiska: 40 w wymaganiu i UI, 32 w specyfikacji BE')")
    public void shouldBookLastNameLongerThanBackendLimit(int length) {
        mockHotelDetails();
        List<Request> bookingPosts = new CopyOnWriteArrayList<>();
        mockRealisticBookingBackend(bookingPosts);
        openBookingForm();

        Map<String, String> values = validFormValues();
        values.put("Last name", "K".repeat(length));
        fillBookingForm(values);
        submitButton().click();

        page.waitForCondition(() -> !bookingPosts.isEmpty());
        assertThat(page).hasURL(UI_URL + "/bookings");
    }

    @DataProvider
    public Object[][] oneLetterNames() {
        return new Object[][]{{"First name"}, {"Last name"}};
    }

    // REQUIREMENTS UNCLEAR: errors.txt "Minimalna długość imienia i nazwiska: 1 w UI, 2 w specyfikacji BE".
    // Our interpretation: UI and BE should apply the same rule, so a 1-letter name is either rejected in the form
    // (field marked invalid, no POST) or booked. Now the UI lets it through and the BE (mocked per
    // booking-api.yml, minLength 2) rejects it with a generic 400.
    @Test(dataProvider = "oneLetterNames", groups = "requirements-unclear",
            description = "REQUIREMENTS UNCLEAR: 1-letter name should be rejected by the form or booked, not fail "
                    + "after submit (errors.txt: 'Minimalna długość imienia i nazwiska: 1 w UI, 2 w specyfikacji BE')")
    public void shouldHandleOneLetterNameConsistently(String field) {
        mockHotelDetails();
        List<Request> bookingPosts = new CopyOnWriteArrayList<>();
        mockRealisticBookingBackend(bookingPosts);
        openBookingForm();

        Map<String, String> values = validFormValues();
        values.put(field, "J");
        fillBookingForm(values);
        submitButton().click();

        // Give the form time to either validate or submit and navigate.
        page.waitForTimeout(1500);
        boolean rejectedByForm = bookingPosts.isEmpty()
                && formField(field).evaluate("el => el.classList.contains('is-invalid')").equals(Boolean.TRUE);
        boolean booked = page.url().endsWith("/bookings");
        assertTrue(rejectedByForm || booked, "1-letter " + field + ": form accepted it (POST sent: "
                + !bookingPosts.isEmpty() + "), but the booking was not created. Page: " + page.url()
                + ", alert: " + (alerts().count() > 0 ? alerts().first().textContent() : "none"));
    }

    // KNOWN DEFECT: errors.txt "Formularz UI odrzuca dzisiejszą datę startu, którą BE i wymaganie dopuszczają".
    // hotel-booking.md: Start Date "cannot be in the past", the BE accepts today. The form rejects it with
    // "Start date cannot be in the past", so no POST is sent.
    @Test(groups = "known-defect",
            description = "KNOWN DEFECT: start date today should be accepted by the form and booked "
                    + "(errors.txt: 'Formularz UI odrzuca dzisiejszą datę startu, którą BE i wymaganie dopuszczają')")
    public void shouldBookStartDateToday() {
        mockHotelDetails();
        List<Request> bookingPosts = new CopyOnWriteArrayList<>();
        mockRealisticBookingBackend(bookingPosts);
        openBookingForm();

        Map<String, String> values = validFormValues();
        values.put("Start Date", LocalDate.now().toString());
        values.put("End Date", LocalDate.now().plusDays(1).toString());
        fillBookingForm(values);
        submitButton().click();

        assertThat(page.locator(".startDateGroup .invalid-feedback")).not().isVisible();
        page.waitForURL("**/bookings");
        assertEquals(bookingPosts.size(), 1, "POST /booking sent");
    }

    // =============================================================================================
    // 5. Bookings view: empty list shows the empty state, a BE error shows a message.
    // =============================================================================================

    @Test(description = "Integracyjne UI 5 (boundary): empty bookings list [] shows the empty state, not an error")
    public void shouldShowEmptyStateWhenThereAreNoBookings() {
        page.route(BOOKING_URL, route -> fulfill(route, 200, "[]"));

        page.navigate(UI_URL + "/bookings");

        assertThat(alerts()).hasText("No bookings found...");
        assertThat(alerts()).not().hasClass(Pattern.compile(".*alert-danger.*"));
        assertThat(page.locator(".hotelName")).hasCount(0);
    }

    @Test(description = "Integracyjne UI 5 (negative): BE 500 on the bookings list shows the error message")
    public void shouldShowErrorWhenBookingsReturnServerError() {
        page.route(BOOKING_URL, route -> fulfill(route, 500,
                "{\"status\":500,\"error\":\"Internal Server Error\",\"path\":\"/booking\"}"));

        page.navigate(UI_URL + "/bookings");

        assertThat(alerts()).hasText("Error! Can't get Bookings!");
        assertThat(page.locator(".hotelName")).hasCount(0);
    }

    @Test(description = "Integracyjne UI 5 (negative): BE not responding shows the error message")
    public void shouldShowErrorWhenBackendDoesNotRespond() {
        page.route(BOOKING_URL, route -> route.abort("connectionrefused"));

        page.navigate(UI_URL + "/bookings");

        assertThat(alerts()).hasText("Error! Can't get Bookings!");
        assertThat(page.locator(".hotelName")).hasCount(0);
    }

    @DataProvider
    public Object[][] bookingListSizes() {
        return new Object[][]{{1}, {3}};
    }

    @Test(dataProvider = "bookingListSizes",
            description = "Integracyjne UI 5 (boundary): one booking and many bookings are all rendered")
    public void shouldRenderEveryBooking(int size) {
        List<JsonObject> bookings = sampleBookings(size);
        page.route(BOOKING_URL, route -> fulfill(route, 200, toJsonArray(bookings)));

        page.navigate(UI_URL + "/bookings");

        Locator items = page.locator(".list-group-item");
        assertThat(items).hasCount(size);
        for (int i = 0; i < size; i++) {
            JsonObject booking = bookings.get(i);
            Locator item = items.nth(i);
            assertThat(item.locator(".hotelName")).hasText(booking.get("hotelName").getAsString());
            assertThat(item).containsText(booking.get("startDate").getAsString());
            assertThat(item).containsText(booking.get("endDate").getAsString());
            assertThat(item).containsText("for " + booking.get("numberOfGuests").getAsInt() + " guests");
            assertThat(item.locator("p").nth(1)).hasText("Booked by " + booking.get("firstName").getAsString() + " "
                    + booking.get("lastName").getAsString() + ", email: " + booking.get("email").getAsString());
        }
        assertThat(alerts()).hasCount(0);
    }

    // KNOWN DEFECT: errors.txt "Widok Bookings: wiersz dat bez dwukropków wymaganych w formacie".
    // view-bookings.md: Row 1 is "From: <startDate> to: <endDate>, for <numberOfGuests> guests".
    // The UI renders "From <startDate> to <endDate>, ..." without the colons.
    @Test(groups = "known-defect",
            description = "KNOWN DEFECT: booking Row 1 should match 'From: <startDate> to: <endDate>, for <n> guests' "
                    + "(errors.txt: 'Widok Bookings: wiersz dat bez dwukropków wymaganych w formacie')")
    public void shouldRenderBookingDatesInRequiredFormat() {
        JsonObject booking = sampleBookings(1).get(0);
        page.route(BOOKING_URL, route -> fulfill(route, 200, toJsonArray(List.of(booking))));

        page.navigate(UI_URL + "/bookings");

        assertThat(page.locator(".list-group-item p").first()).hasText("From: " + booking.get("startDate").getAsString()
                + " to: " + booking.get("endDate").getAsString() + ", for "
                + booking.get("numberOfGuests").getAsInt() + " guests");
    }

    // =============================================================================================
    // Helpers
    // =============================================================================================

    private void openMap() {
        page.navigate(UI_URL);
        page.locator(".leaflet-container").waitFor();
    }

    /**
     * Clicks the map at an offset (in pixels) from its center and returns the expected [lat, lng] of that point,
     * computed with the same Web Mercator projection Leaflet uses. The map is not moved between clicks.
     */
    private double[] clickMapAtOffset(int dx, int dy) {
        Locator map = page.locator(".leaflet-container");
        @SuppressWarnings("unchecked")
        Map<String, Number> size = (Map<String, Number>) map.evaluate(
                "el => ({width: el.clientWidth, height: el.clientHeight})");
        double x = size.get("width").doubleValue() / 2 + dx;
        double y = size.get("height").doubleValue() / 2 + dy;
        map.click(new Locator.ClickOptions().setPosition(x, y));

        double scale = 256 * Math.pow(2, MAP_ZOOM);
        double lng = MAP_CENTER_LNG + dx * 360.0 / scale;
        double latRad = Math.toRadians(MAP_CENTER_LAT);
        double centerY = (1 - Math.log(Math.tan(latRad) + 1 / Math.cos(latRad)) / Math.PI) / 2 * scale;
        double lat = Math.toDegrees(Math.atan(Math.sinh(Math.PI * (1 - 2 * (centerY + dy) / scale))));
        return new double[]{lat, lng};
    }

    /** The UI asks Sabre once per category, one after another, and shows a spinner meanwhile. */
    private void waitForSearchToFinish(List<JsonObject> geoRequests, int expectedRequests) {
        page.waitForCondition(() -> geoRequests.size() >= expectedRequests);
        page.locator(".spinner-border").waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.DETACHED));
    }

    /** One request per category, each with the clicked coordinates, radius 50 KM. */
    private static void assertSearchRequests(List<JsonObject> geoRequests, double[] clicked) {
        assertEquals(geoRequests.size(), CATEGORIES.size(), "One Sabre request per category");
        List<String> requestedCategories = new ArrayList<>();
        for (JsonObject request : geoRequests) {
            JsonObject geoRef = request.getAsJsonObject("GeoSearchRQ").getAsJsonObject("GeoRef");
            JsonObject geoCode = geoRef.getAsJsonObject("GeoCode");
            requestedCategories.add(geoRef.get("Category").getAsString());
            assertEquals(geoCode.get("Latitude").getAsDouble(), clicked[0], COORDINATE_TOLERANCE, "Latitude");
            assertEquals(geoCode.get("Longitude").getAsDouble(), clicked[1], COORDINATE_TOLERANCE, "Longitude");
            assertEquals(geoRef.get("Radius").getAsInt(), 50);
            assertEquals(geoRef.get("UOM").getAsString(), "KM");
        }
        assertEquals(new HashSet<>(requestedCategories), new HashSet<>(CATEGORIES), "Requested categories");
    }

    private static int count(Map<String, List<MockLocation>> results) {
        return results.values().stream().mapToInt(List::size).sum();
    }

    private Locator categoryCheckbox(String category) {
        return page.locator("input[name=\"" + category.toLowerCase() + "\"]");
    }

    private Locator orderButtons() {
        return page.locator(".location").getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Order"));
    }

    /**
     * Bootstrap alerts shown by the app. Not getByRole(ALERT): Next.js adds its own empty role="alert"
     * route announcer to every page.
     */
    private Locator alerts() {
        return page.locator(".alert");
    }

    /** Markers with a category icon, i.e. results; the default marker at the clicked point is excluded. */
    private Locator categoryMarkers() {
        return page.locator("img.leaflet-marker-icon[src$=\".svg\"]");
    }

    private Locator categoryMarkers(String category) {
        String icon = Map.of("HOTEL", "/hotel.svg", "AIR", "/airplane.svg", "RAIL", "/train.svg",
                "CAR", "/car-rental.svg").get(category);
        return page.locator("img.leaflet-marker-icon[src=\"" + icon + "\"]");
    }

    /** The default Leaflet marker the UI puts at the clicked point. */
    private Locator clickedPointMarker() {
        return page.locator("img.leaflet-marker-icon:not([src$=\".svg\"])");
    }

    /**
     * Mocks Sabre geo search and records request bodies. The n-th search (one map click = one request per
     * category) is answered from the n-th map of results; later searches reuse the last one.
     */
    private List<JsonObject> mockGeoSearch(List<Map<String, List<MockLocation>>> resultsPerSearch) {
        List<JsonObject> requests = new CopyOnWriteArrayList<>();
        page.route(GEO_SEARCH_URL, route -> {
            if ("OPTIONS".equals(route.request().method())) {
                fulfill(route, 204, "");
                return;
            }
            JsonObject body = JsonParser.parseString(route.request().postData()).getAsJsonObject();
            JsonObject geoRef = body.getAsJsonObject("GeoSearchRQ").getAsJsonObject("GeoRef");
            String category = geoRef.get("Category").getAsString();
            int search = Math.min(requests.size() / CATEGORIES.size(), resultsPerSearch.size() - 1);
            requests.add(body);
            fulfill(route, 200, geoSearchResponse(category, geoRef.getAsJsonObject("GeoCode"),
                    resultsPerSearch.get(search).getOrDefault(category, List.of())));
        });
        return requests;
    }

    /** Shape copied from a real Sabre cert /v4/geo/search response (trimmed). */
    private static String geoSearchResponse(String category, JsonObject geoCode, List<MockLocation> results) {
        String items = results.stream().map(location -> String.format(Locale.ROOT, """
                        {"Distance":%s,"Direction":"W","Latitude":%s,"Longitude":%s,"Name":"%s","Id":"%s",%s\
                        "City":"Krakow","Country":"PL","ConfidenceFactor":1}""",
                location.distance(), location.lat(), location.lng(), location.name(), location.id(),
                location.street() == null ? "" : "\"Street\":\"" + location.street() + "\","))
                .collect(Collectors.joining(","));
        return String.format(Locale.ROOT, """
                        {"GeoSearchRS":{"ApplicationResults":{"status":"Complete"},\
                        "GeoSearchResults":{"Radius":50.0,"UOM":"KM","Category":"%s","Latitude":%s,"Longitude":%s,\
                        "Offset":1,"GeoSearchResult":[%s]}}}""",
                category, geoCode.get("Latitude"), geoCode.get("Longitude"), items);
    }

    /** Shape copied from a real Sabre cert hoteldescriptiveinfo response (trimmed). */
    private void mockHotelDetails() {
        page.route(HOTEL_DETAILS_URL, route -> fulfill(route, 200, """
                {"GetHotelDescriptiveInfoRS":{"ApplicationResults":{"status":"Complete"},
                 "HotelDescriptiveInfos":{"HotelDescriptiveInfo":{
                  "HotelInfo":{"HotelName":"%s","HotelCode":"%s","CodeContext":"GLOBAL"},
                  "LocationInfo":{"Latitude":50.0617,"Longitude":19.9373,
                   "Address":{"AddressLine1":"Rynek Glowny 1","CityName":{"CityCode":"KRK","value":"Krakow"},
                    "PostalCode":"31-042","CountryName":{"Code":"PL","value":"Poland"}},
                   "Contact":{"Phone":"48-123456789"}},
                  "Amenities":{"Amenity":[{"Code":223,"Description":"Internet services"},
                   {"Code":312,"Description":"Smoke-free property"}]},
                  "Descriptions":{"Description":[{"Text":{"value":"Mocked hotel description."}}]}}}}}"""
                .formatted(MOCK_HOTEL_NAME, MOCK_HOTEL_ID)));
    }

    /** Mocks POST /booking with a fixed status and plain-text body (as the BE does) and records the requests. */
    private List<Request> mockBookingPost(int status, String body) {
        List<Request> posts = new CopyOnWriteArrayList<>();
        page.route(BOOKING_URL, route -> {
            if ("POST".equals(route.request().method())) {
                posts.add(route.request());
            }
            fulfillText(route, status, body);
        });
        return posts;
    }

    private List<JsonObject> mockRealisticBookingBackend() {
        return mockRealisticBookingBackend(new CopyOnWriteArrayList<>());
    }

    /**
     * A BE mock that applies the same rules as the real BE: booking-api.yml (firstName/lastName/hotelName
     * minLength 2, lastName maxLength 32, guests 1-10; generic 400 body) and BookingValidator (start today or
     * later, end after start; 400 with a reason). Accepted bookings are returned by GET /booking.
     * Used for the UI-vs-BE boundaries of Integracyjne UI 4.
     */
    private List<JsonObject> mockRealisticBookingBackend(List<Request> posts) {
        List<JsonObject> created = new CopyOnWriteArrayList<>();
        page.route(BOOKING_URL, route -> {
            String method = route.request().method();
            if ("GET".equals(method)) {
                fulfill(route, 200, toJsonArray(created));
                return;
            }
            if (!"POST".equals(method)) {
                fulfill(route, 204, "");
                return;
            }
            posts.add(route.request());
            JsonObject booking = JsonParser.parseString(route.request().postData()).getAsJsonObject();
            String firstName = booking.get("firstName").getAsString();
            String lastName = booking.get("lastName").getAsString();
            String hotelName = booking.get("hotelName").getAsString();
            int guests = booking.get("numberOfGuests").getAsInt();
            if (firstName.length() < 2 || lastName.length() < 2 || lastName.length() > 32 || hotelName.length() < 2
                    || guests < 1 || guests > 10) {
                fulfill(route, 400, BE_BEAN_VALIDATION_400_BODY);
                return;
            }
            LocalDate start = LocalDate.parse(booking.get("startDate").getAsString().substring(0, 10));
            LocalDate end = LocalDate.parse(booking.get("endDate").getAsString().substring(0, 10));
            if (start.isBefore(LocalDate.now())) {
                fulfillText(route, 400, "400 BAD_REQUEST \"Start date must be today or in the future\"");
                return;
            }
            if (!end.isAfter(start)) {
                fulfillText(route, 400, "400 BAD_REQUEST \"End date must be after start date\"");
                return;
            }
            String id = UUID.randomUUID().toString();
            booking.addProperty("id", id);
            created.add(booking);
            fulfillText(route, 200, "Booking created successfully with ID: " + id);
        });
        return created;
    }

    private static List<JsonObject> sampleBookings(int size) {
        List<JsonObject> bookings = new ArrayList<>();
        for (int i = 1; i <= size; i++) {
            JsonObject booking = new JsonObject();
            booking.addProperty("id", "booking-" + i);
            booking.addProperty("hotelId", "10000000" + i);
            booking.addProperty("hotelName", "Mock Hotel " + i);
            booking.addProperty("firstName", "Jan" + i);
            booking.addProperty("lastName", "Kowalski" + i);
            booking.addProperty("birthDate", "1990-01-0" + i);
            booking.addProperty("email", "jan" + i + "@example.com");
            booking.addProperty("startDate", LocalDate.now().plusDays(10L * i).toString());
            booking.addProperty("endDate", LocalDate.now().plusDays(10L * i + 2).toString());
            booking.addProperty("numberOfGuests", i + 1);
            bookings.add(booking);
        }
        return bookings;
    }

    private static String toJsonArray(List<JsonObject> items) {
        JsonArray array = new JsonArray();
        items.forEach(array::add);
        return array.toString();
    }

    private void openBookingForm() {
        page.navigate(UI_URL + "/form/" + MOCK_HOTEL_ID);
        assertThat(page.locator(".hotelName")).hasText(MOCK_HOTEL_NAME);
    }

    /** Valid values keyed by field label, with dates relative to today. LinkedHashMap keeps the fill order. */
    private static Map<String, String> validFormValues() {
        LocalDate today = LocalDate.now();
        Map<String, String> values = new LinkedHashMap<>();
        values.put("First name", "Jan");
        values.put("Last name", "Kowalski");
        values.put("Birth Date", "1990-05-15");
        values.put("Email", "qa+" + UUID.randomUUID() + "@example.com");
        values.put("Start Date", today.plusDays(30).toString());
        values.put("End Date", today.plusDays(35).toString());
        values.put("Number Of Guests", "2");
        return values;
    }

    private void fillBookingForm(Map<String, String> values) {
        values.forEach((label, value) -> formField(label).fill(value));
    }

    private Locator formField(String label) {
        return page.getByLabel(label, new Page.GetByLabelOptions().setExact(true));
    }

    private Locator submitButton() {
        return page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Submit"));
    }

    /** Absence of a request can only be checked after a while; Formik validates before it would submit. */
    private void assertNoBookingPost(List<Request> bookingPosts) {
        page.waitForTimeout(1000);
        assertTrue(bookingPosts.isEmpty(), "No POST /booking expected, but got " + bookingPosts.size());
    }

    /** After an error the entered values stay in the fields and the page does not change. */
    private void assertFormKeeps(Map<String, String> values) {
        assertThat(page).hasURL(UI_URL + "/form/" + MOCK_HOTEL_ID);
        for (Map.Entry<String, String> field : values.entrySet()) {
            assertThat(formField(field.getKey())).hasValue(field.getValue());
        }
    }
}
