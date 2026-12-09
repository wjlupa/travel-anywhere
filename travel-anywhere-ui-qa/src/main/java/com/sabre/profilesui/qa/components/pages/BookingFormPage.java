package com.sabre.profilesui.qa.components.pages;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public class BookingFormPage {
    private final Page page;

    public BookingFormPage(Page page) {
        this.page = page;
    }

    /** Poprawne dane formularza: etykieta pola -> wartość. Unikalny email, bo BE odrzuca duplikaty (409). */
    public static Map<String, String> validValues() {
        LocalDate today = LocalDate.now();
        Map<String, String> values = new LinkedHashMap<>();
        values.put("First name", "Jan");
        values.put("Last name", "Kowalski");
        values.put("Birth Date", "1990-05-15");
        values.put("Email", "qa+" + UUID.randomUUID() + "@example.com");
        values.put("Start Date", today.plusDays(30).toString());
        values.put("End Date", today.plusDays(35).toString());
        values.put("Number Of Guests", "2");
        return values;
    }

    public BookingFormPage open(String hotelId) {
        page.navigate("/form/" + hotelId);
        hotelName().waitFor();
        return this;
    }

    public BookingFormPage fill(Map<String, String> values) {
        values.forEach((label, value) -> field(label).fill(value));
        return this;
    }

    public void submit() {
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Submit")).click();
    }

    public Locator field(String label) {
        return page.getByLabel(label, new Page.GetByLabelOptions().setExact(true));
    }

    /** Komunikat walidacji pod polem, np. fieldError("email"). */
    public Locator fieldError(String fieldName) {
        return page.locator("." + fieldName + "Group .invalid-feedback");
    }

    public Locator hotelName() {
        return page.locator(".hotelName");
    }

    public Locator alert() {
        return page.locator(".alert");
    }
}
