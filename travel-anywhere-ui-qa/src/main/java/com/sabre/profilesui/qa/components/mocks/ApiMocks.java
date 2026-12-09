package com.sabre.profilesui.qa.components.mocks;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Route;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import static com.sabre.profilesui.qa.components.PlaywrightRunner.UI_URL;

/** Mocki Sabre i BE dla testów integracyjnych UI. */
public class ApiMocks {
    public static final String SABRE_URL = "https://api-crt.cert.havail.sabre.com";
    public static final String GEO_SEARCH_URL = SABRE_URL + "/v4/geo/search";
    public static final String HOTEL_DETAILS_URL = SABRE_URL + "/v4.0.0/get/hoteldescriptiveinfo";
    public static final String BOOKING_URL = "http://localhost:8080/booking";

    public static final List<String> CATEGORIES = List.of("HOTEL", "AIR", "RAIL", "CAR");
    public static final String HOTEL_ID = "100000001";
    public static final String HOTEL_NAME = "Mock Hotel Rynek";

    /** Pola nazwane tak jak w odpowiedzi Sabre, żeby Gson zserializował je bez mapowania. */
    public record Location(String Id, String Name, double Latitude, double Longitude) {
    }

    public record GeoSearchRequest(String category, double latitude, double longitude) {
    }

    public record Booking(String id, String hotelId, String hotelName, String firstName, String lastName,
                          String birthDate, String email, String startDate, String endDate, int numberOfGuests) {
    }

    /** 2 hotele, 1 lotnisko, 1 dworzec, 1 wypożyczalnia samochodów. */
    public static final Map<String, List<Location>> GEO_RESULTS = Map.of(
            "HOTEL", List.of(
                    new Location(HOTEL_ID, HOTEL_NAME, 50.0617, 19.9373),
                    new Location("100000002", "Mock Hotel Wawel", 50.0540, 19.9354)),
            "AIR", List.of(new Location("KRK", "Mock Airport Balice", 50.0777, 19.7848)),
            "RAIL", List.of(new Location("VKR", "Mock Station Glowny", 50.0675, 19.9472)),
            "CAR", List.of(new Location("CAR-1", "Mock Car Rental", 50.0650, 19.9200)));

    private static final Gson GSON = new Gson();
    private static final Map<String, String> CORS_HEADERS = Map.of(
            "Access-Control-Allow-Origin", UI_URL,
            "Access-Control-Allow-Methods", "GET, POST, OPTIONS",
            "Access-Control-Allow-Headers", "Authorization, Content-Type, Accept");

    private final Page page;

    public ApiMocks(Page page) {
        this.page = page;
    }

    /** Żądania, których test nie zamockował, dostają 501 zamiast trafić do prawdziwego Sabre albo BE. */
    public static void blockUnmockedRequests(BrowserContext context) {
        context.route("https://*.tile.openstreetmap.org/**", Route::abort);
        context.route(SABRE_URL + "/**", route -> json(route, 501, "{}"));
        context.route(BOOKING_URL + "**", route -> json(route, 501, "{}"));
    }

    // ---------- Sabre ----------

    /** Odpowiada wynikami z mapy kategoria -> lokalizacje i zapisuje wysłane zapytania. */
    public List<GeoSearchRequest> geoSearch(Map<String, List<Location>> results) {
        List<GeoSearchRequest> requests = new CopyOnWriteArrayList<>();
        page.route(GEO_SEARCH_URL, route -> {
            if (isPreflight(route)) {
                json(route, 204, "");
                return;
            }
            JsonObject geoRef = JsonParser.parseString(route.request().postData()).getAsJsonObject()
                    .getAsJsonObject("GeoSearchRQ").getAsJsonObject("GeoRef");
            JsonObject geoCode = geoRef.getAsJsonObject("GeoCode");
            String category = geoRef.get("Category").getAsString();
            requests.add(new GeoSearchRequest(category,
                    geoCode.get("Latitude").getAsDouble(), geoCode.get("Longitude").getAsDouble()));

            List<Location> locations = results.getOrDefault(category, List.of());
            json(route, 200, GSON.toJson(Map.of("GeoSearchRS",
                    Map.of("GeoSearchResults", Map.of("GeoSearchResult", locations)))));
        });
        return requests;
    }

    public void geoSearchError(int status) {
        page.route(GEO_SEARCH_URL, route -> json(route, status, "{\"message\":\"Mocked Sabre error\"}"));
    }

    public void hotelDetails() {
        page.route(HOTEL_DETAILS_URL, route -> json(route, 200, GSON.toJson(Map.of("GetHotelDescriptiveInfoRS",
                Map.of("HotelDescriptiveInfos", Map.of("HotelDescriptiveInfo",
                        Map.of("HotelInfo", Map.of("HotelName", HOTEL_NAME, "HotelCode", HOTEL_ID))))))));
    }

    // ---------- BE ----------

    /** POST /booking odpowiada stałym statusem i tekstem (BE zwraca tekst, nie JSON). Zwraca wysłane treści. */
    public List<String> bookingPost(int status, String responseText) {
        List<String> sentBodies = new CopyOnWriteArrayList<>();
        page.route(BOOKING_URL, route -> {
            if ("POST".equals(route.request().method())) {
                sentBodies.add(route.request().postData());
            }
            text(route, status, responseText);
        });
        return sentBodies;
    }

    public void bookings(List<Booking> bookings) {
        page.route(BOOKING_URL, route -> json(route, 200, GSON.toJson(bookings)));
    }

    public void bookingsError(int status) {
        page.route(BOOKING_URL, route -> json(route, status, "{\"error\":\"Mocked BE error\"}"));
    }

    public static List<Booking> sampleBookings(int count) {
        List<Booking> bookings = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            LocalDate start = LocalDate.now().plusDays(10L * i);
            bookings.add(new Booking("booking-" + i, "10000000" + i, "Mock Hotel " + i, "Jan", "Kowalski",
                    "1990-01-01", "jan" + i + "@example.com", start.toString(), start.plusDays(2).toString(), 2));
        }
        return bookings;
    }

    // ---------- odpowiedzi z nagłówkami CORS ----------

    private static boolean isPreflight(Route route) {
        return "OPTIONS".equals(route.request().method());
    }

    private static void json(Route route, int status, String body) {
        fulfill(route, status, "application/json", body);
    }

    private static void text(Route route, int status, String body) {
        fulfill(route, status, "text/plain", body);
    }

    private static void fulfill(Route route, int status, String contentType, String body) {
        Route.FulfillOptions options = new Route.FulfillOptions().setHeaders(CORS_HEADERS);
        if (isPreflight(route)) {
            route.fulfill(options.setStatus(204));
        } else {
            route.fulfill(options.setStatus(status).setContentType(contentType).setBody(body));
        }
    }
}
