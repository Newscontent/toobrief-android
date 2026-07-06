import { useEffect, useState } from "react";
import { api } from "../api";

type DashboardData = {
  articles?: {
    total?: number;
    published?: number;
    pendingReview?: number;
    rejected?: number;
    last24h?: number;
    last7d?: number;
  };
  rawQueuePending?: number;
  devices?: number;
  eventsLast24h?: Record<string, number>;
  sources?: { total?: number; enabled?: number; failing?: number };
  ingest?: Record<string, unknown>;
};

export function DashboardPage() {
  const [data, setData] = useState<DashboardData | null>(null);
  const [error, setError] = useState("");

  useEffect(() => {
    api
      .dashboard()
      .then((payload) => setData(payload as DashboardData))
      .catch((err) => setError(String(err)));
  }, []);

  if (error) return <p className="error">{error}</p>;
  if (!data) return <p className="muted">Loading dashboard…</p>;

  const articles = data.articles || {};
  const events = data.eventsLast24h || {};
  const sources = data.sources || {};

  return (
    <>
      <h2 className="page-title">Dashboard</h2>
      <div className="cards">
        <div className="card">
          <div className="label">Published</div>
          <div className="value">{articles.published ?? 0}</div>
        </div>
        <div className="card">
          <div className="label">Pending review</div>
          <div className="value">{articles.pendingReview ?? 0}</div>
        </div>
        <div className="card">
          <div className="label">Last 24h</div>
          <div className="value">{articles.last24h ?? 0}</div>
        </div>
        <div className="card">
          <div className="label">Devices</div>
          <div className="value">{data.devices ?? 0}</div>
        </div>
        <div className="card">
          <div className="label">Raw queue</div>
          <div className="value">{data.rawQueuePending ?? 0}</div>
        </div>
        <div className="card">
          <div className="label">Failing sources</div>
          <div className="value">{sources.failing ?? 0}</div>
        </div>
      </div>

      <div className="panel">
        <h3>Events (24h)</h3>
        <p>
          Views {events.view ?? 0} · Shares {events.share ?? 0} · Bookmarks{" "}
          {events.bookmark ?? 0}
        </p>
      </div>

      <div className="panel">
        <h3>Ingest</h3>
        <pre style={{ whiteSpace: "pre-wrap", margin: 0 }}>
          {JSON.stringify(data.ingest, null, 2)}
        </pre>
      </div>
    </>
  );
}
