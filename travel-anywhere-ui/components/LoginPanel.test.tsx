import {render, screen} from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import {CookiesProvider} from "react-cookie";
import {describe, expect, it, vi} from "vitest";
import LoginPanel from "@/components/LoginPanel";

// Unit UI 3: przełącznik „use ATK”. Samo logowanie sprawdza E2E 1.
vi.mock("next/navigation", () => ({
    useRouter: () => ({push: vi.fn()}),
}));

function renderLoginPanel() {
    render(
        <CookiesProvider>
            <LoginPanel setAlert={vi.fn()}/>
        </CookiesProvider>
    );
}

describe("LoginPanel", () => {
    it("shows only the ATK token field by default", () => {
        renderLoginPanel();

        expect(screen.getByLabelText("ATK Token")).toBeVisible();
        expect(screen.queryByLabelText("Username")).toBeNull();
        expect(screen.queryByLabelText("Password")).toBeNull();
    });

    it("shows username and password instead of ATK token when ATK is turned off", async () => {
        renderLoginPanel();

        await userEvent.click(screen.getByRole("checkbox", {name: "use ATK"}));

        expect(screen.queryByLabelText("ATK Token")).toBeNull();
        expect(screen.getByLabelText("Username")).toBeVisible();
        expect(screen.getByLabelText("Password")).toHaveAttribute("type", "password");
    });
});
