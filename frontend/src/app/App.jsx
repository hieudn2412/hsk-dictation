import { useEffect, useRef, useState } from "react";
import { api } from "../features/dictation/api/index.js";
import Icon from "../components/Icon.jsx";
import Practice from "../features/dictation/components/Practice.jsx";
import LessonPicker from "../features/dictation/components/LessonPicker.jsx";
import DatasetSource from "../features/dictation/components/DatasetSource.jsx";
import AuthDialog from "../features/auth/components/AuthDialog.jsx";
import AccountPanel from "../features/auth/components/AccountPanel.jsx";
import { useAuth } from "../features/auth/useAuth.js";
import { useTheme } from "../lib/useTheme.js";

const PAGE_SIZE = 6;

function Modal({ title, onClose, children }) {
  const dialog = useRef(null);
  useEffect(() => {
    const element = dialog.current;
    element.showModal();
    return () => {
      if (element.open) element.close();
    };
  }, []);
  return (
    <dialog
      ref={dialog}
      className="focus-dialog"
      aria-labelledby="dialog-title"
      onCancel={(event) => {
        event.preventDefault();
        onClose();
      }}
      onClick={(event) => {
        if (event.target === event.currentTarget) onClose();
      }}
    >
      <div className="dialog-content">
        <header className="dialog-heading">
          <h2 id="dialog-title">{title}</h2>
          <button
            type="button"
            className="icon-button"
            aria-label="Đóng cửa sổ"
            onClick={onClose}
          >
            <Icon name="close" />
          </button>
        </header>
        {children}
      </div>
    </dialog>
  );
}

const HISTORY_PAGE_SIZE = 5;

function History({ user }) {
  const [data, setData] = useState(null);
  const [error, setError] = useState("");
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  useEffect(() => {
    const controller = new AbortController();
    setLoading(true);
    setError("");
    api(`/attempts?page=${page}&size=${HISTORY_PAGE_SIZE}`, { signal: controller.signal })
      .then((result) => {
        if (controller.signal.aborted) return;
        setData(result);
        setLoading(false);
      })
      .catch((failure) => {
        if (failure.name === "AbortError") return;
        setError(failure.message);
        setLoading(false);
      });
    return () => controller.abort();
  }, [page]);
  const items = data?.items;
  return (
    <>
      <p className="dialog-description">
        {user
          ? `${data?.totalElements ?? "…"} lượt luyện của tài khoản, trên mọi thiết bị.`
          : "20 lượt gần nhất trong phiên trình duyệt này. Đăng nhập để lưu lâu dài."}
      </p>
      {error && (
        <p className="error" role="alert">
          {error}
        </p>
      )}
      {!data && loading && !error && (
        <p className="dialog-message" role="status">
          Đang tải lịch sử…
        </p>
      )}
      {data?.totalElements === 0 && (
        <div className="dialog-message">
          <Icon name="history" size={30} />
          <h3>Hành trình bắt đầu từ một câu.</h3>
          <p>Kiểm tra đáp án để lưu lượt luyện đầu tiên.</p>
        </div>
      )}
      <div className={`history-list ${loading ? "is-loading" : ""}`} aria-busy={loading}>
        {items?.map((item) => (
          <article key={item.id}>
            <div>
              <p lang="zh-CN" title={item.submittedAnswer}>
                {item.submittedAnswer}
              </p>
              <span>{new Date(item.createdAt).toLocaleString("vi-VN")}</span>
            </div>
            <strong className={item.correct ? "perfect" : ""}>
              {item.score}
              <small>/100</small>
            </strong>
          </article>
        ))}
      </div>
      {data?.totalPages > 1 && (
        <div className="dialog-pagination">
          <button
            type="button"
            className="secondary-button"
            disabled={loading || page === 0}
            onClick={() => setPage(page - 1)}
          >
            Trước
          </button>
          <span>
            {page + 1} / {data.totalPages}
          </span>
          <button
            type="button"
            className="secondary-button"
            disabled={loading || page + 1 >= data.totalPages}
            onClick={() => setPage(page + 1)}
          >
            Sau
          </button>
        </div>
      )}
    </>
  );
}

function About() {
  const [section, setSection] = useState("learn");
  return (
    <>
      <div
        className="dialog-tabs"
        role="group"
        aria-label="Thông tin hướng dẫn"
      >
        {[
          { id: "learn", label: "Cách luyện" },
          { id: "keys", label: "Phím tắt" },
          { id: "source", label: "Nguồn bài" },
        ].map((item) => (
          <button
            key={item.id}
            aria-pressed={section === item.id}
            onClick={() => setSection(item.id)}
          >
            {item.label}
          </button>
        ))}
      </div>
      <div className="about-content">
        {section === "learn" ? (
          <>
            <h3>Nghe chậm. Nhớ lâu.</h3>
            <ol>
              <li>Nghe một lần để nắm câu, nghe lại khi cần.</li>
              <li>Chọn tốc độ 0.8x nếu bạn cần thêm thời gian.</li>
              <li>Bật bộ gõ tiếng Trung, nhập chữ Hán vào các ô.</li>
              <li>
                Kiểm tra để xem chữ đúng màu xanh, chữ sai màu đỏ, vạch vàng ở
                chỗ còn thiếu chữ. Sửa và kiểm tra lại, hoặc nhấn Hiện đáp án
                để đối chiếu.
              </li>
            </ol>
            <p>
              Dấu câu và khoảng trắng không ảnh hưởng điểm. Giới hạn 32 ký tự đã
              chọn; phần pinyin đang gõ được giữ nguyên cho đến khi bạn chọn
              chữ.
            </p>
          </>
        ) : section === "keys" ? (
          <>
            <h3>Đôi tay ở lại trên bàn phím.</h3>
            <dl>
              <div>
                <dt>
                  <kbd>Tab</kbd>
                </dt>
                <dd>Nghe lại khi đang chọn ô nhập.</dd>
              </div>
              <div>
                <dt>
                  <kbd>Enter</kbd>
                </dt>
                <dd>Kiểm tra đáp án khi đã kết thúc chọn chữ.</dd>
              </div>
              <div>
                <dt>
                  <kbd>Shift</kbd> <kbd>Tab</kbd>
                </dt>
                <dd>Rời ô nhập, chuyển focus về trước.</dd>
              </div>
              <div>
                <dt>
                  <kbd>Esc</kbd>
                </dt>
                <dd>Rời ô nhập hoặc đóng cửa sổ.</dd>
              </div>
            </dl>
            <p>
              Trong lúc bộ gõ IME đang chọn chữ, các phím được dành cho bộ gõ.
            </p>
          </>
        ) : (
          <>
            <h3>Audio giọng người thật.</h3>
            <DatasetSource />
            <p>
              Audio từ đề mẫu HSK 3.0 chính thức. Bản chép và pinyin do dự án
              biên soạn và đối chiếu tự động với từng clip, chưa được người nghe duyệt thủ công. Cấp HSK lấy từ đề nguồn;
              nhãn ngắn, vừa, dài chỉ thể hiện độ dài câu.
            </p>
            <p>
              Khi chưa đăng nhập, lịch sử chỉ theo phiên trình duyệt. Đăng nhập
              để lưu lịch sử theo tài khoản và xem trên mọi thiết bị.
            </p>
          </>
        )}
      </div>
    </>
  );
}

export default function App() {
  const [view, setView] = useState(() => {
    let saved = {};
    try { saved = JSON.parse(sessionStorage.getItem("tingxie:hsk-filter")) || {}; } catch { /* Start with HSK 1 if storage is unavailable. */ }
    const position = value => (Number.isInteger(value) && value >= 0 ? value : 0);
    return { band: ["short", "medium", "long"].includes(saved.band) ? saved.band : "",
      hskLevel: [1, 2, ""].includes(saved.hskLevel) ? saved.hskLevel : 1,
      page: position(saved.page), data: null, selected: position(saved.selected) };
  });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [modal, setModal] = useState(null);
  const [authNotice, setAuthNotice] = useState(() =>
    new URLSearchParams(window.location.search).get("auth_error")
      ? "Đăng nhập Google chưa thành công. Hãy thử lại hoặc dùng email."
      : "",
  );
  const auth = useAuth();
  const { theme, toggle: toggleTheme } = useTheme();
  const request = useRef(null);
  const retryTarget = useRef(null);
  const { band, hskLevel, page, data, selected } = view;

  async function load({ band: nextBand, hskLevel: nextLevel, page: nextPage, index = 0 }) {
    retryTarget.current = { band: nextBand, hskLevel: nextLevel, page: nextPage, index };
    request.current?.abort();
    const controller = new AbortController();
    request.current = controller;
    setLoading(true);
    setError("");
    try {
      const result = await api(
        `/lessons?page=${nextPage}&size=${PAGE_SIZE}${nextBand ? `&band=${nextBand}` : ""}${nextLevel ? `&hskLevel=${nextLevel}` : ""}`,
        { signal: controller.signal },
      );
      if (controller.signal.aborted) return;
      if (!result.items.length && nextPage > 0) {
        // A remembered page can be past the end after the dataset changes: start the set again.
        return load({ band: nextBand, hskLevel: nextLevel, page: 0 });
      }
      setView({ band: nextBand, hskLevel: nextLevel, page: nextPage, data: result,
        selected: index === -1 ? Math.max(0, result.items.length - 1) : Math.min(index, Math.max(0, result.items.length - 1)) });
    } catch (failure) {
      if (!controller.signal.aborted) setError(failure.message);
    } finally {
      if (request.current === controller) setLoading(false);
    }
  }

  useEffect(() => {
    void load({ band, hskLevel, page, index: selected });
    return () => request.current?.abort();
  }, []);

  useEffect(() => {
    // Google sign-in returns to "/?auth_error=google" on failure; keep the message, drop the query string.
    if (!new URLSearchParams(window.location.search).has("auth_error")) return;
    const url = new URL(window.location.href);
    url.searchParams.delete("auth_error");
    window.history.replaceState(null, "", url.pathname + url.search + url.hash);
  }, []);

  useEffect(() => {
    if (!data) return;
    try { sessionStorage.setItem("tingxie:hsk-filter", JSON.stringify({ band, hskLevel, page, selected })); } catch { /* Browsing still works without storage. */ }
  }, [data, band, hskLevel, page, selected]);

  const lesson = data?.items[selected];
  const hasNext = selected < (data?.items.length || 0) - 1 || page < (data?.totalPages || 0) - 1;
  const hasPrevious = selected > 0 || page > 0;
  function next() {
    if (loading || !data) return;
    if (selected < data.items.length - 1) setView(current => ({ ...current, selected: current.selected + 1 }));
    else if (page < data.totalPages - 1) void load({ band, hskLevel, page: page + 1 });
  }
  function previous() {
    if (loading || !data) return;
    if (selected > 0) setView(current => ({ ...current, selected: current.selected - 1 }));
    else if (page > 0) void load({ band, hskLevel, page: page - 1, index: -1 });
  }

  return (
    <div className="focus-app">
      <header className="app-header">
        <a
          className="brand"
          href="#"
          onClick={(event) => {
            event.preventDefault();
            setModal(null);
          }}
        >
          <span className="brand-mark" lang="zh-CN">
            听
          </span>
          <span>Tīngxiě</span>
        </a>
        <nav aria-label="Điều hướng chính">
          <button
            type="button"
            aria-label="Chọn câu"
            className={modal === "lessons" ? "nav-button active" : "nav-button"}
            onClick={() => setModal("lessons")}
          >
            <Icon name="list" size={17} />
            <span>Chọn câu</span>
          </button>
          <button
            type="button"
            className="icon-button"
            aria-label={theme === "dark" ? "Chuyển sang nền sáng" : "Chuyển sang nền tối"}
            title={theme === "dark" ? "Nền sáng" : "Nền tối"}
            onClick={toggleTheme}
          >
            <Icon name={theme === "dark" ? "sun" : "moon"} />
          </button>
          <button
            type="button"
            className="icon-button"
            aria-label="Lịch sử luyện tập"
            onClick={() => setModal("history")}
          >
            <Icon name="history" />
          </button>
          <button
            type="button"
            className="icon-button"
            aria-label="Cách học"
            onClick={() => setModal("about")}
          >
            <Icon name="book" />
          </button>
          {auth.user ? (
            <button
              type="button"
              className={modal === "account" ? "nav-button account-button active" : "nav-button account-button"}
              aria-label={`Tài khoản ${auth.user.displayName}`}
              onClick={() => setModal("account")}
            >
              <Icon name="user" size={17} />
              <span>{auth.user.displayName}</span>
            </button>
          ) : (
            <button
              type="button"
              className={modal === "auth" ? "nav-button active" : "nav-button"}
              aria-label="Đăng nhập"
              disabled={!auth.ready}
              onClick={() => setModal("auth")}
            >
              <Icon name="user" size={17} />
              <span>Đăng nhập</span>
            </button>
          )}
        </nav>
      </header>
      <main className="focus-main">
        {authNotice && <div className="navigation-error" role="alert">
          <span>{authNotice}</span>
          <button type="button" onClick={() => setAuthNotice("")}>Đóng</button>
        </div>}
        {data && error && <div className="navigation-error" role="alert">
          <span>{error}</span>
          <button type="button" onClick={() => void load(retryTarget.current ?? { band, hskLevel, page, index: selected })}>Thử lại</button>
        </div>}
        {!data && loading ? (
          <section className="center-stage state-message" role="status">
            <span className="loading-ring" />
            <h1>Đang chuẩn bị câu luyện…</h1>
          </section>
        ) : !data && error ? (
          <section className="center-stage state-message" role="alert">
            <Icon name="headphones" size={32} />
            <h1>Chưa kết nối được bộ bài</h1>
            <p>{error}</p>
            <button
              className="primary-button"
              onClick={() => void load(retryTarget.current ?? { band, hskLevel, page, index: selected })}
            >
              Thử lại
            </button>
          </section>
        ) : !lesson ? (
          <section className="center-stage state-message">
            <h1>Chưa có câu trong nhóm này</h1>
            <button
              className="secondary-button"
              onClick={() => setModal("lessons")}
            >
              Chọn nhóm khác
            </button>
          </section>
        ) : (
          <Practice
            key={lesson.id}
            lesson={lesson}
            number={page * PAGE_SIZE + selected + 1}
            total={data.totalElements}
            hasNext={hasNext}
            onNext={next}
          />
        )}
      </main>
      <footer className="app-footer">
        {data && data.totalElements > 0 && (
          <div className="progress-track" aria-hidden="true">
            <i
              style={{
                width: `${((page * PAGE_SIZE + selected + 1) / data.totalElements) * 100}%`,
              }}
            />
          </div>
        )}
        <div className="keyboard-shortcuts">
          <span>
            <kbd>Tab</kbd> nghe lại
          </span>
          <span>
            <kbd>Enter</kbd> kiểm tra
          </span>
          <span>
            <kbd>Shift</kbd>
            <kbd>Tab</kbd> chuyển focus
          </span>
        </div>
        <div className="lesson-navigation">
          <button
            className="icon-button"
            aria-label="Câu trước"
            disabled={loading || !hasPrevious}
            onClick={previous}
          >
            <Icon name="previous" size={18} />
          </button>
          <span>
            {data && !loading
              ? `${page * PAGE_SIZE + selected + 1} / ${data.totalElements}`
              : "—"}
          </span>
          <button
            className="icon-button"
            aria-label="Câu sau"
            disabled={loading || !hasNext}
            onClick={next}
          >
            <Icon name="next" size={18} />
          </button>
        </div>
      </footer>
      {modal && (
        <Modal
          title={
            {
              lessons: "Chọn câu luyện",
              history: "Lịch sử luyện tập",
              about: "Luyện theo nhịp của bạn",
              auth: "Tài khoản Tīngxiě",
              account: "Tài khoản",
            }[modal]
          }
          onClose={() => setModal(null)}
        >
          {modal === "lessons" ? (
            <LessonPicker
              initialHskLevel={hskLevel}
              initialBand={band}
              initialPage={page}
              activeId={lesson?.id}
              pageSize={PAGE_SIZE}
              onChoose={(choice) => {
                request.current?.abort();
                request.current = null;
                setLoading(false);
                setError("");
                setView({ band: choice.band, hskLevel: choice.hskLevel, page: choice.page,
                  selected: choice.index, data: choice.data });
                setModal(null);
              }}
            />
          ) : modal === "history" ? (
            <History user={auth.user} />
          ) : modal === "auth" ? (
            <AuthDialog
              googleEnabled={auth.googleEnabled}
              onSignedIn={(session) => {
                auth.signedIn(session);
                setAuthNotice("");
                setModal(null);
              }}
            />
          ) : modal === "account" ? (
            auth.user && (
              <AccountPanel
                user={auth.user}
                onLogout={async () => {
                  await auth.logout();
                  setModal(null);
                }}
              />
            )
          ) : (
            <About />
          )}
        </Modal>
      )}
    </div>
  );
}
