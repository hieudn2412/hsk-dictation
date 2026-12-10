import { useCallback, useEffect, useState } from "react";

// Keep in step with the inline script in index.html, which applies the saved theme before first paint.
export const THEME_KEY = "tingxie:theme";
const BROWSER_COLORS = { light: "#f5efe3", dark: "#16130f" };

function savedTheme() {
  try {
    return localStorage.getItem(THEME_KEY) === "dark" ? "dark" : "light";
  } catch {
    return "light";
  }
}

/** Paper (light) by default; the learner can switch to ink (dark) and the choice is remembered. */
export function useTheme() {
  const [theme, setTheme] = useState(savedTheme);
  useEffect(() => {
    const root = document.documentElement;
    if (theme === "dark") root.dataset.theme = "dark";
    else delete root.dataset.theme;
    document
      .querySelector('meta[name="theme-color"]')
      ?.setAttribute("content", BROWSER_COLORS[theme]);
    try {
      localStorage.setItem(THEME_KEY, theme);
    } catch {
      // The toggle still works for this visit without storage.
    }
  }, [theme]);
  const toggle = useCallback(
    () => setTheme((current) => (current === "dark" ? "light" : "dark")),
    [],
  );
  return { theme, toggle };
}
