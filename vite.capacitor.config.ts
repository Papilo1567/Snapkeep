import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";
import tailwindcss from "@tailwindcss/vite";
import tsconfigPaths from "vite-tsconfig-paths";
import { tanstackRouter } from "@tanstack/router-plugin/vite";

// Standalone client build: no Start, Nitro, SSR, or prerender plugins.
// The normal Vite config keeps the Lovable web preview/publishing compatible.
export default defineConfig({
  base: "./",
  plugins: [
    // Share the route tree maintained by Start; do not replace its type declarations.
    tanstackRouter({ target: "react", autoCodeSplitting: true, enableRouteGeneration: false }),
    react(),
    tailwindcss(),
    tsconfigPaths(),
  ],
  define: { "import.meta.env.VITE_CAPACITOR_STATIC": "true" },
  build: {
    outDir: "dist",
    assetsDir: "assets",
    emptyOutDir: true,
    ssr: false,
  },
});