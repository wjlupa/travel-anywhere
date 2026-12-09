import {describe, expect, it} from "vitest";
import {formSchema} from "@/components/HotelReservationForm";

// Unit UI 1: the booking form's Zod schema tested as a pure function (no Formik, no DOM).
// What the user actually sees in the form is covered by integration test MockedUiTests (Integracyjne UI 4).

type FormInput = {
    firstName?: string;
    lastName?: string;
    birthDate?: string;
    email?: string;
    startDate?: string;
    endDate?: string;
    numberOfGuests?: number;
};

/** Local calendar date as YYYY-MM-DD (what an <input type="date"> gives), relative to today. */
function localDatePlusDays(days: number): string {
    const date = new Date();
    date.setDate(date.getDate() + days);
    const month = String(date.getMonth() + 1).padStart(2, "0");
    const day = String(date.getDate()).padStart(2, "0");
    return `${date.getFullYear()}-${month}-${day}`;
}

function valid(): FormInput {
    return {
        firstName: "Jan",
        lastName: "Kowalski",
        birthDate: "1990-05-15",
        email: "jan.kowalski@example.com",
        startDate: localDatePlusDays(10),
        endDate: localDatePlusDays(12),
        numberOfGuests: 2,
    };
}

function issues(input: FormInput): Array<[string, string]> {
    const result = formSchema.safeParse(input);
    return result.success ? [] : result.error.issues.map((issue) => [issue.path.join("."), issue.message]);
}

function expectValid(input: FormInput) {
    expect(issues(input)).toEqual([]);
}

function expectSingleIssue(input: FormInput, path: string, message: string) {
    expect(issues(input)).toEqual([[path, message]]);
}

const name40 = "A".repeat(40);
const name41 = "A".repeat(41);

describe("HotelReservationForm formSchema", () => {
    describe("positive", () => {
        it("accepts complete, valid data", () => {
            expectValid(valid());
        });
    });

    describe("negative: missing required field", () => {
        // A field that is not in the input at all. Zod's default "Required" is used for strings and numbers,
        // the schema's own "invalid date" for dates.
        it.each([
            ["firstName", "Required"],
            ["lastName", "Required"],
            ["birthDate", "invalid date"],
            ["email", "Required"],
            ["startDate", "invalid date"],
            ["endDate", "invalid date"],
            ["numberOfGuests", "Required"],
        ] as const)("rejects missing %s with %j", (field, message) => {
            const input = valid();
            delete input[field];
            expectSingleIssue(input, field, message);
        });

        it.each([
            ["firstName", "First name is required"],
            ["lastName", "Last name is required"],
            ["email", "Invalid email address"],
        ] as const)("rejects empty %s with %j", (field, message) => {
            expectSingleIssue({...valid(), [field]: ""}, field, message);
        });
    });

    describe("negative: invalid values", () => {
        it.each(["username", "username@", "@example.com", "user name@example.com"])(
            "rejects invalid email %j", (email) => {
                expectSingleIssue({...valid(), email}, "email", "Invalid email address");
            });

        it("rejects a birth date in the future", () => {
            expectSingleIssue({...valid(), birthDate: localDatePlusDays(1)}, "birthDate",
                "Birth date cannot be in the future");
        });

        it("rejects a start date in the past", () => {
            expectSingleIssue({...valid(), startDate: localDatePlusDays(-5)}, "startDate",
                "Start date cannot be in the past");
        });

        it("rejects an end date before the start date", () => {
            expectSingleIssue({...valid(), startDate: localDatePlusDays(12), endDate: localDatePlusDays(10)},
                "endDate", "End date must be after start date");
        });
    });

    describe("boundary: number of guests", () => {
        it.each([1, 10])("accepts %i guests", (numberOfGuests) => {
            expectValid({...valid(), numberOfGuests});
        });

        it.each([
            [0, "At least one guest is required"],
            [11, "Max 10 guests"],
        ])("rejects %i guests with %j", (numberOfGuests, message) => {
            expectSingleIssue({...valid(), numberOfGuests}, "numberOfGuests", message);
        });
    });

    describe("boundary: first and last name length", () => {
        it.each(["firstName", "lastName"] as const)("accepts %s with 1 and 40 characters", (field) => {
            expectValid({...valid(), [field]: "A"});
            expectValid({...valid(), [field]: name40});
        });

        it.each([
            ["firstName", "First name is required"],
            ["lastName", "Last name is required"],
        ] as const)("rejects %s with 0 characters", (field, message) => {
            expectSingleIssue({...valid(), [field]: ""}, field, message);
        });

        it.each(["firstName", "lastName"] as const)("rejects %s with 41 characters", (field) => {
            expectSingleIssue({...valid(), [field]: name41}, field, "Max 40 characters");
        });
    });

    describe("boundary: start date", () => {
        // KNOWN DEFECT: errors.txt "Formularz UI odrzuca dzisiejszą datę startu, którą BE i wymaganie dopuszczają".
        // hotel-booking.md: Start Date "cannot be in the past", so today must pass. The schema compares
        // new Date("YYYY-MM-DD") (UTC midnight) with new Date() taken when the module was loaded,
        // so today is rejected with "Start date cannot be in the past".
        it("[known-defect] accepts a start date of today", () => {
            expectValid({...valid(), startDate: localDatePlusDays(0), endDate: localDatePlusDays(2)});
        });

        it("rejects a start date of yesterday", () => {
            expectSingleIssue({...valid(), startDate: localDatePlusDays(-1)}, "startDate",
                "Start date cannot be in the past");
        });
    });

    describe("boundary: end date relative to start date", () => {
        // KNOWN DEFECT: errors.txt "Formularz UI przyjmuje datę końca równą dacie startu".
        // hotel-booking.md: End Date "must be after start date", and the BE rejects end = start.
        // The schema only rejects endDate < startDate, so equal dates pass.
        it("[known-defect] rejects an end date equal to the start date", () => {
            expectSingleIssue({...valid(), startDate: localDatePlusDays(10), endDate: localDatePlusDays(10)},
                "endDate", "End date must be after start date");
        });

        it("accepts an end date one day after the start date", () => {
            expectValid({...valid(), startDate: localDatePlusDays(10), endDate: localDatePlusDays(11)});
        });
    });
});
