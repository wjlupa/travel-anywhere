import {fileURLToPath} from "node:url";
import {defineConfig} from "vitest/config";

export default defineConfig({
    // tsconfig ma "jsx": "preserve" (JSX kompiluje Next.js), więc Vitest potrzebuje własnego ustawienia.
    esbuild: {
        jsx: "automatic",
    },
    resolve: {
        alias: {
            "@": fileURLToPath(new URL(".", import.meta.url)),
        },
    },
    test: {
        environment: "jsdom",
        include: ["**/*.test.{ts,tsx}"],
        setupFiles: ["./vitest.setup.ts"],
    },
});
