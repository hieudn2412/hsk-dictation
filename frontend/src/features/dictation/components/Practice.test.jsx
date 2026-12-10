import {
  act,
  fireEvent,
  render,
  screen,
  waitFor,
} from "@testing-library/react";
import { beforeEach, expect, it, vi } from "vitest";
import Practice from "./Practice.jsx";
import { api } from "../api/index.js";

vi.mock("../api/index.js", () => ({ api: vi.fn() }));
const lesson = {
  id: "HSK3_L1_TEST_Q01_T01",
  audioUrl: "/api/lessons/HSK3_L1_TEST_Q01_T01/audio",
  durationSeconds: 3,
  characterCount: 6,
  lengthBand: "short",
  reviewStatus: "approved", hskLevel: 1, hskVersion: "3.0",
};
const result = {
  grading: {
    correct: true,
    score: 100,
    editDistance: 0,
    characters: Array.from("我今天去学校", (char) => ({
      type: "correct",
      actual: char,
    })),
  },
};
beforeEach(() => {
  vi.mocked(api).mockReset();
});

it("submits once, reveals feedback only after the API response and moves to the next lesson", async () => {
  let resolve;
  vi.mocked(api).mockReturnValue(
    new Promise((done) => {
      resolve = done;
    }),
  );
  const next = vi.fn();
  render(
    <Practice
      lesson={lesson}
      number={1}
      total={100}
      onNext={next}
      hasNext
      onAttempt={() => {}}
    />,
  );
  const input = screen.getByRole("textbox");
  expect(screen.queryByRole("region", { name: "Kết quả chấm bài" })).toBeNull();
  fireEvent.change(input, { target: { value: "我今天去学校" } });
  fireEvent.keyDown(input, { key: "Enter" });
  fireEvent.keyDown(input, { key: "Enter" });
  expect(api).toHaveBeenCalledOnce();
  expect(api.mock.calls[0][0]).toBe("/lessons/HSK3_L1_TEST_Q01_T01/attempts");
  expect(JSON.parse(api.mock.calls[0][1].body)).toEqual({
    answer: "我今天去学校",
  });
  await act(async () => resolve(result));
  await waitFor(() =>
    expect(
      screen.getByRole("region", { name: "Kết quả chấm bài" }).textContent,
    ).toContain("Bạn đã viết chính xác"),
  );
  expect(input.readOnly).toBe(false);
  expect(screen.queryByRole("region", { name: "Đáp án tham khảo" })).toBeNull();
  expect(screen.queryByText("wǒ jīn tiān qù xué xiào")).toBeNull();
  expect(screen.getByRole("button", { name: "Hiện đáp án" })).toBeTruthy();
  expect(api).toHaveBeenCalledOnce();
  fireEvent.click(screen.getByRole("button", { name: "Câu tiếp theo" }));
  expect(next).toHaveBeenCalledOnce();
});

it("replays audio on Tab, pulses for 100 ms and switches the requested playback speeds", () => {
  vi.useFakeTimers();
  const { container } = render(
    <Practice
      lesson={lesson}
      number={1}
      total={100}
      onNext={() => {}}
      hasNext
      onAttempt={() => {}}
    />,
  );
  const audio = container.querySelector("audio");
  audio.currentTime = 2;
  fireEvent.keyDown(screen.getByRole("textbox"), { key: "Tab" });
  expect(audio.currentTime).toBe(0);
  expect(audio.play).toHaveBeenCalledOnce();
  expect(container.querySelector(".play-button.is-flashing")).not.toBeNull();
  audio.currentTime = 1.5;
  fireEvent.timeUpdate(audio);
  expect(container.querySelectorAll(".waveform i.heard")).toHaveLength(16);
  act(() => vi.advanceTimersByTime(100));
  expect(container.querySelector(".play-button.is-flashing")).toBeNull();
  fireEvent.click(screen.getByRole("button", { name: "0.8x" }));
  expect(audio.playbackRate).toBe(0.8);
  fireEvent.click(screen.getByRole("button", { name: "1.2x" }));
  expect(audio.playbackRate).toBe(1.2);
  expect(container.querySelectorAll(".waveform i")).toHaveLength(32);
});

it("shows a failed API submission without discarding the learner's answer", async () => {
  vi.mocked(api).mockRejectedValue(new Error("Mất kết nối"));
  render(
    <Practice
      lesson={lesson}
      number={1}
      total={100}
      onNext={() => {}}
      hasNext
      onAttempt={() => {}}
    />,
  );
  fireEvent.change(screen.getByRole("textbox"), {
    target: { value: "我今天去学校" },
  });
  fireEvent.click(
    screen.getByRole("button", { name: "Kiểm tra", exact: true }),
  );
  expect(api).toHaveBeenCalledOnce();
  await waitFor(() =>
    expect(screen.getByRole("alert").textContent).toContain("Mất kết nối"),
  );
  expect(screen.getByRole("textbox").value).toBe("我今天去学校");
  expect(screen.getByRole("textbox").readOnly).toBe(false);
});

it("fetches and displays the answer and pinyin only after an explicit reveal, and can hide them again", async () => {
  let resolveAnswer;
  vi.mocked(api)
    .mockResolvedValueOnce(result)
    .mockImplementationOnce(
      () =>
        new Promise((resolve) => {
          resolveAnswer = resolve;
        }),
    );
  const { container } = render(
    <Practice lesson={lesson} number={1} total={100} hasNext />,
  );
  fireEvent.change(screen.getByRole("textbox"), {
    target: { value: "我今天去学校" },
  });
  fireEvent.click(
    screen.getByRole("button", { name: "Kiểm tra", exact: true }),
  );
  const reveal = await screen.findByRole("button", { name: "Hiện đáp án" });
  expect(container.querySelector(".pinyin")).toBeNull();
  fireEvent.click(reveal);
  fireEvent.click(reveal);
  expect(api).toHaveBeenCalledTimes(2);
  expect(api.mock.calls[1][0]).toBe("/lessons/HSK3_L1_TEST_Q01_T01/answer");
  expect(screen.queryByRole("region", { name: "Đáp án tham khảo" })).toBeNull();
  await act(async () =>
    resolveAnswer({
      correctAnswer: "我今天去学校",
      pinyin: "wǒ jīn tiān qù xué xiào",
    }),
  );
  expect(
    screen.getByRole("region", { name: "Đáp án tham khảo" }).textContent,
  ).toContain("我今天去学校");
  expect(screen.getByText("wǒ jīn tiān qù xué xiào")).toBeTruthy();
  // Aligned pinyin is shown above each character; the plain line stays for screen readers.
  expect(
    [...container.querySelectorAll(".ruby-answer ruby")].map(
      (node) => `${node.firstChild.textContent}:${node.querySelector("rt").textContent}`,
    ),
  ).toEqual(["我:wǒ", "今:jīn", "天:tiān", "去:qù", "学:xué", "校:xiào"]);
  expect(container.querySelector(".pinyin").classList.contains("sr-only")).toBe(true);
  fireEvent.click(screen.getByRole("button", { name: "Ẩn đáp án" }));
  expect(screen.queryByRole("region", { name: "Đáp án tham khảo" })).toBeNull();
  expect(container.querySelector(".pinyin")).toBeNull();
});

it("clears stale colors on edit, allows another check and ignores a cancelled reveal response", async () => {
  let resolveAnswer;
  vi.mocked(api)
    .mockResolvedValueOnce(result)
    .mockImplementationOnce(
      () =>
        new Promise((resolve) => {
          resolveAnswer = resolve;
        }),
    )
    .mockResolvedValueOnce(result);
  const { container } = render(
    <Practice lesson={lesson} number={1} total={100} hasNext />,
  );
  const input = screen.getByRole("textbox");
  fireEvent.change(input, { target: { value: "我今天去学校" } });
  fireEvent.click(
    screen.getByRole("button", { name: "Kiểm tra", exact: true }),
  );
  fireEvent.click(await screen.findByRole("button", { name: "Hiện đáp án" }));
  fireEvent.change(input, { target: { value: "我今天去学效" } });
  expect(container.querySelector(".character-slot.correct")).toBeNull();
  expect(api.mock.calls[1][1].signal.aborted).toBe(true);
  await act(async () =>
    resolveAnswer({
      correctAnswer: "我今天去学校",
      pinyin: "wǒ jīn tiān qù xué xiào",
    }),
  );
  expect(screen.queryByRole("region", { name: "Đáp án tham khảo" })).toBeNull();
  expect(input.value).toBe("我今天去学效");
  fireEvent.click(
    screen.getByRole("button", { name: "Kiểm tra", exact: true }),
  );
  await screen.findByRole("button", { name: "Hiện đáp án" });
  expect(api).toHaveBeenCalledTimes(3);
  expect(JSON.parse(api.mock.calls[2][1].body)).toEqual({
    answer: "我今天去学效",
  });
});

it("preserves check feedback if revealing the answer fails and allows retrying", async () => {
  vi.mocked(api)
    .mockResolvedValueOnce(result)
    .mockRejectedValueOnce(new Error("Mất kết nối"))
    .mockResolvedValueOnce({
      correctAnswer: "我今天去学校",
      pinyin: "wǒ jīn tiān qù xué xiào",
    });
  render(<Practice lesson={lesson} number={1} total={100} hasNext />);
  fireEvent.change(screen.getByRole("textbox"), {
    target: { value: "我今天去学校" },
  });
  fireEvent.click(
    screen.getByRole("button", { name: "Kiểm tra", exact: true }),
  );
  fireEvent.click(await screen.findByRole("button", { name: "Hiện đáp án" }));
  expect((await screen.findByRole("alert")).textContent).toContain(
    "Mất kết nối",
  );
  expect(screen.getByRole("region", { name: "Kết quả chấm bài" })).toBeTruthy();
  expect(screen.queryByRole("region", { name: "Đáp án tham khảo" })).toBeNull();
  fireEvent.click(screen.getByRole("button", { name: "Hiện đáp án" }));
  expect(
    await screen.findByRole("region", { name: "Đáp án tham khảo" }),
  ).toBeTruthy();
  expect(screen.queryByRole("alert")).toBeNull();
});
