import { fireEvent, render, screen, waitFor, within } from "@testing-library/react";
import { beforeEach, expect, it, vi } from "vitest";
import App from "./App.jsx";
import { api } from "../features/dictation/api/index.js";
import { api as authApi } from "../features/auth/api/index.js";

vi.mock("../features/dictation/api/index.js", () => ({ api: vi.fn() }));
vi.mock("../features/auth/api/index.js", () => ({ api: vi.fn() }));
const guest = { user: null, googleEnabled: false };
const catalog = { source: "HSK 3.0", hskVersion: "3.0", totalLessons: 30,
  sourceUrl: "https://www.chinesetest.cn/", attribution: "CTI / CLEC",
  hskLevels: [{level: 1, count: 15}, {level: 2, count: 15}] };
function browse(path) {
  if (path === "/catalog") return catalog;
  if (path.startsWith("/attempts")) return { items: [], totalElements: 0, totalPages: 0, page: 0, size: 5 };
  const query = new URL("http://localhost" + path).searchParams;
  const page = Number(query.get("page") || 0), level = Number(query.get("hskLevel"));
  const rows = [1, 2].flatMap(hskLevel => Array.from({length: 15}, (_, i) => {
    const id = "HSK3_L" + hskLevel + "_TEST_Q" + String(i+1).padStart(2, "0") + "_T01";
    return {id, hskLevel, hskVersion: "3.0", characterCount: 6, lengthBand: "short",
      durationSeconds: 3, reviewStatus: "approved", audioUrl: "/api/lessons/" + id + "/audio"};
  })).filter(row => (!level || row.hskLevel === level) && (!query.get("band") || query.get("band") === row.lengthBand));
  return { items: rows.slice(page*6, page*6+6), totalElements: rows.length,
    totalPages: Math.ceil(rows.length/6), page };
}
beforeEach(() => {
  sessionStorage.clear(); localStorage.clear(); delete document.documentElement.dataset.theme;
  api.mockReset(); api.mockImplementation(async path => browse(path));
  authApi.mockReset(); authApi.mockImplementation(async () => guest);
  window.history.replaceState(null, "", "/");
});
const source = container => container.querySelector("audio").getAttribute("src");
async function openPicker() {
  fireEvent.click(screen.getByRole("button", {name: "Chọn câu"}));
  await screen.findByRole("button", {name: /HSK 1 · Câu 01/});
}
function chooseLevel(level) {
  fireEvent.click(within(screen.getByRole("group", {name: "Trình độ HSK"})).getByRole("button", {name: "HSK " + level + " 15"}));
}

it("starts at HSK 1 and preserves draft when previewing level and length then closing", async () => {
  const {container} = render(<App />);
  await screen.findByRole("textbox");
  expect(api.mock.calls[0][0]).toContain("hskLevel=1");
  fireEvent.change(screen.getByRole("textbox"), {target: {value: "你好"}});
  await openPicker();
  chooseLevel(2);
  await screen.findByRole("button", {name: /HSK 2 · Câu 01/});
  fireEvent.click(screen.getByRole("button", {name: "Ngắn", exact: true}));
  await waitFor(() => expect(api.mock.calls.some(([path]) => path.includes("band=short&hskLevel=2"))).toBe(true));
  fireEvent.click(screen.getByRole("button", {name: "Đóng cửa sổ"}));
  expect(screen.getByRole("textbox").value).toBe("你好");
  expect(source(container)).toContain("HSK3_L1_TEST_Q01");
});

it("commits level selection, resets page, remembers selection and navigates within the level", async () => {
  const {container} = render(<App />);
  await screen.findByRole("textbox");
  await openPicker();
  fireEvent.click(screen.getByRole("button", {name: "Trang sau"}));
  await screen.findByRole("button", {name: /HSK 1 · Câu 07/});
  chooseLevel(2);
  fireEvent.click(await screen.findByRole("button", {name: /HSK 2 · Câu 01/}));
  expect(source(container)).toContain("HSK3_L2_TEST_Q01");
  for (let i=0; i<6; i++) fireEvent.click(screen.getByRole("button", {name: "Câu sau", exact: true}));
  await waitFor(() => expect(source(container)).toContain("HSK3_L2_TEST_Q07"));
  fireEvent.click(screen.getByRole("button", {name: "Câu trước", exact: true}));
  await waitFor(() => expect(source(container)).toContain("HSK3_L2_TEST_Q06"));
  fireEvent.click(screen.getByRole("button", {name: "Chọn câu"}));
  await screen.findByRole("button", {name: /HSK 2 · Câu 01/});
  expect(within(screen.getByRole("group", {name: "Trình độ HSK"})).getByRole("button", {name: "HSK 2 15"}).getAttribute("aria-pressed")).toBe("true");
});

it("keeps lesson and draft when the next page fails", async () => {
  const {container} = render(<App />);
  await screen.findByRole("textbox");
  for (let i=0;i<5;i++) fireEvent.click(screen.getByRole("button", {name: "Câu sau", exact: true}));
  fireEvent.change(screen.getByRole("textbox"), {target: {value: "我的草稿"}});
  api.mockImplementation(async path => { if(path.includes("page=1")) throw new Error("Không tải được bài"); return browse(path); });
  fireEvent.click(screen.getByRole("button", {name: "Câu sau", exact: true}));
  await screen.findByRole("alert");
  expect(source(container)).toContain("HSK3_L1_TEST_Q06");
  expect(screen.getByRole("textbox").value).toBe("我的草稿");
});

it("supports all levels, empty length groups and a picker fetch error without changing lesson", async () => {
  const {container} = render(<App />);
  await screen.findByRole("textbox");
  await openPicker();
  fireEvent.click(within(screen.getByRole("group", {name: "Trình độ HSK"})).getByRole("button", {name: "Tất cả 30"}));
  await waitFor(() => expect(api.mock.calls.at(-1)[0]).not.toContain("hskLevel="));
  fireEvent.click(screen.getByRole("button", {name: "Dài", exact: true}));
  await screen.findByText("Chưa có câu trong nhóm này.");
  api.mockRejectedValue(new Error("Lỗi mạng"));
  chooseLevel(2);
  await screen.findByRole("alert");
  fireEvent.click(screen.getByRole("button", {name: "Đóng cửa sổ"}));
  expect(source(container)).toContain("HSK3_L1_TEST_Q01");
});

it("labels official audio and project-authored transcription in the source panel", async () => {
  render(<App />);
  await screen.findByRole("textbox");
  fireEvent.click(screen.getByRole("button", {name: "Cách học"}));
  fireEvent.click(screen.getByRole("button", {name: "Nguồn bài"}));
  const link = await screen.findByRole("link", {name: "HSK 3.0"});
  expect(link.getAttribute("href")).toBe("https://www.chinesetest.cn/");
  expect(link.parentElement.textContent).toContain("30 câu");
  expect(link.parentElement.textContent).toContain("bản chép và pinyin do dự án biên soạn");
});

it("retains a committed level across reloads in the same browser session", async () => {
  const first = render(<App />);
  await screen.findByRole("textbox");
  await openPicker(); chooseLevel(2);
  fireEvent.click(await screen.findByRole("button", {name: /HSK 2 · Câu 01/}));
  first.unmount();
  const second = render(<App />);
  await screen.findByRole("textbox");
  expect(source(second.container)).toContain("HSK3_L2_TEST_Q01");
});

it("restores the exact lesson position after a reload in the same browser session", async () => {
  const first = render(<App />);
  await screen.findByRole("textbox");
  for (let i=0; i<6; i++) fireEvent.click(screen.getByRole("button", {name: "Câu sau", exact: true}));
  await waitFor(() => expect(source(first.container)).toContain("HSK3_L1_TEST_Q07"));
  fireEvent.click(screen.getByRole("button", {name: "Câu sau", exact: true}));
  await waitFor(() => expect(source(first.container)).toContain("HSK3_L1_TEST_Q08"));
  first.unmount();
  const second = render(<App />);
  await screen.findByRole("textbox");
  await waitFor(() => expect(source(second.container)).toContain("HSK3_L1_TEST_Q08"));
  expect(api.mock.calls.some(([path]) => path.includes("page=1"))).toBe(true);
});

it("falls back to the first page when a remembered page no longer exists", async () => {
  sessionStorage.setItem("tingxie:hsk-filter", JSON.stringify({ band: "", hskLevel: 1, page: 9, selected: 3 }));
  const {container} = render(<App />);
  await screen.findByRole("textbox");
  await waitFor(() => expect(source(container)).toContain("HSK3_L1_TEST_Q01"));
});

it("ignores malformed remembered positions", async () => {
  sessionStorage.setItem("tingxie:hsk-filter", JSON.stringify({ hskLevel: 2, page: -4, selected: "x" }));
  const {container} = render(<App />);
  await screen.findByRole("textbox");
  expect(source(container)).toContain("HSK3_L2_TEST_Q01");
});

it("disables length filters that have no lessons for the selected level", async () => {
  catalog.bandCounts = [1, 2].flatMap(hskLevel => [
    {hskLevel, band: "short", count: 12}, {hskLevel, band: "medium", count: hskLevel === 1 ? 3 : 0},
    {hskLevel, band: "long", count: 0}]);
  try {
    render(<App />);
    await screen.findByRole("textbox");
    await openPicker();
    const lengths = screen.getByRole("group", {name: "Độ dài câu"});
    await waitFor(() => expect(within(lengths).getByRole("button", {name: "Dài 0"}).disabled).toBe(true));
    expect(within(lengths).getByRole("button", {name: "Vừa 3"}).disabled).toBe(false);
    expect(within(lengths).getByRole("button", {name: "Ngắn 12"}).disabled).toBe(false);
    chooseLevel(2);
    await waitFor(() => expect(within(lengths).getByRole("button", {name: "Vừa 0"}).disabled).toBe(true));
    fireEvent.click(within(screen.getByRole("group", {name: "Trình độ HSK"})).getByRole("button", {name: "Tất cả 30"}));
    await waitFor(() => expect(within(lengths).getByRole("button", {name: "Vừa 3"}).disabled).toBe(false));
  } finally { delete catalog.bandCounts; }
});

const learner = { id: "u1", email: "mai@example.com", displayName: "Mai", passwordLogin: true, googleLinked: false };

it("signs in with email, shows the account and switches history to the account", async () => {
  let session = { user: null, googleEnabled: true };
  authApi.mockImplementation(async (path, options) => {
    if (path === "/auth/login") {
      expect(options.method).toBe("POST");
      expect(JSON.parse(options.body)).toEqual({ email: "mai@example.com", password: "matkhau123" });
      session = { user: learner, googleEnabled: true };
    }
    return session;
  });
  render(<App />);
  await screen.findByRole("textbox");
  fireEvent.click(await screen.findByRole("button", {name: "Đăng nhập"}));
  const dialog = await screen.findByRole("dialog");
  expect(within(dialog).getByRole("link", {name: "Tiếp tục với Google"}).getAttribute("href")).toBe("/oauth2/authorization/google");
  fireEvent.change(within(dialog).getByLabelText("Email"), {target: {value: "mai@example.com"}});
  fireEvent.change(within(dialog).getByLabelText("Mật khẩu"), {target: {value: "matkhau123"}});
  fireEvent.click(dialog.querySelector('button[type="submit"]'));
  const account = await screen.findByRole("button", {name: "Tài khoản Mai"});
  expect(screen.queryByRole("dialog")).toBeNull();
  fireEvent.click(screen.getByRole("button", {name: "Lịch sử luyện tập"}));
  expect(await screen.findByText("0 lượt luyện của tài khoản, trên mọi thiết bị.")).toBeTruthy();
  fireEvent.click(screen.getByRole("button", {name: "Đóng cửa sổ"}));
  fireEvent.click(account);
  expect(await screen.findByText("mai@example.com")).toBeTruthy();
});

it("registers with a display name and keeps the dialog open with the server message on failure", async () => {
  let session = guest;
  authApi.mockImplementation(async (path, options) => {
    if (path === "/auth/register") {
      const body = JSON.parse(options.body);
      if (body.email === "dup@example.com") throw new Error("Email này đã được đăng ký");
      expect(body).toEqual({ email: "new@example.com", password: "matkhau123", displayName: "Lan" });
      session = { user: { ...learner, email: body.email, displayName: "Lan" }, googleEnabled: false };
    }
    return session;
  });
  render(<App />);
  await screen.findByRole("textbox");
  fireEvent.click(await screen.findByRole("button", {name: "Đăng nhập"}));
  const dialog = await screen.findByRole("dialog");
  expect(within(dialog).queryByRole("link", {name: "Tiếp tục với Google"})).toBeNull();
  fireEvent.click(within(dialog).getByRole("button", {name: "Đăng ký"}));
  fireEvent.change(within(dialog).getByLabelText("Tên hiển thị"), {target: {value: "Lan"}});
  fireEvent.change(within(dialog).getByLabelText("Email"), {target: {value: "dup@example.com"}});
  fireEvent.change(within(dialog).getByLabelText("Mật khẩu"), {target: {value: "matkhau123"}});
  fireEvent.click(within(dialog).getByRole("button", {name: "Tạo tài khoản"}));
  expect((await within(dialog).findByRole("alert")).textContent).toBe("Email này đã được đăng ký");
  fireEvent.change(within(dialog).getByLabelText("Email"), {target: {value: "new@example.com"}});
  fireEvent.click(within(dialog).getByRole("button", {name: "Tạo tài khoản"}));
  expect(await screen.findByRole("button", {name: "Tài khoản Lan"})).toBeTruthy();
});

it("signs out back to guest history", async () => {
  let session = { user: learner, googleEnabled: false };
  authApi.mockImplementation(async path => {
    if (path === "/auth/logout") { session = guest; return null; }
    return session;
  });
  render(<App />);
  await screen.findByRole("textbox");
  fireEvent.click(await screen.findByRole("button", {name: "Tài khoản Mai"}));
  fireEvent.click(await screen.findByRole("button", {name: "Đăng xuất"}));
  expect(await screen.findByRole("button", {name: "Đăng nhập"})).toBeTruthy();
  expect(authApi.mock.calls.some(([path, options]) => path === "/auth/logout" && options.method === "POST")).toBe(true);
  fireEvent.click(screen.getByRole("button", {name: "Lịch sử luyện tập"}));
  expect(await screen.findByText(/20 lượt gần nhất trong phiên trình duyệt này/)).toBeTruthy();
});

it("explains a failed Google sign-in and removes the error from the address bar", async () => {
  window.history.replaceState(null, "", "/?auth_error=google");
  render(<App />);
  await screen.findByRole("textbox");
  expect(screen.getByRole("alert").textContent).toContain("Đăng nhập Google chưa thành công");
  expect(window.location.search).toBe("");
  fireEvent.click(screen.getByRole("button", {name: "Đóng"}));
  expect(screen.queryByText(/Đăng nhập Google chưa thành công/)).toBeNull();
});

it("keeps practising as a guest when the account service is unreachable", async () => {
  authApi.mockRejectedValue(new Error("offline"));
  const {container} = render(<App />);
  await screen.findByRole("textbox");
  await waitFor(() => expect(screen.getByRole("button", {name: "Đăng nhập"}).disabled).toBe(false));
  expect(source(container)).toContain("HSK3_L1_TEST_Q01");
});

it("pages account history from the server", async () => {
  authApi.mockImplementation(async () => ({ user: learner, googleEnabled: false }));
  const attempts = Array.from({length: 12}, (_, i) => ({ id: "a" + i, lessonId: "L", submittedAnswer: "答案" + i,
    score: 90, correct: false, createdAt: "2026-12-10T07:00:00Z" }));
  api.mockImplementation(async path => {
    if (!path.startsWith("/attempts")) return browse(path);
    const query = new URL("http://localhost" + path).searchParams;
    const page = Number(query.get("page")), size = Number(query.get("size"));
    return { items: attempts.slice(page*size, page*size+size), totalElements: 12, totalPages: Math.ceil(12/size), page, size };
  });
  render(<App />);
  await screen.findByRole("textbox");
  fireEvent.click(screen.getByRole("button", {name: "Lịch sử luyện tập"}));
  expect(await screen.findByText("答案0")).toBeTruthy();
  expect(screen.getByText("12 lượt luyện của tài khoản, trên mọi thiết bị.")).toBeTruthy();
  expect(screen.getByText("1 / 3")).toBeTruthy();
  fireEvent.click(screen.getByRole("button", {name: "Sau"}));
  expect(await screen.findByText("答案5")).toBeTruthy();
  expect(screen.queryByText("答案0")).toBeNull();
  expect(api.mock.calls.some(([path]) => path === "/attempts?page=1&size=5")).toBe(true);
  fireEvent.click(screen.getByRole("button", {name: "Sau"}));
  expect(await screen.findByText("答案10")).toBeTruthy();
  expect(screen.getByRole("button", {name: "Sau"}).disabled).toBe(true);
});

it("marks lessons in the picker from recent attempts and says when only recent ones count", async () => {
  const attempt = (lessonId, correct) => ({ id: lessonId + correct, lessonId, submittedAnswer: "你好",
    score: correct ? 100 : 40, correct, createdAt: "2026-01-01T00:00:00Z" });
  api.mockImplementation(async path => path.startsWith("/attempts")
    ? { items: [attempt("HSK3_L1_TEST_Q02_T01", false), attempt("HSK3_L1_TEST_Q01_T01", false),
        attempt("HSK3_L1_TEST_Q01_T01", true)], totalElements: 75, totalPages: 2, page: 0, size: 50 }
    : browse(path));
  render(<App />);
  await screen.findByRole("textbox");
  await openPicker();
  expect(api.mock.calls.some(([path]) => path === "/attempts?page=0&size=50")).toBe(true);
  // Any correct attempt marks the lesson done, even when a later one was wrong.
  expect(await screen.findByRole("button", {name: /HSK 1 · Câu 01.*Đã đúng/})).toBeTruthy();
  expect(screen.getByRole("button", {name: /HSK 1 · Câu 02.*Đã thử/})).toBeTruthy();
  expect(screen.getByRole("button", {name: /HSK 1 · Câu 03/}).textContent).not.toMatch(/Đã (đúng|thử)/);
  expect(screen.getByText(/dựa trên 50 lượt luyện gần nhất/)).toBeTruthy();
});

it("opens on paper, switches to ink from the header and remembers the choice", async () => {
  const meta = document.createElement("meta");
  meta.name = "theme-color";
  document.head.append(meta);
  const first = render(<App />);
  await screen.findByRole("textbox");
  expect(document.documentElement.dataset.theme).toBeUndefined();
  expect(meta.content).toBe("#f5efe3");
  fireEvent.click(screen.getByRole("button", {name: "Chuyển sang nền tối"}));
  expect(document.documentElement.dataset.theme).toBe("dark");
  expect(meta.content).toBe("#16130f");
  expect(localStorage.getItem("tingxie:theme")).toBe("dark");
  first.unmount();
  render(<App />);
  await screen.findByRole("textbox");
  expect(document.documentElement.dataset.theme).toBe("dark");
  fireEvent.click(screen.getByRole("button", {name: "Chuyển sang nền sáng"}));
  expect(document.documentElement.dataset.theme).toBeUndefined();
  expect(localStorage.getItem("tingxie:theme")).toBe("light");
  meta.remove();
});
