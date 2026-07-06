import { useEffect, useState } from "react";
import { api } from "../api";

type Article = {
  id: string;
  headline: string;
  publisherName: string;
  category: string;
  publishStatus: string;
  rankScore: number;
  publishedAtEpochMillis: number;
};

export function ArticlesPage() {
  const [articles, setArticles] = useState<Article[]>([]);
  const [search, setSearch] = useState("");
  const [status, setStatus] = useState("");
  const [error, setError] = useState("");

  const load = () => {
    const params = new URLSearchParams({ page: "1", pageSize: "50" });
    if (search) params.set("search", search);
    if (status) params.set("publishStatus", status);
    api
      .articles(params)
      .then((payload) => setArticles((payload.articles as Article[]) || []))
      .catch((err) => setError(String(err)));
  };

  useEffect(() => {
    load();
  }, []);

  const act = async (id: string, action: "approve" | "reject" | "boost") => {
    if (action === "approve") await api.approve(id);
    if (action === "reject") await api.reject(id);
    if (action === "boost") await api.boost(id);
    load();
  };

  return (
    <>
      <h2 className="page-title">Articles</h2>
      <div className="actions" style={{ marginBottom: "1rem" }}>
        <input
          placeholder="Search headline, publisher…"
          value={search}
          onChange={(e) => setSearch(e.target.value)}
          style={{ maxWidth: 280 }}
        />
        <select value={status} onChange={(e) => setStatus(e.target.value)}>
          <option value="">All statuses</option>
          <option value="published">Published</option>
          <option value="pending_review">Pending review</option>
          <option value="rejected">Rejected</option>
        </select>
        <button className="secondary" onClick={load}>
          Search
        </button>
      </div>
      {error ? <p className="error">{error}</p> : null}
      <table>
        <thead>
          <tr>
            <th>Headline</th>
            <th>Publisher</th>
            <th>Status</th>
            <th>Score</th>
            <th>Actions</th>
          </tr>
        </thead>
        <tbody>
          {articles.map((article) => (
            <tr key={article.id}>
              <td>{article.headline}</td>
              <td>{article.publisherName}</td>
              <td>{article.publishStatus}</td>
              <td>{article.rankScore?.toFixed?.(2) ?? article.rankScore}</td>
              <td className="actions">
                <button className="secondary" onClick={() => act(article.id, "approve")}>
                  Approve
                </button>
                <button className="danger" onClick={() => act(article.id, "reject")}>
                  Reject
                </button>
                <button className="secondary" onClick={() => act(article.id, "boost")}>
                  Boost
                </button>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </>
  );
}
