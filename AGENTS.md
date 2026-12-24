<!-- LOVABLE:BEGIN -->
> [!IMPORTANT]
> This project is connected to [Lovable](https://lovable.dev). Avoid rewriting
> published git history — force pushing, or rebasing/amending/squashing commits
> that are already pushed — as it rewrites history on Lovable's side and the
> user will likely lose their project history.
>
> Commits you push to the connected branch sync back to Lovable and show up in
> the editor, so keep the branch in a working state.

## What Lovable manages

Rules outside this block are the project's own. Change the pieces below in
Lovable, not by hand. With the [Lovable MCP](https://mcp.lovable.dev)
connected, `send_message` asks Lovable to do it; otherwise ask the user to
use the editor.

- **Database.** Do not add or edit `supabase/migrations/` or `drizzle/`.
  Ask Lovable to change the schema.
- **Generated files.** Do not edit a file whose header says it is automatically
  generated.
- **AI gateway.** Keep model calls on Lovable's gateway, and keep
  `LOVABLE_API_KEY` out of browser code.
- **Connectors.** Lovable provides native connectors. `list_connectors` shows
  which are enabled; `get_connector_setup_url` only returns the dashboard link. When a
  connector is enabled, calls go through the connector gateway and need
  `LOVABLE_API_KEY`. When Lovable does not provide one, users can bring their
  own key and store it in Secrets.
- **Secrets.** Lovable manages them. Do not put secret values in the repo.
<!-- LOVABLE:END -->

## SnapKeep architecture
- Keep Android detection, permission triggers, scheduling and deletion connection points in `src/hooks/useScreenshotManager.ts`; register the `ScreenshotManager` plugin there and retain native `filePath` values so screens remain independent of Android APIs.
- Persist the browser demonstration in localStorage as explicitly requested; this demo does not grant Android permissions or delete actual gallery files.
- Use TanStack Start with browser-side hash history and Tailwind v4 semantic tokens; hash URLs keep Capacitor's local offline entry navigable without server rewrites.
- Keep the hosted TanStack Start preview in vite.config.ts and the client-only APK build in vite.capacitor.config.ts; npm run build mounts the shared route tree from src/static.tsx and outputs dist/index.html for Capacitor without SSR/prerender plugins.
