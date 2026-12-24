import { copyFile, mkdir, readdir, writeFile } from "node:fs/promises";
import { join } from "node:path";
import { defineConfig } from "@lovable.dev/vite-tanstack-config";

type PrerenderSuccess = { page: { path: string }; html: string };

async function copyDir(src: string, dest: string) {
  await mkdir(dest, { recursive: true });
  const entries = await readdir(src, { withFileTypes: true });
  for (const entry of entries) {
    const srcPath = join(src, entry.name);
    const destPath = join(dest, entry.name);
    if (entry.isDirectory()) {
      await copyDir(srcPath, destPath);
    } else {
      await copyFile(srcPath, destPath);
    }
  }
}

export default defineConfig({
  vite: {
    // Relative assets work from Capacitor's local WebView entry instead of requiring an HTTP origin.
    base: "./",
    build: {
      outDir: "dist",
    },
  },
  tanstackStart: {
    // Redirect TanStack Start's bundled server entry to src/server.ts
    server: { entry: "server" },
    // Capacitor needs a concrete index.html, not only the server-rendered application.
    pages: [{ path: "/" }],
    prerender: {
      enabled: true,
      autoStaticPathsDiscovery: false,
      onSuccess: async ({ page, html }: PrerenderSuccess) => {
        if (page.path !== "/") return;
        const distDir = new URL("./dist", import.meta.url);
        await mkdir(distDir, { recursive: true });
        // Start otherwise serializes Vite's relative base as root-relative "/./assets/".
        const relativeHtml = html
          .replaceAll("/./assets/", "./assets/")
          .replaceAll("/assets/", "./assets/")
          .replaceAll('href="/./', 'href="./')
          .replaceAll('src="/./', 'src="./')
          .replaceAll('src="/assets/', 'src="./assets/')
          .replaceAll('href="/assets/', 'href="./assets/');
        await writeFile(new URL("./dist/index.html", import.meta.url), relativeHtml);
        try {
          await copyDir(".output/public", "dist");
        } catch {
          // Ignore if missing
        }
      },
    },
  },
});
