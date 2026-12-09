package com.sabre.profilesui.qa;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sabre.profilesui.qa.components.MockedPlaywrightRunner;
import com.sabre.profilesui.qa.components.mocks.ApiMocks.Booking;
import com.sabre.profilesui.qa.components.mocks.ApiMocks.GeoSearchRequest;
import com.sabre.profilesui.qa.components.pages.BookingFormPage;
import com.sabre.profilesui.qa.components.pages.BookingsPage;
import com.sabre.profilesui.qa.components.pages.MainPage;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import java.util.List;
import java.util.Map;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static com.sabre.profilesui.qa.components.PlaywrightRunner.UI_URL;
import static com.sabre.profilesui.qa.components.mocks.ApiMocks.*;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

/** Integracyjne UI 1-5 z test-plan.md. Sabre i BE są mockowane w {@link com.sabre.profilesui.qa.components.mocks.ApiMocks}. */
public class MockedUiTests extends MockedPlaywrightRunner {
    private static final double MAP_CENTER_LAT = 50.066767;
    private static final double MAP_CENTER_LNG = 19.911600;
    private static final int ALL_RESULTS = 5;
    private static final String CONFLICT_REASON =
            "A booking already exists for this email within the specified date range.";

    // ---------- 1. Kliknięcie mapy wysyła pozycję do Sabre i pokazuje wyniki ----------

    @Test(description = "Integracyjne UI 1: kliknięcie mapy wysyła pozycję do Sabre i pokazuje wyniki z markerami")
    public void shouldSearchClickedPositionAndShowResults() {
        List<GeoSearchRequest> requests = mocks.geoSearch(GEO_RESULTS);
        MainPage mainPage = new MainPage(page).open().clickOnMap();

        assertThat(mainPage.locations()).hasCount(ALL_RESULTS);
        assertThat(mainPage.resultMarkers()).hasCount(ALL_RESULTS);

        // Wymaganie: jedno zapytanie na każdą kategorię, ze współrzędnymi klikniętego punktu (tu: środek mapy).
        assertEquals(requests.stream().map(GeoSearchRequest::category).sorted().toList(),
                CATEGORIES.stream().sorted().toList());
        for (GeoSearchRequest request : requests) {
            assertEquals(request.latitude(), MAP_CENTER_LAT, 0.001);
            assertEquals(request.longitude(), MAP_CENTER_LNG, 0.001);
        }
    }

    // ---------- 2. Filtr kategorii; przycisk Order tylko dla hoteli ----------

    @DataProvider
    public Object[][] categories() {
        return new Object[][]{{"HOTEL"}, {"AIR"}, {"RAIL"}, {"CAR"}};
    }

    @Test(dataProvider = "categories",
            description = "Integracyjne UI 2: wybrana kategoria pokazuje tylko swoje wyniki, Order tylko dla hoteli")
    public void shouldShowOnlySelectedCategory(String category) {
        mocks.geoSearch(GEO_RESULTS);
        MainPage mainPage = new MainPage(page).open().clickOnMap();
        assertThat(mainPage.locations()).hasCount(ALL_RESULTS);

        mainPage.showOnlyCategory(category);

        String[] expectedNames = GEO_RESULTS.get(category).stream().map(Location::Name).toArray(String[]::new);
        assertThat(mainPage.locationNames()).hasText(expectedNames);
        assertThat(mainPage.resultMarkers()).hasCount(expectedNames.length);
        assertThat(mainPage.orderButtons()).hasCount(category.equals("HOTEL") ? expectedNames.length : 0);
    }

    // ---------- 3. Brak wyników i błąd Sabre ----------

    @Test(description = "Integracyjne UI 3: pusta odpowiedź Sabre pokazuje 'No results found', a nie błąd")
    public void shouldShowNoResultsWhenSabreReturnsNothing() {
        List<GeoSearchRequest> requests = mocks.geoSearch(Map.of());
        MainPage mainPage = new MainPage(page).open().clickOnMap();

        // Ten sam komunikat jest widoczny przed wyszukiwaniem, więc najpierw czekamy na wszystkie zapytania.
        page.waitForCondition(() -> requests.size() == CATEGORIES.size());
        assertThat(mainPage.noResultsMessage()).isVisible();
        assertThat(mainPage.alert()).hasCount(0);
    }

    @Test(description = "Integracyjne UI 3: błąd Sabre pokazuje komunikat z location-search.md")
    public void shouldShowErrorWhenSabreFails() {
        mocks.geoSearchError(500);
        MainPage mainPage = new MainPage(page).open().clickOnMap();

        assertThat(mainPage.alert()).hasText("Failed to fetch locations. You may not be logged in.");
        assertThat(mainPage.locations()).hasCount(0);
    }

    // ---------- 4. Formularz rezerwacji ----------

    @Test(description = "Integracyjne UI 4: niepoprawny formularz nie wysyła POST /booking")
    public void shouldNotSendBookingWhenFormIsInvalid() {
        mocks.hotelDetails();
        List<String> sentBookings = mocks.bookingPost(200, "Booking created successfully with ID: mock");
        BookingFormPage form = new BookingFormPage(page).open(HOTEL_ID);

        Map<String, String> values = BookingFormPage.validValues();
        values.put("Email", "not-an-email");
        values.put("Number Of Guests", "0");
        form.fill(values).submit();

        assertThat(form.fieldError("email")).hasText("Invalid email address");
        assertThat(form.fieldError("numberOfGuests")).hasText("At least one guest is required");
        // Komunikaty są widoczne już po wpisaniu danych, a brak POST nie daje zdarzenia, na które można poczekać.
        // Bez tej pauzy błędnie wysłany POST mógłby nie zdążyć trafić do listy i test przeszedłby mimo defektu.
        page.waitForTimeout(1000);
        assertTrue(sentBookings.isEmpty(), "Nie powinno być POST /booking");
    }

    @Test(description = "Integracyjne UI 4: poprawny formularz wysyła wpisane dane do BE i przechodzi na /bookings")
    public void shouldSendEnteredDataAndOpenBookings() {
        mocks.hotelDetails();
        List<String> sentBookings = mocks.bookingPost(200, "Booking created successfully with ID: mock");
        BookingFormPage form = new BookingFormPage(page).open(HOTEL_ID);

        Map<String, String> values = BookingFormPage.validValues();
        form.fill(values).submit();

        page.waitForURL("**/bookings");
        assertEquals(sentBookings.size(), 1, "Oczekiwany dokładnie jeden POST /booking");
        JsonObject sent = JsonParser.parseString(sentBookings.get(0)).getAsJsonObject();
        assertEquals(sent.get("hotelId").getAsString(), HOTEL_ID);
        assertEquals(sent.get("hotelName").getAsString(), HOTEL_NAME);
        assertEquals(sent.get("email").getAsString(), values.get("Email"));
        // booking-api.yml: startDate w formacie "YYYY-MM-DD", numberOfGuests jako integer.
        assertEquals(sent.get("startDate").getAsString(), values.get("Start Date"));
        assertTrue(sent.get("numberOfGuests").getAsJsonPrimitive().isNumber(), "numberOfGuests powinno być liczbą");
        assertEquals(sent.get("numberOfGuests").getAsInt(), Integer.parseInt(values.get("Number Of Guests")));
    }

    @Test(description = "Integracyjne UI 4: błąd BE pokazuje komunikat i zostawia wpisane dane")
    public void shouldShowErrorAndKeepDataWhenBookingFails() {
        mocks.hotelDetails();
        mocks.bookingPost(409, "409 CONFLICT \"" + CONFLICT_REASON + "\"");
        BookingFormPage form = new BookingFormPage(page).open(HOTEL_ID);

        Map<String, String> values = BookingFormPage.validValues();
        form.fill(values).submit();

        assertThat(form.alert()).containsText("Error during booking creation.");
        assertThat(page).hasURL(UI_URL + "/form/" + HOTEL_ID);
        values.forEach((label, value) -> assertThat(form.field(label)).hasValue(value));
    }

    // REQUIREMENTS UNCLEAR: errors.txt „Przy 400 albo 409 z BE formularz pokazuje ogólny komunikat i gubi powód”.
    // hotel-booking.md nie mówi, co pokazać, gdy zapis się nie uda. Nasza interpretacja: użytkownik widzi powód
    // zwrócony przez BE (np. konflikt dat). UI pokazuje tylko „Error during booking creation.”.
    @Test(groups = "requirements-unclear",
            description = "REQUIREMENTS UNCLEAR: przy 409 użytkownik powinien zobaczyć powód z BE")
    public void shouldShowBackendReasonWhenBookingFails() {
        mocks.hotelDetails();
        mocks.bookingPost(409, "409 CONFLICT \"" + CONFLICT_REASON + "\"");
        BookingFormPage form = new BookingFormPage(page).open(HOTEL_ID);

        form.fill(BookingFormPage.validValues()).submit();

        assertThat(form.alert()).containsText(CONFLICT_REASON);
    }

    // KNOWN DEFECT: errors.txt „Puste pola formularza pokazują "Required" zamiast komunikatów ze schematu”.
    // Puste wymagane pola powinny pokazać komunikaty ze schematu formularza, a pokazują ogólne „Required”.
    @Test(groups = "known-defect",
            description = "KNOWN DEFECT: puste pola powinny pokazać komunikaty ze schematu, a nie 'Required'")
    public void shouldShowSchemaMessagesForEmptyRequiredFields() {
        mocks.hotelDetails();
        BookingFormPage form = new BookingFormPage(page).open(HOTEL_ID);

        form.submit();

        assertThat(form.fieldError("firstName")).hasText("First name is required");
        assertThat(form.fieldError("lastName")).hasText("Last name is required");
        assertThat(form.fieldError("email")).hasText("Invalid email address");
    }

    // ---------- 5. Widok Bookings ----------

    @Test(description = "Integracyjne UI 5: pusta lista rezerwacji pokazuje stan pusty, a nie błąd")
    public void shouldShowEmptyStateWhenThereAreNoBookings() {
        mocks.bookings(List.of());
        BookingsPage bookingsPage = new BookingsPage(page).open();

        assertThat(bookingsPage.alert()).hasText("No bookings found...");
    }

    @Test(description = "Integracyjne UI 5: błąd BE pokazuje komunikat z view-bookings.md")
    public void shouldShowErrorWhenBookingsCannotBeLoaded() {
        mocks.bookingsError(500);
        BookingsPage bookingsPage = new BookingsPage(page).open();

        assertThat(bookingsPage.alert()).hasText("Error! Can't get Bookings!");
    }

    @Test(description = "Integracyjne UI 5: lista pokazuje wszystkie rezerwacje z BE")
    public void shouldShowAllBookings() {
        List<Booking> bookings = sampleBookings(2);
        mocks.bookings(bookings);
        BookingsPage bookingsPage = new BookingsPage(page).open();

        assertThat(bookingsPage.hotelNames()).hasText(bookings.stream().map(Booking::hotelName).toArray(String[]::new));
    }

    // KNOWN DEFECT: errors.txt „Widok Bookings: wiersz dat bez dwukropków wymaganych w formacie”.
    // view-bookings.md: pierwszy wiersz to „From: <startDate> to: <endDate>, for <numberOfGuests> guests”.
    // UI pokazuje „From <startDate> to <endDate>, ...” bez dwukropków.
    @Test(groups = "known-defect",
            description = "KNOWN DEFECT: wiersz dat powinien mieć format 'From: ... to: ..., for N guests'")
    public void shouldShowBookingDatesInRequiredFormat() {
        Booking booking = sampleBookings(1).get(0);
        mocks.bookings(List.of(booking));
        BookingsPage bookingsPage = new BookingsPage(page).open();

        assertThat(bookingsPage.bookings().first().locator("p").first()).hasText("From: " + booking.startDate()
                + " to: " + booking.endDate() + ", for " + booking.numberOfGuests() + " guests");
    }
}
