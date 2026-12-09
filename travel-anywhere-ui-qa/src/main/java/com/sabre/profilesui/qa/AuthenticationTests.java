package com.sabre.profilesui.qa;

import com.microsoft.playwright.APIRequestContext;
import com.microsoft.playwright.APIResponse;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.RequestOptions;
import com.microsoft.playwright.options.WaitForSelectorState;
import com.sabre.profilesui.qa.components.PlaywrightRunner;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;
import org.testng.asserts.SoftAssert;

import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.testng.Assert.assertEquals;

/** End-to-end authentication coverage against the running UI, BE, and Sabre certification service. */
public class AuthenticationTests extends PlaywrightRunner {
    @Override
    protected boolean shouldLoginAtStart() {
        return false;
    }

    @BeforeMethod
    public void startUnauthenticated() {
        page.context().clearCookies();
        page.navigate("http://localhost:3000/");
    }

    @Test
    public void validAtkUnlocksLocationSearchAndAuthenticatedNavigation() {
        assertThat(page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Login"))).isVisible();
        assertThat(page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Sign out"))).isHidden();

        page.locator(".leaflet-container").click();
        Locator unauthenticatedSearchError = page.locator(".alert.show")
                .filter(new Locator.FilterOptions().setHasText("Failed to fetch locations. You may not be logged in."));
        assertThat(unauthenticatedSearchError).isVisible();

        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Login")).click();
        page.getByRole(AriaRole.TEXTBOX, new Page.GetByRoleOptions().setName("ATK Token")).fill(atkToken);
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Login")).click();
        page.waitForURL("http://localhost:3000/");

        assertThat(page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Bookings"))).isVisible();
        assertThat(page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Sign out"))).isVisible();
        page.locator(".leaflet-container").click();
        page.locator(".location").first().waitFor();
        assertThat(page.locator(".location").first()).isVisible();
    }

    // KNOWN DEFECT: authentication is required to view bookings, but the UI exposes the link and data anonymously.
    @Test(groups = "known-defect",
            description = "KNOWN DEFECT: anonymous users must not see the Bookings link or booking data")
    public void anonymousUserCannotOpenBookingsOrSeeBookingData() {
        String email = "auth-check-" + UUID.randomUUID() + "@example.com";
        seedBooking(email);

        page.navigate("http://localhost:3000/bookings");
        // Wait for a terminal bookings state before evaluating visibility; the initial request is asynchronous.
        page.locator(".list-group-item, .alert-heading, input[name='atk']").first()
                .waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE));
        Locator booking = page.locator(".list-group-item").filter(new Locator.FilterOptions().setHasText(email));
        SoftAssert softly = new SoftAssert();
        softly.assertFalse(page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Bookings")).isVisible(),
                "Bookings navigation should be hidden while signed out");
        softly.assertFalse(booking.isVisible(), "Anonymous users should not see booking records");
        softly.assertAll();
    }

    // KNOWN DEFECT: ATK login currently stores any supplied string without validating it or showing an alert.
    @Test(groups = "known-defect",
            description = "KNOWN DEFECT: an invalid ATK token must show a login error alert")
    public void invalidAtkShowsLoginErrorAlert() {
        page.navigate("http://localhost:3000/login");
        page.getByRole(AriaRole.TEXTBOX, new Page.GetByRoleOptions().setName("ATK Token")).fill("abc");
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Login")).click();
        Locator loginError = page.locator(".alert.show")
                .filter(new Locator.FilterOptions().setHasText("Error! log in failed!"));
        assertThat(loginError).isVisible();
    }

    private void seedBooking(String email) {
        LocalDate start = LocalDate.now().plusDays(40);
        APIRequestContext request = playwright.request().newContext();
        try {
            APIResponse response = request.post("http://localhost:8080/booking",
                    RequestOptions.create().setData(Map.of(
                            "hotelId", "auth-test-hotel",
                            "hotelName", "Authentication Test Hotel",
                            "firstName", "Anonymous",
                            "lastName", "Access",
                            "birthDate", LocalDate.now().minusYears(25).toString(),
                            "email", email,
                            "startDate", start.toString(),
                            "endDate", start.plusDays(2).toString(),
                            "numberOfGuests", 1)));
            assertEquals(response.status(), 200, "Seed booking should be created before checking anonymous access");
        } finally {
            request.dispose();
        }
    }
}
