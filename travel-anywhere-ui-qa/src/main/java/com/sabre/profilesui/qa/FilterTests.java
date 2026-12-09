package com.sabre.profilesui.qa;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.assertions.LocatorAssertions;
import com.microsoft.playwright.options.AriaRole;
import com.sabre.profilesui.qa.components.LocationList;
import com.sabre.profilesui.qa.components.PlaywrightRunner;
import com.sabre.profilesui.qa.components.pages.MainPage;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.testng.Assert.assertTrue;

public class FilterTests extends PlaywrightRunner {
    private MainPage mainPage;

    @BeforeMethod
    public void searchLocationsFromMap() {
        mainPage = new MainPage(page);
        mainPage.open().clickOnMap().waitForLocations();
    }

    private void assertOnlyCategory(String category, boolean hasOrderButton) {
        LocationList locations = mainPage.getLocationList();
        for (Locator location : locations) {
            assertThat(location.locator(".category")).hasText("Category: " + category);
            if (hasOrderButton) {
                assertThat(location.locator(".btn")).isVisible();
            } else {
                assertThat(location.locator(".btn")).isHidden();
            }
        }
    }

    @Test
    public void shouldShowOnlyHotels() {
        page.locator("input[name=\"air\"]").uncheck();
        page.locator("input[name=\"rail\"]").uncheck();
        page.locator("input[name=\"car\"]").uncheck();
        assertOnlyCategory("HOTEL", true);
    }

    @Test(description = "E2E 2: search, filter to hotels, Order opens the form of the selected hotel")
    public void shouldOpenReservationFormOfSelectedHotel() {
        page.locator("input[name=\"air\"]").uncheck();
        page.locator("input[name=\"rail\"]").uncheck();
        page.locator("input[name=\"car\"]").uncheck();
        assertOnlyCategory("HOTEL", true);

        // Pick the second hotel (when there is one), so the test proves Order follows the chosen card, not the first.
        LocationList locations = mainPage.getLocationList();
        assertTrue(locations.size() > 0, "Sabre returned no hotels near the clicked point");
        Locator hotel = locations.get(Math.min(1, locations.size() - 1));
        // Geo search names may contain extra or non-breaking spaces, so whitespace is normalized.
        String hotelName = hotel.locator("h6").textContent().replaceAll("[\\s\\u00A0]+", " ").trim();
        String formPath = hotel.locator("a").getAttribute("href");
        assertTrue(formPath.matches("/form/[^/]+"), "Order link should point to /form/{hotelId}, was " + formPath);

        hotel.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Order")).click();

        page.waitForURL("**" + formPath);
        // Hotel details come from a second Sabre call (hoteldescriptiveinfo) for the id in the URL.
        // String hasText normalizes whitespace of the page text; case may differ between the two Sabre services.
        assertThat(page.locator(".hotelName"))
                .hasText(hotelName, new LocatorAssertions.HasTextOptions().setIgnoreCase(true));
        assertThat(page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName("Make reservation")))
                .isVisible();
        assertThat(page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Submit"))).isVisible();
    }

    @Test
    public void shouldShowOnlyAirports() {
        page.locator("input[name=\"hotel\"]").uncheck();
        page.locator("input[name=\"rail\"]").uncheck();
        page.locator("input[name=\"car\"]").uncheck();
        assertOnlyCategory("AIR", false);
    }

    @Test
    public void shouldShowOnlyCarRentals() {
        page.locator("input[name=\"hotel\"]").uncheck();
        page.locator("input[name=\"air\"]").uncheck();
        page.locator("input[name=\"rail\"]").uncheck();
        assertOnlyCategory("CAR", false);
    }

    @Test
    public void shouldShowOnlyRailStations() {
        page.locator("input[name=\"hotel\"]").uncheck();
        page.locator("input[name=\"car\"]").uncheck();
        page.locator("input[name=\"air\"]").uncheck();
        assertOnlyCategory("RAIL", false);
    }
}
