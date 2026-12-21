// @lovable.dev/vite-tanstack-config already includes the following — do NOT add them manually
// or the app will break with duplicate plugins:
//   - TanStack devtools (dev-only, first), tanstackStart, viteReact, tailwindcss, tsConfigPaths,
//     nitro (build-only using cloudflare as a default target), VITE_* env injection, @ path alias,
//     React/TanStack dedupe, error logger plugins, and sandbox detection (port/host/strictPort).
// Never set ssr.external or resolve.external: the Worker has no runtime module resolution, so
// the build fails. Never add compression (compressPublicAssets, vite-plugin-compression):
// hosting already compresses at the edge.
// You can pass additional config via defineConfig({ vite: { ... }, etc... }) if needed.
import { writeFile } from "node:fs/promises";
import { defineConfig } from "@lovable.dev/vite-tanstack-config";

type PrerenderSuccess = { page: { path: string }; html: string };

export default defineConfig({
  vite: {
    // Relative assets work from Capacitor's local WebView entry instead of requiring an HTTP origin.
    base: "./",
  },
  tanstackStart: {
    // Redirect TanStack Start's bundled server entry to src/server.ts (our SSR error wrapper).
    // nitro/vite builds from this
    server: { entry: "server" },
    // Capacitor needs a concrete index.html, not only the server-rendered application.
    pages: [{ path: "/" }],
    prerender: {
      enabled: true,
      autoStaticPathsDiscovery: false,
      onSuccess: async ({ page, html }: PrerenderSuccess) => {
        if (page.path !== "/") return;
        // Start otherwise serializes Vite's relative base as root-relative "/./assets/...".
        const relativeHtml = html.replaceAll("/./assets/", "./assets/");
        await writeFile(new URL("./dist/client/index.html", import.meta.url), relativeHtml);
      },
    },
  },
});
