import {fileURLToPath} from "node:url";
import {defineConfig} from "vitest/config";

export default defineConfig({
    // tsconfig has "jsx": "preserve" (Next.js compiles JSX itself), so Vitest needs its own JSX setting.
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
        exclude: ["node_modules/**", ".next/**"],
        setupFiles: ["./vitest.setup.ts"],
    },
});
