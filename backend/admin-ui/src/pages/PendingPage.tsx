import { useEffect, useState } from "react";
import { api } from "../api";

type PendingArticle = {
  id: string;
  headline: string;
  summary: string;
  publisherName: string;
  category: string;
  reasons: string[];
};

export function PendingPage() {
  const [articles, setArticles] = useState<PendingArticle[]>([]);
  const [total, setTotal] = useState(0);
  const [error, setError] = useState("");

  const load = () => {
    api
      .pending()
      .then((payload) => {
        setArticles(payload.articles as PendingArticle[]);
        setTotal(payload.total);
      })
      .catch((err) => setError(String(err)));
  };

  useEffect(() => {
    load();
  }, []);

  const act = async (id: string, action: "approve" | "reject") => {
    if (action === "approve") await api.approve(id);
    else await api.reject(id);
    load();
  };

  return (
    <>
      <h2 className="page-title">Pending review ({total})</h2>
      {error ? <p className="error">{error}</p> : null}
      <table>
        <thead>
          <tr>
            <th>Headline</th>
            <th>Publisher</th>
            <th>Reasons</th>
            <th>Actions</th>
          </tr>
        </thead>
        <tbody>
          {articles.map((article) => (
            <tr key={article.id}>
              <td>
                <strong>{article.headline}</strong>
                <p className="muted">{article.summary.slice(0, 140)}…</p>
              </td>
              <td>{article.publisherName}</td>
              <td>{article.reasons.join(", ") || "—"}</td>
              <td className="actions">
                <button className="secondary" onClick={() => act(article.id, "approve")}>
                  Approve
                </button>
                <button className="danger" onClick={() => act(article.id, "reject")}>
                  Reject
                </button>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </>
  );
}
