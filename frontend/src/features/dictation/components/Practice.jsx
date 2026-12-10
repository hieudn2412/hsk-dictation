import { useEffect, useRef, useState } from "react";
import { api } from "../api/index.js";
import AudioPlayer from "./AudioPlayer.jsx";
import CharacterInput from "./CharacterInput.jsx";
import { normalizeInput } from "../../../lib/inputText.js";
import Icon from "../../../components/Icon.jsx";
import { pairPinyin } from "../../../lib/pinyin.js";

export default function Practice({
  lesson,
  number,
  total,
  onNext,
  hasNext,
  onAttempt,
}) {
  const [answer, setAnswer] = useState("");
  const [result, setResult] = useState(null);
  const [revealedAnswer, setRevealedAnswer] = useState(null);
  const [revealing, setRevealing] = useState(false);
  const [busy, setBusy] = useState(false);
  const [composing, setComposing] = useState(false);
  const [error, setError] = useState("");
  const input = useRef(null);
  const player = useRef(null);
  const request = useRef(null);
  const submitting = useRef(false);
  const answerRequest = useRef(null);
  useEffect(() => {
    // Mobile browsers retain their native focus policy; do not force a virtual keyboard.
    if (window.matchMedia("(pointer: fine)").matches) input.current?.focus();
    return () => {
      request.current?.abort();
      answerRequest.current?.abort();
    };
  }, []);

  function changeAnswer(next) {
    answerRequest.current?.abort();
    answerRequest.current = null;
    setRevealing(false);
    setAnswer(next);
    setResult(null);
    setRevealedAnswer(null);
    setError("");
  }

  async function revealAnswer() {
    if (revealedAnswer || answerRequest.current) return;
    const controller = new AbortController();
    answerRequest.current = controller;
    setRevealing(true);
    setError("");
    try {
      const response = await api(`/lessons/${lesson.id}/answer`, {
        signal: controller.signal,
      });
      if (!controller.signal.aborted) setRevealedAnswer(response);
    } catch (failure) {
      if (!controller.signal.aborted) setError(failure.message);
    } finally {
      if (answerRequest.current === controller) {
        answerRequest.current = null;
        setRevealing(false);
      }
    }
  }

  const rubyAnswer =
    revealedAnswer &&
    pairPinyin(revealedAnswer.correctAnswer, revealedAnswer.pinyin);
  async function submit(event) {
    event?.preventDefault();
    if (
      submitting.current ||
      result ||
      input.current?.isComposing() ||
      !normalizeInput(answer).trim()
    )
      return;
    submitting.current = true;
    request.current = new AbortController();
    setBusy(true);
    setError("");
    try {
      const response = await api(`/lessons/${lesson.id}/attempts`, {
        method: "POST",
        body: JSON.stringify({ answer }),
        signal: request.current.signal,
      });
      setResult(response);
      onAttempt?.();
    } catch (failure) {
      if (failure.name !== "AbortError") setError(failure.message);
    } finally {
      submitting.current = false;
      setBusy(false);
    }
  }

  return (
    <section
      className={`center-stage practice-stage ${result ? "has-result" : ""} ${revealedAnswer ? "has-answer" : ""}`}
      aria-labelledby="practice-title"
    >
      <header className="stage-heading">
        <div className="lesson-context">
          <span className="lesson-dot" /> CÂU {String(number).padStart(2, "0")}{" "}
          <span className="context-divider">/ {total}</span>
          <span className="context-divider">·</span>
          <span className="hsk-context">HSK {lesson.hskLevel}</span>
          <span className="context-divider">·</span>
          <span>
            {
              { short: "CÂU NGẮN", medium: "CÂU VỪA", long: "CÂU DÀI" }[
                lesson.lengthBand
              ]
            }
          </span>
        </div>
        <h1 id="practice-title">
          <span className="heading-han" lang="zh-CN">
            听写
          </span>{" "}
          Nghe và viết lại
        </h1>
      </header>
      <AudioPlayer ref={player} lesson={lesson} />
      <form
        className="practice-form"
        onSubmit={(event) => {
          void submit(event);
        }}
      >
        <CharacterInput
          ref={input}
          value={answer}
          onChange={changeAnswer}
          characterCount={lesson.characterCount}
          result={result}
          busy={busy}
          onCompositionChange={setComposing}
          onReplay={() => player.current?.replay()}
          onSubmit={() => {
            void submit();
          }}
        />
        {result && (
          <section
            className="answer-feedback"
            aria-label="Kết quả chấm bài"
            aria-live="polite"
          >
            <div
              className={`feedback-status ${result.grading.correct ? "is-correct" : ""}`}
            >
              <span>
                {result.grading.correct ? (
                  <>
                    <Icon name="check" size={17} /> Bạn đã viết chính xác
                  </>
                ) : (
                  `${result.grading.editDistance} lỗi cần sửa · Cùng nghe lại nhé`
                )}
              </span>
              <span className="score">
                {result.grading.score}
                <small> / 100</small>
              </span>
            </div>
            {revealedAnswer && (
              <div
                className="revealed-answer"
                role="region"
                aria-label="Đáp án tham khảo"
              >
                <p className="correct-answer" lang="zh-CN">
                  {rubyAnswer ? (
                    <>
                      <span className="ruby-answer" aria-hidden="true">
                        {rubyAnswer.map(({ character, reading }, index) =>
                          reading ? (
                            <ruby key={index}>
                              {character}
                              <rt lang="zh-Latn-pinyin">{reading}</rt>
                            </ruby>
                          ) : (
                            <span key={index}>{character}</span>
                          ),
                        )}
                      </span>
                      <span className="sr-only">
                        {revealedAnswer.correctAnswer}
                      </span>
                    </>
                  ) : (
                    revealedAnswer.correctAnswer
                  )}
                </p>
                <p className={rubyAnswer ? "pinyin sr-only" : "pinyin"}>
                  {revealedAnswer.pinyin}
                </p>
              </div>
            )}
          </section>
        )}
        {error && (
          <p role="alert" className="error submission-error">
            {error}
          </p>
        )}
        <div className="stage-actions">
          {result ? (
            <>
              <button
                type="button"
                className="secondary-button"
                disabled={revealing}
                onClick={() => {
                  if (revealedAnswer) setRevealedAnswer(null);
                  else void revealAnswer();
                }}
              >
                {revealing
                  ? "Đang tải đáp án…"
                  : revealedAnswer
                    ? "Ẩn đáp án"
                    : "Hiện đáp án"}
              </button>
              <button
                type="button"
                className="primary-button"
                disabled={!hasNext}
                onClick={onNext}
              >
                Câu tiếp theo
              </button>
            </>
          ) : (
            <>
              <span className="gentle-hint">
                Không vội. Bạn có thể nghe thêm lần nữa.
              </span>
              <button
                className="primary-button"
                type="submit"
                disabled={busy || composing || !normalizeInput(answer).trim()}
              >
                {busy ? "Đang kiểm tra…" : "Kiểm tra"}
                <Icon name="check" size={16} />
              </button>
            </>
          )}
        </div>
      </form>
    </section>
  );
}
