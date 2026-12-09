import {render, screen} from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import {CookiesProvider} from "react-cookie";
import {describe, expect, it, vi} from "vitest";
import LoginPanel from "@/components/LoginPanel";

// Unit UI 3: only the "use ATK" switch. useRouter needs a mounted Next.js app router,
// so it is replaced with a stub. Login itself (cookie + navigation) is covered by E2E 1.
vi.mock("next/navigation", () => ({
    useRouter: () => ({push: vi.fn()}),
}));

function renderLoginPanel() {
    const {container} = render(
        <CookiesProvider>
            <LoginPanel setAlert={vi.fn()}/>
        </CookiesProvider>
    );
    return container;
}

function atkSwitch() {
    return screen.getByRole("checkbox", {name: "use ATK"});
}

/** Fields by their name attribute, so the check covers the DOM, not just what is visible. */
function fieldNames(container: HTMLElement): string[] {
    return Array.from(container.querySelectorAll("input[name]")).map((input) => input.getAttribute("name") ?? "");
}

describe("LoginPanel", () => {
    describe("positive", () => {
        it("shows the ATK token field by default", () => {
            renderLoginPanel();

            expect(atkSwitch()).toBeChecked();
            expect(screen.getByLabelText("ATK Token")).toBeVisible();
            expect(screen.getByRole("button", {name: "Login"})).toBeInTheDocument();
        });
    });

    describe("negative", () => {
        it("has no username and password fields in the DOM while ATK is on", () => {
            const container = renderLoginPanel();

            expect(fieldNames(container)).toEqual(["atk"]);
            expect(screen.queryByLabelText("Username")).toBeNull();
            expect(screen.queryByLabelText("Password")).toBeNull();
        });

        it("removes the ATK field from the DOM when ATK is turned off", async () => {
            const container = renderLoginPanel();

            await userEvent.setup().click(atkSwitch());

            expect(atkSwitch()).not.toBeChecked();
            expect(fieldNames(container)).toEqual(["login", "password"]);
            expect(screen.queryByLabelText("ATK Token")).toBeNull();
            expect(screen.getByLabelText("Username")).toBeVisible();
            expect(screen.getByLabelText("Password")).toHaveAttribute("type", "password");
        });
    });

    describe("boundary", () => {
        it("returns to the initial state after toggling twice", async () => {
            const user = userEvent.setup();
            const container = renderLoginPanel();

            await user.click(atkSwitch());
            await user.click(atkSwitch());

            expect(atkSwitch()).toBeChecked();
            expect(fieldNames(container)).toEqual(["atk"]);
            expect(screen.getByLabelText("ATK Token")).toBeVisible();
        });
    });
});
