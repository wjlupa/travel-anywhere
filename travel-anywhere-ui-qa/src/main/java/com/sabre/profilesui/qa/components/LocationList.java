package com.sabre.profilesui.qa.components;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;

import java.util.AbstractList;

/** A live view of result cards, so results loaded after map interaction are visible. */
public class LocationList extends AbstractList<Locator> {
    private final Locator locations;

    public LocationList(Page page) {
        this.locations = page.locator(".location");
    }

    @Override
    public Locator get(int index) {
        return locations.nth(index);
    }

    @Override
    public int size() {
        return locations.count();
    }
}
