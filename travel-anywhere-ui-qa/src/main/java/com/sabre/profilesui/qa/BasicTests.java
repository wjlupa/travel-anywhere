 package com.sabre.profilesui.qa;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import com.sabre.profilesui.qa.components.PlaywrightRunner;
import com.sabre.profilesui.qa.components.pages.MainPage;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import java.util.UUID;
import java.time.LocalDate;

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
        String uniqueEmail = "qa+" + UUID.randomUUID() + "@example.com";
        LocalDate startDate = LocalDate.now().plusDays(30);
        LocalDate endDate = startDate.plusDays(4);
        String birthDate = LocalDate.now().minusYears(20).toString();
        page.getByRole(AriaRole.TEXTBOX, new Page.GetByRoleOptions().setName("First name")).fill("First Name");
        page.getByRole(AriaRole.TEXTBOX, new Page.GetByRoleOptions().setName("Last name")).fill("LastName");
        page.getByRole(AriaRole.TEXTBOX, new Page.GetByRoleOptions().setName("Birth Date")).fill(birthDate);
        page.getByRole(AriaRole.TEXTBOX, new Page.GetByRoleOptions().setName("Email"))
                .fill(uniqueEmail);
        page.getByRole(AriaRole.TEXTBOX, new Page.GetByRoleOptions().setName("Start Date")).fill(startDate.toString());
        page.getByRole(AriaRole.TEXTBOX, new Page.GetByRoleOptions().setName("End Date")).fill(endDate.toString());
        page.getByRole(AriaRole.SPINBUTTON, new Page.GetByRoleOptions().setName("Number Of Guests")).fill("5");
        Locator hotelName = page.locator(".hotelName");
        hotelName.waitFor();
        String bookedHotelName = hotelName.textContent();
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Submit")).click();
        page.waitForURL("**/bookings");
        Locator createdBooking = page.locator(".list-group-item").filter(new Locator.FilterOptions().setHasText(uniqueEmail));
        assertThat(createdBooking).hasCount(1);
        assertThat(createdBooking.locator(".hotelName")).hasText(bookedHotelName);
    }

    @Test
    public void shouldShowValidationFailureAtNegativeGuests() {
        page.getByRole(AriaRole.SPINBUTTON, new Page.GetByRoleOptions().setName("Number Of Guests")).fill("-5");
        assertThat(page.locator(".numberOfGuestsGroup").locator(".invalid-feedback"))
                .hasText("At least one guest is required");
    }
}
