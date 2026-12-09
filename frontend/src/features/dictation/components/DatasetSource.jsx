import { useEffect, useState } from "react";
import { api } from "../api/index.js";

export default function DatasetSource() {
  const [catalog, setCatalog] = useState(null);
  const [error, setError] = useState("");

  useEffect(() => {
    const controller = new AbortController();
    api("/catalog", { signal: controller.signal })
      .then((result) => {
        if (!controller.signal.aborted) setCatalog(result);
      })
      .catch((failure) => {
        if (!controller.signal.aborted) setError(failure.message);
      });
    return () => controller.abort();
  }, []);

  if (error) return <p role="alert">{error}</p>;
  if (!catalog) return <p role="status">Đang tải thông tin nguồn bài…</p>;

  return (
    <p>
      {catalog.totalLessons} câu từ{" "}
      <a href={catalog.sourceUrl} target="_blank" rel="noreferrer">
        {catalog.source}
      </a>
      , {catalog.attribution}.{" "}
      Audio đề mẫu chính thức; bản chép và pinyin do dự án biên soạn.
      Quyền tác giả audio thuộc đơn vị phát hành đề.
    </p>
  );
}
