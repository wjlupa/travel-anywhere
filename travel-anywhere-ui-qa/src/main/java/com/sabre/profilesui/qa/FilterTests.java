package com.sabre.profilesui.qa;

import com.microsoft.playwright.Locator;
import com.sabre.profilesui.qa.components.LocationList;
import com.sabre.profilesui.qa.components.PlaywrightRunner;
import com.sabre.profilesui.qa.components.pages.MainPage;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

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
