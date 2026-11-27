import { defineConfig } from "vite";
import preact from "@preact/preset-vite";
import { VitePWA } from "vite-plugin-pwa";

// In development the UI talks to the backend through this proxy, so the browser sees one origin
// and the UI needs no backend code or CORS rules. In Kubernetes the web server does the same job.
export default defineConfig({
  plugins: [
    preact(),
    VitePWA({
      registerType: "autoUpdate",
      manifest: {
        name: "day-ops",
        short_name: "day-ops",
        description: "Plan your goals, together.",
        theme_color: "#6c5ce7",
        background_color: "#fff8ee",
        display: "standalone",
        start_url: "/",
        icons: [
          { src: "icon.svg", sizes: "any", type: "image/svg+xml", purpose: "any" },
        ],
      },
      workbox: {
        // Never cache API calls: stale family data would be confusing.
        navigateFallbackDenylist: [/^\/api/],
      },
    }),
  ],
  server: {
    port: 5173,
    proxy: {
      "/api": { target: process.env.DAYOPS_API ?? "http://localhost:8080", changeOrigin: true },
    },
  },
  test: {
    environment: "node",
  },
});
