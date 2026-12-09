 package com.sabre.profilesui.qa;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import com.sabre.profilesui.qa.components.PlaywrightRunner;
import com.sabre.profilesui.qa.components.pages.MainPage;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import java.util.UUID;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

public class BasicTests extends PlaywrightRunner {
    private MainPage mainPage;

    @BeforeMethod
    public void openReservationForm() {
        mainPage = new MainPage(page);
        mainPage.open().clickOnMap().waitForLocations().openFirstHotelReservation();
    }

    @Test
    public void shouldCreateBooking() {
        page.getByRole(AriaRole.TEXTBOX, new Page.GetByRoleOptions().setName("First name")).fill("First Name");
        page.getByRole(AriaRole.TEXTBOX, new Page.GetByRoleOptions().setName("Last name")).fill("LastName");
        page.getByRole(AriaRole.TEXTBOX, new Page.GetByRoleOptions().setName("Birth Date")).fill("2008-01-01");
        page.getByRole(AriaRole.TEXTBOX, new Page.GetByRoleOptions().setName("Email"))
                .fill("qa+" + UUID.randomUUID() + "@example.com");
        page.getByRole(AriaRole.TEXTBOX, new Page.GetByRoleOptions().setName("Start Date")).fill("2028-01-01");
        page.getByRole(AriaRole.TEXTBOX, new Page.GetByRoleOptions().setName("End Date")).fill("2028-05-05");
        page.getByRole(AriaRole.SPINBUTTON, new Page.GetByRoleOptions().setName("Number Of Guests")).fill("5");
        Locator hotelName = page.locator(".hotelName");
        hotelName.waitFor();
        String bookedHotelName = hotelName.textContent();
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Submit")).click();
        page.waitForURL("**/bookings");
        assertThat(page.locator(".hotelName")).hasText(bookedHotelName);
    }

    @Test
    public void shouldShowValidationFailureAtNegativeGuests() {
        page.getByRole(AriaRole.SPINBUTTON, new Page.GetByRoleOptions().setName("Number Of Guests")).fill("-5");
        assertThat(page.locator(".numberOfGuestsGroup").locator(".invalid-feedback"))
                .hasText("At least one guest is required");
    }
}
