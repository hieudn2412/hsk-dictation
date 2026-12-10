const SAFE_METHODS = ["GET", "HEAD", "OPTIONS"];

/** Spring Security issues the CSRF token in a readable cookie; state-changing requests echo it back. */
export function csrfToken() {
  const match = document.cookie.match(/(?:^|;\s*)XSRF-TOKEN=([^;]*)/);
  return match ? decodeURIComponent(match[1]) : "";
}

export async function api(path, options = {}) {
  const method = (options.method || "GET").toUpperCase();
  const headers = { "Content-Type": "application/json", ...options.headers };
  if (!SAFE_METHODS.includes(method)) {
    // The token is rotated at sign-in/out; fetch a fresh one if the cookie is gone.
    if (!csrfToken())
      await fetch("/api/auth/me", { credentials: "include" }).catch(() => {});
    const token = csrfToken();
    if (token) headers["X-XSRF-TOKEN"] = token;
  }
  const response = await fetch(`/api${path}`, {
    credentials: "include",
    ...options,
    headers,
  });
  if (response.status === 204) return null;
  const body = await response.json().catch(() => ({}));
  if (!response.ok)
    throw new Error(
      body.message || `Không thể tải dữ liệu (${response.status}).`,
    );
  return body;
}
