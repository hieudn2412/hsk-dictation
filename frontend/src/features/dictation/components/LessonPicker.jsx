import { useEffect, useState } from "react";
import { api } from "../api/index.js";

// Lesson status comes from the latest attempts only; the history endpoint caps a page at 50.
const PROGRESS_WINDOW = 50;
const bands = [
  { value: "", label: "Tất cả" },
  { value: "short", label: "Ngắn" },
  { value: "medium", label: "Vừa" },
  { value: "long", label: "Dài" },
];

export default function LessonPicker({
  initialHskLevel,
  initialBand,
  initialPage,
  activeId,
  onChoose,
  pageSize,
}) {
  const [hskLevel, setHskLevel] = useState(initialHskLevel);
  const [catalog, setCatalog] = useState(null);
  const [catalogError, setCatalogError] = useState("");
  const [band, setBand] = useState(initialBand);
  const [page, setPage] = useState(initialPage);
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [progress, setProgress] = useState(null);
  useEffect(() => {
    const controller = new AbortController();
    api("/catalog", { signal: controller.signal }).then(result => {
      if (!controller.signal.aborted) setCatalog(result);
    }).catch(failure => {
      if (!controller.signal.aborted) setCatalogError(failure.message);
    });
    return () => controller.abort();
  }, []);
  useEffect(() => {
    const controller = new AbortController();
    api(`/attempts?page=0&size=${PROGRESS_WINDOW}`, { signal: controller.signal })
      .then((result) => {
        if (controller.signal.aborted) return;
        // Newest first: a lesson counts as done once any recent attempt was correct.
        const status = {};
        for (const attempt of result?.items ?? []) {
          if (attempt.correct) status[attempt.lessonId] = "correct";
          else status[attempt.lessonId] ??= "tried";
        }
        setProgress({ status, total: result?.totalElements ?? 0 });
      })
      // Marks are a hint only; the picker works without them.
      .catch(() => {});
    return () => controller.abort();
  }, []);
  useEffect(() => {
    const controller = new AbortController();
    setLoading(true);
    setError("");
    api(
      `/lessons?page=${page}&size=${pageSize}${band ? `&band=${band}` : ""}${hskLevel ? `&hskLevel=${hskLevel}` : ""}`,
      { signal: controller.signal },
    )
      .then((result) => {
        if (controller.signal.aborted) return;
        setData(result);
        setLoading(false);
      })
      .catch((failure) => {
        if (failure.name !== "AbortError") {
          setError(failure.message);
          setLoading(false);
        }
      });
    return () => controller.abort();
  }, [page, band, pageSize, hskLevel]);

  // Lessons per length band for the chosen level; undefined until the catalog reports band counts.
  function bandCount(value) {
    if (!value || !catalog?.bandCounts) return undefined;
    return catalog.bandCounts
      .filter((row) => row.band === value && (!hskLevel || row.hskLevel === hskLevel))
      .reduce((total, row) => total + row.count, 0);
  }

  return (
    <>
      <div className="filter-label">TRÌNH ĐỘ · HSK 3.0</div>
      <div className="dialog-filters hsk-filters" role="group" aria-label="Trình độ HSK">
        {[{ value: "", label: "Tất cả", count: catalog?.totalLessons },
          ...[1, 2].map(level => ({ value: level, label: `HSK ${level}`,
            count: catalog?.hskLevels?.find(item => item.level === level)?.count }))].map(item => (
          <button type="button" key={item.value} aria-pressed={hskLevel === item.value}
            onClick={() => { setHskLevel(item.value); setPage(0); }}>
            {item.label} <small>{item.count ?? "…"}</small>
          </button>
        ))}
      </div>
      {catalogError && <p role="alert" className="error">Không tải được số bài theo cấp: {catalogError}</p>}
      <div className="filter-label">ĐỘ DÀI CÂU</div>
      <div className="dialog-filters" role="group" aria-label="Độ dài câu">
        {bands.map((item) => {
          const count = bandCount(item.value);
          const empty = count === 0 && band !== item.value;
          return (
            <button
              key={item.value}
              aria-pressed={band === item.value}
              disabled={empty}
              title={empty ? "Chưa có câu ở nhóm này" : undefined}
              onClick={() => {
                setBand(item.value);
                setPage(0);
              }}
            >
              {item.label}
              {count !== undefined && <small> {count}</small>}
            </button>
          );
        })}
        <span>{loading ? "…" : (data?.totalElements ?? 0)} câu</span>
      </div>
      {loading ? (
        <p className="dialog-message" role="status">
          Đang tải danh sách…
        </p>
      ) : error ? (
        <p role="alert" className="error">
          {error}
        </p>
      ) : data?.items.length ? (
        <div className="lesson-grid">
          {data.items.map((item, index) => {
            const position = page * pageSize + index + 1;
            const status = progress?.status[item.id];
            return (
              <button
                key={item.id}
                className={`lesson-tile${item.id === activeId ? " current" : ""}${status ? ` is-${status}` : ""}`}
                aria-pressed={item.id === activeId}
                onClick={() => onChoose({ page, band, hskLevel, index, data })}
              >
                <span className="tile-han" lang="zh-CN" aria-hidden="true">
                  第{position}句
                </span>
                <span>
                  HSK {item.hskLevel} · Câu {String(position).padStart(2, "0")}
                </span>
                <strong>{item.characterCount} chữ</strong>
                <small>
                  {item.durationSeconds.toFixed(1)} giây ·{" "}
                  {{ short: "Ngắn", medium: "Vừa", long: "Dài" }[item.lengthBand]}
                </small>
                {status && (
                  <em className="tile-status">
                    {status === "correct" ? "Đã đúng" : "Đã thử"}
                  </em>
                )}
              </button>
            );
          })}
        </div>
      ) : (
        <p className="dialog-message">Chưa có câu trong nhóm này.</p>
      )}
      {progress?.total > PROGRESS_WINDOW && (
        <p className="progress-note">
          Đánh dấu “Đã đúng / Đã thử” dựa trên {PROGRESS_WINDOW} lượt luyện gần nhất.
        </p>
      )}
      <div className="dialog-pagination">
        <button
          className="secondary-button"
          disabled={loading || page === 0}
          onClick={() => setPage(page - 1)}
        >
          Trang trước
        </button>
        <span>
          {page + 1} / {data?.totalPages || 1}
        </span>
        <button
          className="secondary-button"
          disabled={loading || page + 1 >= (data?.totalPages || 0)}
          onClick={() => setPage(page + 1)}
        >
          Trang sau
        </button>
      </div>
    </>
  );
}
