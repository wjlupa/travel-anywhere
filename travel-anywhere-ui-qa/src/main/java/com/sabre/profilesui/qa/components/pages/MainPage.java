package com.sabre.profilesui.qa.components.pages;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;

import java.util.List;

public class MainPage {
    private static final List<String> CATEGORIES = List.of("HOTEL", "AIR", "RAIL", "CAR");

    private final Page page;

    public MainPage(Page page) {
        this.page = page;
    }

    public MainPage open() {
        page.navigate("/");
        map().waitFor();
        return this;
    }

    public MainPage clickOnMap() {
        map().click();
        return this;
    }

    public MainPage waitForLocations() {
        locations().first().waitFor();
        return this;
    }

    public MainPage showOnlyCategory(String category) {
        for (String other : CATEGORIES) {
            if (!other.equals(category)) {
                categoryCheckbox(other).uncheck();
            }
        }
        return this;
    }

    public MainPage openFirstHotelReservation() {
        orderButtons().first().click();
        return this;
    }

    public Locator map() {
        return page.locator(".leaflet-container");
    }

    public Locator categoryCheckbox(String category) {
        return page.locator("input[name=\"" + category.toLowerCase() + "\"]");
    }

    public Locator locations() {
        return page.locator(".location");
    }

    /** Karty wyników, które nie należą do podanej kategorii (karta pokazuje "Category: HOTEL" itd.). */
    public Locator locationsNotInCategory(String category) {
        return locations().filter(new Locator.FilterOptions().setHasNotText("Category: " + category));
    }

    public Locator locationNames() {
        return locations().locator("h6");
    }

    public Locator orderButtons() {
        return locations().getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Order"));
    }

    /** Markery wyników mają ikonę kategorii (.svg), marker klikniętego punktu ma domyślną ikonę Leaflet. */
    public Locator resultMarkers() {
        return page.locator("img.leaflet-marker-icon[src$=\".svg\"]");
    }

    public Locator noResultsMessage() {
        return page.getByText("No results found. Click on map to select different location.");
    }

    public Locator alert() {
        return page.locator(".alert");
    }
}
