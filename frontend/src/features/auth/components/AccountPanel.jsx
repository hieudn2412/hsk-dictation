import { useState } from "react";

export default function AccountPanel({ user, onLogout }) {
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  return (
    <div className="account-panel">
      <p className="account-name">{user.displayName}</p>
      <p className="dialog-description">{user.email}</p>
      <ul className="account-methods">
        <li>{user.googleLinked ? "Đã liên kết Google" : "Chưa liên kết Google"}</li>
        <li>
          {user.passwordLogin
            ? "Có thể đăng nhập bằng mật khẩu"
            : "Đăng nhập bằng Google"}
        </li>
        <li>Lịch sử luyện được lưu theo tài khoản</li>
      </ul>
      {error && (
        <p role="alert" className="error">
          {error}
        </p>
      )}
      <button
        type="button"
        className="secondary-button"
        disabled={busy}
        onClick={async () => {
          setBusy(true);
          setError("");
          try {
            await onLogout();
          } catch (failure) {
            setError(failure.message);
            setBusy(false);
          }
        }}
      >
        {busy ? "Đang đăng xuất…" : "Đăng xuất"}
      </button>
    </div>
  );
}
