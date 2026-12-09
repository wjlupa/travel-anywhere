package com.sabre.profilesui.qa;

import com.microsoft.playwright.assertions.LocatorAssertions;
import com.sabre.profilesui.qa.components.PlaywrightRunner;
import com.sabre.profilesui.qa.components.pages.BookingFormPage;
import com.sabre.profilesui.qa.components.pages.MainPage;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

public class FilterTests extends PlaywrightRunner {
    private MainPage mainPage;

    @BeforeMethod
    public void searchLocationsFromMap() {
        mainPage = new MainPage(page).open().clickOnMap().waitForLocations();
    }

    @DataProvider
    public Object[][] categories() {
        return new Object[][]{{"HOTEL"}, {"AIR"}, {"RAIL"}, {"CAR"}};
    }

    @Test(dataProvider = "categories")
    public void shouldShowOnlySelectedCategory(String category) {
        mainPage.showOnlyCategory(category);

        assertThat(mainPage.locationsNotInCategory(category)).hasCount(0);
        if (category.equals("HOTEL")) {
            assertThat(mainPage.locations()).not().hasCount(0);
        }
    }

    @Test(description = "E2E 2: wyszukanie, filtr na hotele, Order otwiera formularz wybranego hotelu")
    public void shouldOpenReservationFormOfSelectedHotel() {
        mainPage.showOnlyCategory("HOTEL");
        String hotelName = mainPage.locationNames().first().textContent().trim();

        mainPage.openFirstHotelReservation();

        assertThat(new BookingFormPage(page).hotelName())
                .hasText(hotelName, new LocatorAssertions.HasTextOptions().setIgnoreCase(true));
    }
}
