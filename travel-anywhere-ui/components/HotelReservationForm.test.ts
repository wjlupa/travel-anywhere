import {describe, expect, it} from "vitest";
import {formSchema} from "@/components/HotelReservationForm";

// Unit UI 1: schemat Zod formularza rezerwacji (wymaganie: hotel-booking.md).

function daysFromToday(days: number): string {
    const date = new Date();
    date.setDate(date.getDate() + days);
    const month = String(date.getMonth() + 1).padStart(2, "0");
    const day = String(date.getDate()).padStart(2, "0");
    return `${date.getFullYear()}-${month}-${day}`;
}

const valid = {
    firstName: "Jan",
    lastName: "Kowalski",
    birthDate: "1990-05-15",
    email: "jan.kowalski@example.com",
    startDate: daysFromToday(10),
    endDate: daysFromToday(12),
    numberOfGuests: 2,
};

/** Lista błędów walidacji jako pary [pole, komunikat]. */
function errors(input: object): string[][] {
    const result = formSchema.safeParse(input);
    return result.success ? [] : result.error.issues.map((issue) => [issue.path.join("."), issue.message]);
}

describe("HotelReservationForm formSchema", () => {
    it("accepts valid data", () => {
        expect(errors(valid)).toEqual([]);
    });

    it.each([
        ["firstName", "", "First name is required"],
        ["lastName", "", "Last name is required"],
        ["firstName", "A".repeat(41), "Max 40 characters"],
        ["email", "username@", "Invalid email address"],
        ["birthDate", daysFromToday(1), "Birth date cannot be in the future"],
        ["startDate", daysFromToday(-1), "Start date cannot be in the past"],
        ["numberOfGuests", 0, "At least one guest is required"],
        ["numberOfGuests", 11, "Max 10 guests"],
    ])("rejects %s = %j with %j", (field, value, message) => {
        expect(errors({...valid, [field]: value})).toEqual([[field, message]]);
    });

    it.each([
        ["firstName", "A"],
        ["firstName", "A".repeat(40)],
        ["birthDate", daysFromToday(-1)],
        ["numberOfGuests", 1],
        ["numberOfGuests", 10],
    ])("accepts %s = %j", (field, value) => {
        expect(errors({...valid, [field]: value})).toEqual([]);
    });

    it("rejects an end date before the start date", () => {
        expect(errors({...valid, startDate: daysFromToday(12), endDate: daysFromToday(10)}))
            .toEqual([["endDate", "End date must be after start date"]]);
    });

    it("accepts an end date one day after the start date", () => {
        expect(errors({...valid, startDate: daysFromToday(10), endDate: daysFromToday(11)})).toEqual([]);
    });

    // KNOWN DEFECT: errors.txt „Formularz UI odrzuca dzisiejszą datę startu, którą BE i wymaganie dopuszczają”.
    // hotel-booking.md: data startu „nie może być w przeszłości”, więc dzisiejsza data musi przejść.
    it("[known-defect] accepts a start date of today", () => {
        expect(errors({...valid, startDate: daysFromToday(0), endDate: daysFromToday(2)})).toEqual([]);
    });

    // KNOWN DEFECT: errors.txt „Formularz UI przyjmuje dzisiejszą datę urodzenia”.
    // hotel-booking.md: data urodzenia „must be in the past”, więc dzisiejsza data musi zostać odrzucona.
    it("[known-defect] rejects a birth date of today", () => {
        expect(errors({...valid, birthDate: daysFromToday(0)}))
            .toEqual([["birthDate", "Birth date cannot be in the future"]]);
    });

    // KNOWN DEFECT: errors.txt „Formularz UI przyjmuje datę końca równą dacie startu”.
    // hotel-booking.md: data końca „musi być po dacie startu”, więc taka sama data musi zostać odrzucona.
    it("[known-defect] rejects an end date equal to the start date", () => {
        expect(errors({...valid, startDate: daysFromToday(10), endDate: daysFromToday(10)}))
            .toEqual([["endDate", "End date must be after start date"]]);
    });
});
