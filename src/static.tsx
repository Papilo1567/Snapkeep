import { createRoot } from "react-dom/client";
import { RouterProvider } from "@tanstack/react-router";
import { getRouter } from "./router";
import "./styles.css";

// The APK mounts locally; it never hydrates an SSR document or calls a server.
const container = document.getElementById("root");
if (!container) throw new Error("SnapKeep's root element is missing.");

createRoot(container).render(<RouterProvider router={getRouter()} />);