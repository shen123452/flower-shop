import { defineConfig } from "vite";
import vue from "@vitejs/plugin-vue";

export default defineConfig({
  plugins: [vue()],
  base: "/client/",
  build: {
    outDir: "../src/main/resources/static/client",
    emptyOutDir: true
  },
  server: {
    port: 5174,
    proxy: {
      "/api": "http://localhost:8088"
    }
  },
  preview: {
    port: 4174
  }
});
