import {render, screen} from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import {describe, expect, it, vi} from "vitest";
import Location from "@/components/Location";
import {Category, LocationData} from "@/data/types/GeoLocations.types";

// Unit UI 2. Requirement: travel-anywhere-requirements/ui/location-search.md
// (Title, "Distance: <distance> KM", "Address: <street>", "Country: <country>", Order only for hotels,
// "If field is missing it should not be displayed").

function location(overrides: Partial<LocationData> = {}): LocationData {
    return {
        Id: "100",
        Latitude: 50.06,
        Longitude: 19.94,
        Category: Category.HOTEL,
        City: "Krakow",
        Country: "PL",
        Distance: 1.5,
        Name: "Hotel Testowy",
        Street: "Florianska 1",
        Zip: "31-019",
        ...overrides,
    };
}

function renderLocation(marker: LocationData, setSelected = vi.fn()) {
    const {container} = render(<Location marker={marker} isSelected={false} setSelected={setSelected}/>);
    return container;
}

/** Text of the whole card, to check that no label is rendered without a value. */
function cardText(container: HTMLElement): string {
    return container.textContent ?? "";
}

describe("Location", () => {
    describe("positive", () => {
        it("shows name, distance and address of a hotel with all fields", () => {
            const container = renderLocation(location());

            expect(screen.getByRole("heading", {name: "Hotel Testowy"})).toBeInTheDocument();
            expect(container.querySelector(".distance")).toHaveTextContent(/^Distance: 1\.5 KM$/);
            expect(container.querySelector(".address")).toHaveTextContent(/^Address: Florianska 1$/);
        });

        // KNOWN DEFECT: errors.txt "Lista wyników (Location) nie wyświetla pola Country".
        // location-search.md requires "Country: <country>", Location.tsx never renders it.
        it("[known-defect] shows the country of a location that has one", () => {
            renderLocation(location({Country: "PL"}));

            expect(screen.getByText("Country: PL")).toBeInTheDocument();
        });

        it("shows an Order button linking to /form/{Id} for a hotel", () => {
            renderLocation(location({Id: "HOTEL-42", Category: Category.HOTEL}));

            const order = screen.getByRole("button", {name: "Order"});
            expect(order.closest("a")).toHaveAttribute("href", "/form/HOTEL-42");
        });

        it("selects the location on click", async () => {
            const marker = location();
            const setSelected = vi.fn();
            renderLocation(marker, setSelected);

            await userEvent.setup().click(screen.getByRole("heading", {name: "Hotel Testowy"}));

            expect(setSelected).toHaveBeenCalledWith(marker);
        });
    });

    describe("negative", () => {
        it.each([Category.AIR, Category.RAIL, Category.CAR])("has no Order button for %s", (category) => {
            renderLocation(location({Category: category}));

            expect(screen.getByRole("heading", {name: "Hotel Testowy"})).toBeInTheDocument();
            expect(screen.queryByRole("button", {name: "Order"})).toBeNull();
            expect(screen.queryByRole("link")).toBeNull();
        });
    });

    describe("boundary: missing optional fields", () => {
        it("shows only the name when no optional field is present", () => {
            const container = renderLocation(location({
                Distance: undefined, Street: undefined, Country: undefined, City: undefined, Zip: undefined,
            }));

            expect(screen.getByRole("heading", {name: "Hotel Testowy"})).toBeInTheDocument();
            expect(container.querySelector(".distance")).toBeNull();
            expect(container.querySelector(".address")).toBeNull();
            expect(cardText(container)).not.toMatch(/Distance:|Address:|Country:|undefined|null/);
        });

        it("hides only the distance when it is missing", () => {
            const container = renderLocation(location({Distance: undefined}));

            expect(container.querySelector(".distance")).toBeNull();
            expect(cardText(container)).not.toContain("Distance:");
            expect(container.querySelector(".address")).toHaveTextContent("Address: Florianska 1");
        });

        it("hides only the address when it is missing", () => {
            const container = renderLocation(location({Street: undefined}));

            expect(container.querySelector(".address")).toBeNull();
            expect(cardText(container)).not.toContain("Address:");
            expect(container.querySelector(".distance")).toHaveTextContent("Distance: 1.5 KM");
        });

        it("hides only the country when it is missing", () => {
            const container = renderLocation(location({Country: undefined}));

            expect(cardText(container)).not.toMatch(/Country:|undefined/);
            expect(container.querySelector(".distance")).toHaveTextContent("Distance: 1.5 KM");
            expect(container.querySelector(".address")).toHaveTextContent("Address: Florianska 1");
        });

        it("hides the address when the street is an empty string", () => {
            const container = renderLocation(location({Street: ""}));

            expect(cardText(container)).not.toContain("Address:");
        });

        // KNOWN DEFECT: errors.txt "Lista wyników ukrywa odległość 0 KM".
        // 0 is a value, not a missing field, so "Distance: 0 KM" must be shown.
        // Location.tsx uses a truthiness check (marker.Distance ? ...), which hides 0.
        it("[known-defect] shows a distance of 0 KM", () => {
            const container = renderLocation(location({Distance: 0}));

            expect(container.querySelector(".distance")).toHaveTextContent("Distance: 0 KM");
        });
    });
});
