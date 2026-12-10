import { useState } from "react";
import { fireEvent, render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import CharacterInput from "./CharacterInput.jsx";
import { normalizeInput } from "../../../lib/inputText.js";

function Harness(props) {
  const [value, setValue] = useState("");
  return (
    <CharacterInput
      characterCount={6}
      value={value}
      onChange={setValue}
      onReplay={() => {}}
      onSubmit={() => {}}
      {...props}
    />
  );
}

describe("IME and keyboard input", () => {
  it("leaves preedit text intact, keeps the slots stable and never submits or replays while composing", () => {
    const submit = vi.fn();
    const replay = vi.fn();
    const { container } = render(
      <Harness onSubmit={submit} onReplay={replay} />,
    );
    const input = screen.getByRole("textbox");
    fireEvent.compositionStart(input);
    fireEvent.change(input, { target: { value: "nihaozhongguo" } });
    expect(input.value).toBe("nihaozhongguo");
    expect(container.querySelectorAll(".character-slot")).toHaveLength(6);
    expect(container.querySelector(".is-composing")).not.toBeNull();
    fireEvent.keyDown(input, { key: "Enter", keyCode: 229, isComposing: true });
    fireEvent.keyDown(input, { key: "Tab", isComposing: true });
    expect(submit).not.toHaveBeenCalled();
    expect(replay).not.toHaveBeenCalled();
    fireEvent.compositionEnd(input, {
      target: { value: "你好中国" },
      data: "你好中国",
    });
    expect(input.value).toBe("你好中国");
    expect(container.querySelector(".is-composing")).toBeNull();
  });

  it("does not interpret the Enter that commits an IME selection as a submission", () => {
    vi.useFakeTimers();
    const submit = vi.fn();
    render(<Harness onSubmit={submit} />);
    const input = screen.getByRole("textbox");
    fireEvent.compositionStart(input);
    fireEvent.compositionEnd(input, { target: { value: "你好" } });
    fireEvent.keyDown(input, { key: "Enter" });
    expect(submit).not.toHaveBeenCalled();
    vi.advanceTimersByTime(60);
    fireEvent.keyDown(input, { key: "Enter" });
    expect(submit).toHaveBeenCalledOnce();
  });

  it("uses Tab for replay while allowing Shift+Tab to leave the field", () => {
    const replay = vi.fn();
    render(<Harness onReplay={replay} />);
    const input = screen.getByRole("textbox");
    expect(fireEvent.keyDown(input, { key: "Tab" })).toBe(false);
    expect(replay).toHaveBeenCalledOnce();
    expect(fireEvent.keyDown(input, { key: "Tab", shiftKey: true })).toBe(true);
    expect(replay).toHaveBeenCalledOnce();
  });

  it("applies the length limit after composition ends, with an explicit message", () => {
    render(<Harness />);
    const input = screen.getByRole("textbox");
    fireEvent.change(input, { target: { value: "你好" } });
    fireEvent.compositionStart(input);
    fireEvent.change(input, { target: { value: "n".repeat(100) } });
    expect(input.value).toHaveLength(100);
    fireEvent.compositionEnd(input, { target: { value: "你".repeat(33) } });
    expect(input.value).toBe("你好");
    expect(screen.getByRole("alert").textContent).toContain("32");
  });
});

describe("checked feedback", () => {
  it("keeps the input editable and colors entered characters without exposing corrections or missing Hanzi", () => {
    const result = {
      grading: {
        characters: [
          { type: "correct", actual: "学" },
          { type: "incorrect", actual: "效" },
          { type: "incorrect", actual: "啊" },
        ],
      },
    };
    const { container } = render(<Harness value="学效啊" result={result} />);
    expect(screen.getByRole("textbox").readOnly).toBe(false);
    expect(
      container.querySelector(".correct .character-glyph").textContent,
    ).toBe("学");
    expect(container.querySelectorAll(".incorrect")).toHaveLength(2);
    expect(container.querySelectorAll(".ungraded")).toHaveLength(3);
    expect(container.querySelector(".character-correction")).toBeNull();
    expect(container.innerHTML).not.toContain("校");
    expect(container.innerHTML).not.toContain("好");
  });

  it("marks missing characters as gaps aligned with the score, without revealing them", () => {
    const result = {
      grading: {
        gapAtEnd: false,
        characters: [
          { type: "correct", actual: "我", gapBefore: false },
          { type: "correct", actual: "天", gapBefore: true },
          { type: "correct", actual: "去", gapBefore: false },
          { type: "correct", actual: "学", gapBefore: false },
          { type: "incorrect", actual: "效", gapBefore: false },
        ],
      },
    };
    const { container } = render(<Harness value="我天去学效" result={result} />);
    expect(container.querySelectorAll(".correct")).toHaveLength(4);
    expect(container.querySelectorAll(".incorrect")).toHaveLength(1);
    const gaps = container.querySelectorAll(".missing-mark");
    expect(gaps).toHaveLength(1);
    expect(gaps[0].classList.contains("before")).toBe(true);
    expect(gaps[0].closest(".character-slot").textContent).toBe("天");
    expect(container.innerHTML).not.toContain("今");
    expect(container.innerHTML).not.toContain("校");
  });

  it("marks a gap after the last typed character when the sentence ends early", () => {
    const result = {
      grading: {
        gapAtEnd: true,
        characters: [
          { type: "correct", actual: "我", gapBefore: false },
          { type: "correct", actual: "今", gapBefore: false },
        ],
      },
    };
    const { container } = render(<Harness value="我今" result={result} />);
    const gaps = container.querySelectorAll(".missing-mark.after");
    expect(gaps).toHaveLength(1);
    expect(gaps[0].closest(".character-slot").textContent).toBe("今");
    expect(gaps[0].closest(".character-slot").getAttribute("aria-label")).toContain("thiếu chữ phía sau");
  });

  it("uses the same punctuation and spacing policy without merging distinct Hanzi", () => {
    expect(normalizeInput(" 你好，世界！２０　个 ")).toBe("你好世界20个");
    expect(normalizeInput("他")).not.toBe(normalizeInput("她"));
  });
});
