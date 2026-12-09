import "@testing-library/jest-dom/vitest";
import {cleanup} from "@testing-library/react";
import {afterEach} from "vitest";

// Bez globals w Vitest React Testing Library nie sprząta DOM-u po teście sam.
afterEach(() => {
    cleanup();
});
