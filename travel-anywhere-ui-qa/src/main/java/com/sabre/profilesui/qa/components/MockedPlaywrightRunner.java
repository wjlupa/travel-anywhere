package com.sabre.profilesui.qa.components;

import com.microsoft.playwright.*;
import com.microsoft.playwright.options.Cookie;
import org.testng.annotations.AfterClass;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.BeforeMethod;

import java.util.List;
import java.util.Map;

/**
 * Base for UI integration tests: only the UI on :3000 is real, Sabre and the BE are mocked with {@code route}.
 * <p>
 * Each test gets a fresh browser context, so routes, cookies and recorded requests never leak between tests.
 * Login is replaced with a fake ATK cookie, because the UI stores the token without verifying it.
 * No BE and no Sabre token are needed.
 */
public abstract class MockedPlaywrightRunner {
    public static final String UI_URL = "http://localhost:3000";
    public static final String SABRE_URL = "https://api-crt.cert.havail.sabre.com";
    public static final String GEO_SEARCH_URL = SABRE_URL + "/v4/geo/search";
    public static final String HOTEL_DETAILS_URL = SABRE_URL + "/v4.0.0/get/hoteldescriptiveinfo";
    public static final String BOOKING_URL = "http://localhost:8080/booking";
    public static final String FAKE_ATK_TOKEN = "fake-atk-token-for-mocked-tests";

    // The UI calls Sabre and the BE from the browser (cross-origin), so mocked responses need CORS headers.
    private static final Map<String, String> CORS_HEADERS = Map.of(
            "Access-Control-Allow-Origin", UI_URL,
            "Access-Control-Allow-Methods", "GET, POST, OPTIONS",
            "Access-Control-Allow-Headers", "Authorization, Content-Type, Accept");

    protected Playwright playwright;
    protected Browser browser;
    protected BrowserContext context;
    protected Page page;

    @BeforeClass(alwaysRun = true)
    public void launchBrowser() {
        playwright = Playwright.create();
        browser = playwright.chromium().launch(new BrowserType.LaunchOptions()
                .setHeadless(!Boolean.getBoolean("headed")));
    }

    @BeforeMethod(alwaysRun = true)
    public void createMockedContext() {
        context = browser.newContext();
        context.addCookies(List.of(new Cookie("atkCookie", FAKE_ATK_TOKEN).setUrl(UI_URL)));
        // Map tiles are not needed for the tests; keep the run independent of OpenStreetMap.
        context.route("https://*.tile.openstreetmap.org/**", Route::abort);
        // Safety net: anything to Sabre or the BE that a test did not mock fails instead of reaching a real service.
        context.route(SABRE_URL + "/**", route -> fulfill(route, 501, "{\"message\":\"not mocked\"}"));
        context.route(BOOKING_URL + "**", route -> fulfill(route, 501, "{\"message\":\"not mocked\"}"));
        page = context.newPage();
    }

    @AfterMethod(alwaysRun = true)
    public void closeContext() {
        if (context != null) {
            context.close();
        }
    }

    @AfterClass(alwaysRun = true)
    public void closeBrowser() {
        if (browser != null) {
            browser.close();
        }
        if (playwright != null) {
            playwright.close();
        }
    }

    /** Fulfills a mocked request with a JSON body and CORS headers. Preflight requests get an empty 204. */
    protected static void fulfill(Route route, int status, String jsonBody) {
        if ("OPTIONS".equals(route.request().method())) {
            route.fulfill(new Route.FulfillOptions().setStatus(204).setHeaders(CORS_HEADERS));
            return;
        }
        route.fulfill(new Route.FulfillOptions()
                .setStatus(status)
                .setHeaders(CORS_HEADERS)
                .setContentType("application/json")
                .setBody(jsonBody));
    }

    /** Same as {@link #fulfill(Route, int, String)}, but with a plain-text body (the BE returns its errors as text). */
    protected static void fulfillText(Route route, int status, String textBody) {
        if ("OPTIONS".equals(route.request().method())) {
            route.fulfill(new Route.FulfillOptions().setStatus(204).setHeaders(CORS_HEADERS));
            return;
        }
        route.fulfill(new Route.FulfillOptions()
                .setStatus(status)
                .setHeaders(CORS_HEADERS)
                .setContentType("text/plain")
                .setBody(textBody));
    }
}
