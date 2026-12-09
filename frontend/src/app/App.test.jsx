import { fireEvent, render, screen, waitFor, within } from "@testing-library/react";
import { beforeEach, expect, it, vi } from "vitest";
import App from "./App.jsx";
import { api } from "../features/dictation/api/index.js";

vi.mock("../features/dictation/api/index.js", () => ({ api: vi.fn() }));
const catalog = { source: "HSK 3.0", hskVersion: "3.0", totalLessons: 30,
  sourceUrl: "https://www.chinesetest.cn/", attribution: "CTI / CLEC",
  hskLevels: [{level: 1, count: 15}, {level: 2, count: 15}] };
function browse(path) {
  if (path === "/catalog") return catalog;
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
beforeEach(() => { sessionStorage.clear(); api.mockReset(); api.mockImplementation(async path => browse(path)); });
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
