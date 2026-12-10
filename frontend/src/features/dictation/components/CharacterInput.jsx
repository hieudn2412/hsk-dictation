import {
  forwardRef,
  useEffect,
  useImperativeHandle,
  useLayoutEffect,
  useRef,
  useState,
} from "react";

import { normalizeInput } from "../../../lib/inputText.js";

const MAX_CHARACTERS = 32;
// Each 田字格 cell is this many em wide; keep in step with --cell-ratio in styles.css.
const CELL_RATIO = 1.3;

const CharacterInput = forwardRef(function CharacterInput(
  {
    value,
    onChange,
    characterCount,
    result,
    busy,
    onReplay,
    onSubmit,
    onCompositionChange,
  },
  ref,
) {
  const nativeInput = useRef(null);
  const surface = useRef(null);
  const composingRef = useRef(false);
  const compositionEndedAt = useRef(-Infinity);
  const lastCommitted = useRef(value);
  const [composing, setComposing] = useState(false);
  const [focused, setFocused] = useState(false);
  const [caret, setCaret] = useState(0);
  const [columns, setColumns] = useState(20);
  const [error, setError] = useState("");
  const characters = Array.from(
    normalizeInput(composing ? lastCommitted.current : value),
  );
  const feedback = result?.grading.characters;
  const count = Math.max(characterCount, characters.length);
  const columnCount = Math.max(1, Math.min(columns, count));
  const rows = Math.ceil(count / columnCount);

  useImperativeHandle(
    ref,
    () => ({
      focus: () => nativeInput.current?.focus(),
      isComposing: () => composingRef.current,
    }),
    [],
  );
  useLayoutEffect(() => {
    const element = surface.current;
    function resize() {
      const fontSize = parseFloat(getComputedStyle(element).fontSize) || 26;
      setColumns(
        Math.max(1, Math.floor(element.clientWidth / (fontSize * CELL_RATIO))),
      );
    }
    resize();
    const observer = new ResizeObserver(resize);
    observer.observe(element);
    return () => observer.disconnect();
  }, []);
  useEffect(() => {
    if (!value) {
      lastCommitted.current = "";
      setCaret(0);
    }
  }, [value]);

  function updateCaret(element) {
    setCaret(
      Array.from(normalizeInput(element.value.slice(0, element.selectionStart)))
        .length,
    );
  }
  function commit(next) {
    if (Array.from(normalizeInput(next)).length > MAX_CHARACTERS) {
      setError(`Nhập tối đa ${MAX_CHARACTERS} ký tự đã chọn từ bộ gõ.`);
      onChange(lastCommitted.current);
      return;
    }
    setError("");
    lastCommitted.current = next;
    onChange(next);
  }

  return (
    <div className={`input-block ${result ? "is-checked" : ""}`}>
      <div className="input-heading">
        <label htmlFor="answer">
          {result ? "CÂU BẠN ĐÃ VIẾT" : "VIẾT ĐIỀU BẠN NGHE"}
        </label>
        <span>
          {characters.length} / {characterCount} chữ
        </span>
      </div>
      <div
        ref={surface}
        data-rows={rows}
        className={`character-surface ${rows > 2 ? "is-dense" : ""} ${focused ? "is-focused" : ""} ${composing ? "is-composing" : ""}`}
        style={{ "--columns": columnCount, "--rows": rows }}
      >
        <div className="character-grid" lang="zh-CN" aria-hidden={!result}>
          {Array.from({ length: count }, (_, index) => {
            const item = feedback?.[index];
            const text = characters[index];
            const gapAfter =
              !!result?.grading.gapAtEnd && index === characters.length - 1;
            const label = item
              ? `${item.type === "correct" ? "Đúng" : "Chưa đúng"}: ${item.actual}` +
                (item.gapBefore ? " · thiếu chữ phía trước" : "") +
                (gapAfter ? " · thiếu chữ phía sau" : "")
              : undefined;
            const activeCaret =
              focused &&
              !composing &&
              (caret === index || (caret >= count && index === count - 1));
            return (
              <span
                key={index}
                className={`character-slot ${item?.type ?? "ungraded"} ${activeCaret ? "has-caret" : ""} ${caret >= count ? "caret-at-end" : ""}`}
                aria-label={label}
              >
                {item?.gapBefore && (
                  <span className="missing-mark before" aria-hidden="true" />
                )}
                {gapAfter && (
                  <span className="missing-mark after" aria-hidden="true" />
                )}
                <span className="character-glyph" aria-hidden={!!result}>
                  {text || "\u00a0"}
                </span>
              </span>
            );
          })}
        </div>
        <textarea
          ref={nativeInput}
          id="answer"
          className="native-answer"
          lang="zh-CN"
          aria-label="Câu trả lời bằng chữ Hán"
          aria-describedby={`input-help${error ? " input-error" : ""}`}
          value={value}
          disabled={busy}
          spellCheck="false"
          autoComplete="off"
          autoCapitalize="off"
          onFocus={() => setFocused(true)}
          onBlur={() => setFocused(false)}
          onSelect={(event) => updateCaret(event.currentTarget)}
          onChange={(event) => {
            if (composingRef.current || event.nativeEvent.isComposing)
              onChange(event.target.value);
            else commit(event.target.value);
            updateCaret(event.target);
          }}
          onCompositionStart={() => {
            composingRef.current = true;
            setComposing(true);
            onCompositionChange?.(true);
          }}
          onCompositionEnd={(event) => {
            composingRef.current = false;
            compositionEndedAt.current = performance.now();
            setComposing(false);
            onCompositionChange?.(false);
            commit(event.currentTarget.value);
            updateCaret(event.currentTarget);
          }}
          onKeyDown={(event) => {
            const ime =
              composingRef.current ||
              event.nativeEvent.isComposing ||
              event.nativeEvent.keyCode === 229;
            if (ime) return;
            if (
              event.key === "Tab" &&
              !event.shiftKey &&
              !event.ctrlKey &&
              !event.altKey &&
              !event.metaKey
            ) {
              event.preventDefault();
              onReplay();
            }
            if (event.key === "Enter" && !event.shiftKey) {
              event.preventDefault();
              if (
                performance.now() - compositionEndedAt.current >= 50 &&
                !result &&
                !busy
              )
                onSubmit();
            }
            if (event.key === "Escape") event.currentTarget.blur();
          }}
        />
      </div>
      <p id="input-help" className="input-help">
        {composing
          ? "Đang chọn chữ từ bộ gõ…"
          : result
            ? "Xanh: đúng · Đỏ: chưa đúng · Vạch vàng: thiếu chữ · Bạn có thể sửa và kiểm tra lại"
            : "Chạm vào các ô để viết · Bỏ qua dấu câu và khoảng trắng"}
      </p>
      {error && (
        <p id="input-error" role="alert" className="error">
          {error}
        </p>
      )}
    </div>
  );
});

export default CharacterInput;
