import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    strictPort: true,
    proxy: {
      "/api": {
        target: process.env.API_PROXY_TARGET || "http://127.0.0.1:8080",
      },
      // Google sign-in is a browser redirect flow handled by Spring Security on the backend.
      "/oauth2": {
        target: process.env.API_PROXY_TARGET || "http://127.0.0.1:8080",
      },
      "/login/oauth2": {
        target: process.env.API_PROXY_TARGET || "http://127.0.0.1:8080",
      },
    },
  },
  preview: {
    port: 5173,
    strictPort: true,
    proxy: {
      "/api": {
        target: process.env.API_PROXY_TARGET || "http://127.0.0.1:8080",
      },
      // Google sign-in is a browser redirect flow handled by Spring Security on the backend.
      "/oauth2": {
        target: process.env.API_PROXY_TARGET || "http://127.0.0.1:8080",
      },
      "/login/oauth2": {
        target: process.env.API_PROXY_TARGET || "http://127.0.0.1:8080",
      },
    },
  },
});
