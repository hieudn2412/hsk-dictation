import { useState } from "react";
import { api } from "../api/index.js";

export default function AuthDialog({ googleEnabled, onSignedIn }) {
  const [mode, setMode] = useState("login");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [displayName, setDisplayName] = useState("");
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const registering = mode === "register";

  async function submit(event) {
    event.preventDefault();
    if (busy) return;
    setBusy(true);
    setError("");
    try {
      const session = await api(registering ? "/auth/register" : "/auth/login", {
        method: "POST",
        body: JSON.stringify(
          registering ? { email, password, displayName } : { email, password },
        ),
      });
      onSignedIn(session);
    } catch (failure) {
      setError(failure.message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <>
      <p className="dialog-description">
        Lưu lịch sử luyện theo tài khoản và xem lại trên mọi thiết bị. Các lượt
        luyện trong phiên này cũng được chuyển vào tài khoản.
      </p>
      <div className="dialog-tabs" role="group" aria-label="Chọn cách vào tài khoản">
        {[
          { id: "login", label: "Đăng nhập" },
          { id: "register", label: "Đăng ký" },
        ].map((item) => (
          <button
            key={item.id}
            type="button"
            aria-pressed={mode === item.id}
            onClick={() => {
              setMode(item.id);
              setError("");
            }}
          >
            {item.label}
          </button>
        ))}
      </div>
      {googleEnabled && (
        <>
          <a className="google-button" href="/oauth2/authorization/google">
            Tiếp tục với Google
          </a>
          <div className="auth-divider">
            <span>hoặc dùng email</span>
          </div>
        </>
      )}
      <form className="auth-form" onSubmit={(event) => void submit(event)}>
        {registering && (
          <label>
            Tên hiển thị
            <input
              value={displayName}
              maxLength={60}
              autoComplete="nickname"
              onChange={(event) => setDisplayName(event.target.value)}
            />
          </label>
        )}
        <label>
          Email
          <input
            type="email"
            value={email}
            required
            maxLength={254}
            autoComplete="email"
            onChange={(event) => setEmail(event.target.value)}
          />
        </label>
        <label>
          Mật khẩu
          <input
            type="password"
            value={password}
            required
            minLength={registering ? 8 : undefined}
            maxLength={72}
            autoComplete={registering ? "new-password" : "current-password"}
            onChange={(event) => setPassword(event.target.value)}
          />
        </label>
        {registering && <p className="auth-hint">Mật khẩu từ 8 đến 72 ký tự.</p>}
        {error && (
          <p role="alert" className="error">
            {error}
          </p>
        )}
        <button className="primary-button" type="submit" disabled={busy}>
          {busy ? "Đang xử lý…" : registering ? "Tạo tài khoản" : "Đăng nhập"}
        </button>
      </form>
    </>
  );
}
