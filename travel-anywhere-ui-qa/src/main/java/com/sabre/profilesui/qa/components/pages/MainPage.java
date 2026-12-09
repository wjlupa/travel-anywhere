package com.sabre.profilesui.qa.components.pages;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.WaitForSelectorState;
import com.sabre.profilesui.qa.components.LocationList;

public class MainPage {
    private final Page page;
    private final LocationList locationList;

    public MainPage(Page page) {
        this.page = page;
        this.locationList = new LocationList(page);
    }

    public MainPage open() {
        page.navigate("http://localhost:3000");
        return this;
    }

    public MainPage clickOnMap() {
        page.locator(".leaflet-container").click();
        return this;
    }

    public MainPage waitForLocations() {
        page.locator(".location").first().waitFor(new Locator.WaitForOptions()
                .setState(WaitForSelectorState.VISIBLE));
        return this;
    }

    public MainPage openFirstHotelReservation() {
        page.locator(".location .btn").first().click();
        return this;
    }

    public LocationList getLocationList() {
        return locationList;
    }
}
