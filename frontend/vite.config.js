import { readFileSync } from "node:fs";
import { defineConfig, loadEnv } from "vite";
import react from "@vitejs/plugin-react";
import tailwindcss from "@tailwindcss/vite";

/**
 * Settings that differ between environments. They come from .env.development locally and from the Vercel project
 * settings in production. There are no defaults: a missing one stops the dev server or the build with its name,
 * instead of quietly building a site that talks to localhost.
 *  - VITE_API_BASE_URL:      the API. Locally http://localhost:8080/jobleaf; in production /jobleaf (same domain,
 *                            Vercel forwards it to the backend on Render, see vercel.json)
 *  - VITE_SITE_URL:          the site's own address, without a trailing slash (SEO: canonical, sitemap, robots)
 *  - VITE_TURNSTILE_SITE_KEY: the public key of the Cloudflare Turnstile widget
 */
const REQUIRED_ENV = ["VITE_API_BASE_URL", "VITE_SITE_URL", "VITE_TURNSTILE_SITE_KEY"];

const requireEnv = (env) => {
  const missing = REQUIRED_ENV.filter((name) => !env[name]);
  if (missing.length > 0) {
    throw new Error(`Missing environment variables: ${missing.join(", ")} (see frontend/.env.development)`);
  }
};

/**
 * Adds a Content-Security-Policy to index.html in production builds only:
 * the dev server injects inline scripts for hot reload, which a strict CSP would block.
 * Injected <script> tags or scripts from other domains will not run in the built app.
 * The same policy is sent as a header by vercel.json (and public/.htaccess on Apache); a header can also say
 * frame-ancestors, which a <meta> tag can not.
 */
const contentSecurityPolicy = (apiBaseUrl) => {
  // A relative API address (/jobleaf) is on the site's own domain, already covered by 'self'
  const apiOrigin = apiBaseUrl.startsWith("http") ? ` ${new URL(apiBaseUrl).origin}` : "";
  return {
    name: "content-security-policy",
    apply: "build",
    transformIndexHtml: () => [
      {
        tag: "meta",
        attrs: {
          "http-equiv": "Content-Security-Policy",
          content: [
            "default-src 'self'",
            // Cloudflare Turnstile ("Verify you are human"): its script, and the iframe the checkbox lives in
            "script-src 'self' https://challenges.cloudflare.com",
            "frame-src https://challenges.cloudflare.com",
            "style-src 'self' 'unsafe-inline' https://fonts.googleapis.com",
            "font-src 'self' https://fonts.gstatic.com data:",
            // blob: profile pictures and resumes loaded through the API; https: company logos on other sites
            "img-src 'self' data: blob: https:",
            `connect-src 'self'${apiOrigin} https://challenges.cloudflare.com`,
            "object-src 'none'",
            "base-uri 'self'",
            "form-action 'self'",
          ].join("; "),
        },
        injectTo: "head-prepend",
      },
    ],
  };
};

/**
 * robots.txt and sitemap.xml must contain the site's real address, so they are written from the templates in
 * seo/ with VITE_SITE_URL filled in: as files of the build, and served by the dev server too.
 * (index.html uses %VITE_SITE_URL% directly; Vite fills in VITE_ variables there by itself.)
 */
const seoFiles = (siteUrl) => {
  const files = {
    "robots.txt": "text/plain",
    "sitemap.xml": "application/xml",
  };
  const render = (fileName) =>
    readFileSync(new URL(`./seo/${fileName}`, import.meta.url), "utf8").replaceAll("%VITE_SITE_URL%", siteUrl);

  return {
    name: "seo-files",
    generateBundle() {
      for (const fileName of Object.keys(files)) {
        this.emitFile({ type: "asset", fileName, source: render(fileName) });
      }
    },
    configureServer(server) {
      server.middlewares.use((request, response, next) => {
        const fileName = request.url?.slice(1);
        if (!files[fileName]) return next();
        response.setHeader("Content-Type", files[fileName]);
        response.end(render(fileName));
      });
    },
  };
};

// https://vite.dev/config/
export default defineConfig(({ mode }) => {
  // VITE_ variables from the .env files and from the environment (Vercel puts them in the environment)
  const env = loadEnv(mode, ".");
  requireEnv(env);

  return {
    plugins: [
      react(),
      tailwindcss(),
      contentSecurityPolicy(env.VITE_API_BASE_URL),
      seoFiles(env.VITE_SITE_URL),
    ],
  };
});
