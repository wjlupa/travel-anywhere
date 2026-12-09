package com.sabre.profilesui.qa.components.pages;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;

public class BookingsPage {
    private final Page page;

    public BookingsPage(Page page) {
        this.page = page;
    }

    public BookingsPage open() {
        page.navigate("/bookings");
        return this;
    }

    public Locator bookings() {
        return page.locator(".list-group-item");
    }

    public Locator hotelNames() {
        return page.locator(".hotelName");
    }

    public Locator alert() {
        return page.locator(".alert");
    }
}
