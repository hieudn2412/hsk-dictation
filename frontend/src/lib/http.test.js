import { afterEach, beforeEach, expect, it, vi } from "vitest";
import { api } from "./http.js";

function respond(status, body) {
  return { status, ok: status >= 200 && status < 300, json: async () => body };
}
function clearCookie() {
  document.cookie = "XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/";
}
beforeEach(() => { clearCookie(); vi.stubGlobal("fetch", vi.fn(async () => respond(200, { ok: true }))); });
afterEach(() => { clearCookie(); vi.unstubAllGlobals(); });

it("sends the CSRF cookie back as a header on state-changing requests only", async () => {
  document.cookie = "XSRF-TOKEN=abc%3D123; path=/";
  await api("/lessons");
  await api("/lessons/x/attempts", { method: "POST", body: "{}" });
  const [[, get], [, post]] = fetch.mock.calls;
  expect(get.headers["X-XSRF-TOKEN"]).toBeUndefined();
  expect(post.headers["X-XSRF-TOKEN"]).toBe("abc=123");
  expect(post.credentials).toBe("include");
  expect(post.method).toBe("POST");
});

it("fetches a token first when the cookie was rotated away", async () => {
  fetch.mockImplementationOnce(async () => { document.cookie = "XSRF-TOKEN=fresh; path=/"; return respond(200, {}); });
  await api("/auth/logout", { method: "POST" });
  expect(fetch.mock.calls[0][0]).toBe("/api/auth/me");
  expect(fetch.mock.calls[1][0]).toBe("/api/auth/logout");
  expect(fetch.mock.calls[1][1].headers["X-XSRF-TOKEN"]).toBe("fresh");
});

it("returns null for empty 204 responses and surfaces server messages", async () => {
  document.cookie = "XSRF-TOKEN=t; path=/";
  fetch.mockResolvedValueOnce(respond(204));
  expect(await api("/auth/logout", { method: "POST" })).toBeNull();
  fetch.mockResolvedValueOnce(respond(401, { message: "Email hoặc mật khẩu không đúng" }));
  await expect(api("/auth/login", { method: "POST" })).rejects.toThrow("Email hoặc mật khẩu không đúng");
  fetch.mockResolvedValueOnce({ status: 500, ok: false, json: async () => { throw new Error("html"); } });
  await expect(api("/catalog")).rejects.toThrow("Không thể tải dữ liệu (500).");
});
