 package com.sabre.profilesui.qa;

import com.microsoft.playwright.APIRequestContext;
import com.microsoft.playwright.APIResponse;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.RequestOptions;
import com.sabre.profilesui.qa.components.PlaywrightRunner;
import com.sabre.profilesui.qa.components.pages.MainPage;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import java.time.LocalDate;
import java.util.UUID;
import java.util.regex.Pattern;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

public class BasicTests extends PlaywrightRunner {
    private MainPage mainPage;

    @BeforeMethod
    public void openReservationForm() {
        mainPage = new MainPage(page);
        mainPage.open().clickOnMap().waitForLocations().openFirstHotelReservation();
    }

    @Test
    public void shouldCreateBooking() {
        String nameSuffix = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        String firstName = "First" + nameSuffix;
        String lastName = "Last" + nameSuffix;
        String uniqueEmail = "qa+" + UUID.randomUUID() + "@example.com";
        LocalDate startDate = LocalDate.now().plusDays(30);
        LocalDate endDate = startDate.plusDays(4);
        String birthDate = LocalDate.now().minusYears(20).toString();
        page.getByRole(AriaRole.TEXTBOX, new Page.GetByRoleOptions().setName("First name")).fill(firstName);
        page.getByRole(AriaRole.TEXTBOX, new Page.GetByRoleOptions().setName("Last name")).fill(lastName);
        page.getByRole(AriaRole.TEXTBOX, new Page.GetByRoleOptions().setName("Birth Date")).fill(birthDate);
        page.getByRole(AriaRole.TEXTBOX, new Page.GetByRoleOptions().setName("Email"))
                .fill(uniqueEmail);
        page.getByRole(AriaRole.TEXTBOX, new Page.GetByRoleOptions().setName("Start Date")).fill(startDate.toString());
        page.getByRole(AriaRole.TEXTBOX, new Page.GetByRoleOptions().setName("End Date")).fill(endDate.toString());
        page.getByRole(AriaRole.SPINBUTTON, new Page.GetByRoleOptions().setName("Number Of Guests")).fill("5");
        String hotelId = page.url().substring(page.url().lastIndexOf('/') + 1);
        Locator hotelName = page.locator(".hotelName");
        hotelName.waitFor();
        String bookedHotelName = hotelName.textContent();
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Submit")).click();
        page.waitForURL("**/bookings");
        Locator createdBooking = page.locator(".list-group-item").filter(new Locator.FilterOptions().setHasText(uniqueEmail));
        assertThat(createdBooking).hasCount(1);
        assertThat(createdBooking.locator(".hotelName")).hasText(bookedHotelName);
        assertThat(createdBooking.locator("p").nth(0))
                .hasText("From " + startDate + " to " + endDate + ", for 5 guests");
        assertThat(createdBooking.locator("p").nth(1))
                .hasText("Booked by " + firstName + " " + lastName + ", email: " + uniqueEmail);

        // The bookings view omits hotelId and birthDate, so verify all persisted fields from the BE response too.
        APIRequestContext request = playwright.request().newContext();
        try {
            APIResponse response = request.get("http://localhost:8080/booking",
                    RequestOptions.create().setQueryParam("name", firstName));
            assertEquals(response.status(), 200);
            String savedBookingJson = response.text();
            assertJsonStringField(savedBookingJson, "hotelId", hotelId);
            assertJsonStringField(savedBookingJson, "hotelName", bookedHotelName);
            assertJsonStringField(savedBookingJson, "firstName", firstName);
            assertJsonStringField(savedBookingJson, "lastName", lastName);
            assertJsonStringField(savedBookingJson, "birthDate", birthDate);
            assertJsonStringField(savedBookingJson, "email", uniqueEmail);
            assertJsonStringField(savedBookingJson, "startDate", startDate.toString());
            assertJsonStringField(savedBookingJson, "endDate", endDate.toString());
            assertJsonNumberField(savedBookingJson, "numberOfGuests", 5);
        } finally {
            request.dispose();
        }
    }

    @Test
    public void shouldShowValidationFailureAtNegativeGuests() {
        page.getByRole(AriaRole.SPINBUTTON, new Page.GetByRoleOptions().setName("Number Of Guests")).fill("-5");
        assertThat(page.locator(".numberOfGuestsGroup").locator(".invalid-feedback"))
                .hasText("At least one guest is required");
    }

    private static void assertJsonStringField(String json, String field, String expectedValue) {
        Pattern fieldPattern = Pattern.compile(Pattern.quote("\"" + field + "\"") + "\\s*:\\s*"
                + Pattern.quote("\"" + expectedValue + "\""));
        assertTrue(fieldPattern.matcher(json).find(), "Expected saved " + field + " to equal " + expectedValue);
    }

    private static void assertJsonNumberField(String json, String field, int expectedValue) {
        Pattern fieldPattern = Pattern.compile(Pattern.quote("\"" + field + "\"") + "\\s*:\\s*" + expectedValue + "(?:\\D|$)");
        assertTrue(fieldPattern.matcher(json).find(), "Expected saved " + field + " to equal " + expectedValue);
    }
}
