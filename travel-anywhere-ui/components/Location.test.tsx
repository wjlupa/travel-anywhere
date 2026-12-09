import {render, screen} from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import {describe, expect, it, vi} from "vitest";
import Location from "@/components/Location";
import {Category, LocationData} from "@/data/types/GeoLocations.types";

// Unit UI 2. Wymaganie location-search.md: karta pokazuje nazwę, „Distance: <distance> KM”, „Address: <street>”
// i „Country: <country>”. Brakujące pole nie jest wyświetlane. Przycisk Order mają tylko hotele.

function location(overrides: Partial<LocationData> = {}): LocationData {
    return {
        Id: "100",
        Latitude: 50.06,
        Longitude: 19.94,
        Category: Category.HOTEL,
        Country: "PL",
        Distance: 1.5,
        Name: "Hotel Testowy",
        Street: "Florianska 1",
        ...overrides,
    };
}

function renderLocation(marker: LocationData, setSelected = vi.fn()) {
    return render(<Location marker={marker} isSelected={false} setSelected={setSelected}/>).container;
}

describe("Location", () => {
    it("shows name, distance and address", () => {
        renderLocation(location());

        expect(screen.getByRole("heading", {name: "Hotel Testowy"})).toBeInTheDocument();
        expect(screen.getByText("Distance: 1.5 KM")).toBeInTheDocument();
        expect(screen.getByText("Address: Florianska 1")).toBeInTheDocument();
    });

    it("shows an Order button linking to /form/{Id} for a hotel", () => {
        renderLocation(location({Id: "HOTEL-42"}));

        expect(screen.getByRole("button", {name: "Order"}).closest("a")).toHaveAttribute("href", "/form/HOTEL-42");
    });

    it.each([Category.AIR, Category.RAIL, Category.CAR])("has no Order button for %s", (category) => {
        renderLocation(location({Category: category}));

        expect(screen.queryByRole("button", {name: "Order"})).toBeNull();
    });

    it("selects the location on click", async () => {
        const marker = location();
        const setSelected = vi.fn();
        renderLocation(marker, setSelected);

        await userEvent.click(screen.getByRole("heading", {name: "Hotel Testowy"}));

        expect(setSelected).toHaveBeenCalledWith(marker);
    });

    it("hides missing optional fields", () => {
        const container = renderLocation(location({Distance: undefined, Street: undefined, Country: undefined}));

        expect(container.textContent).not.toMatch(/Distance:|Address:|Country:|undefined/);
    });

    // KNOWN DEFECT: errors.txt „Lista wyników (Location) nie wyświetla pola Country”.
    // location-search.md wymaga „Country: <country>”.
    it("[known-defect] shows the country", () => {
        renderLocation(location({Country: "PL"}));

        expect(screen.getByText("Country: PL")).toBeInTheDocument();
    });

    // KNOWN DEFECT: errors.txt „Lista wyników ukrywa odległość 0 KM”.
    // 0 to wartość, a nie brak pola, więc musi być wyświetlone „Distance: 0 KM”.
    it("[known-defect] shows a distance of 0 KM", () => {
        renderLocation(location({Distance: 0}));

        expect(screen.getByText("Distance: 0 KM")).toBeInTheDocument();
    });
});
