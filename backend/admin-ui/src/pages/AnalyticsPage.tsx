import { useEffect, useState } from "react";
import { api } from "../api";

export function AnalyticsPage() {
  const [data, setData] = useState<Record<string, unknown> | null>(null);
  const [error, setError] = useState("");

  useEffect(() => {
    api
      .analytics()
      .then(setData)
      .catch((err) => setError(String(err)));
  }, []);

  if (error) return <p className="error">{error}</p>;
  if (!data) return <p className="muted">Loading analytics…</p>;

  const topCategories = (data.topCategories as Array<Record<string, unknown>>) || [];

  return (
    <>
      <h2 className="page-title">Analytics</h2>
      <div className="cards">
        <div className="card">
          <div className="label">Registered devices</div>
          <div className="value">{String(data.devices ?? 0)}</div>
        </div>
      </div>
      <div className="panel">
        <h3>Events (7 days)</h3>
        <pre style={{ whiteSpace: "pre-wrap", margin: 0 }}>
          {JSON.stringify(data.eventsLast7d, null, 2)}
        </pre>
      </div>
      <div className="panel">
        <h3>Top categories</h3>
        <table>
          <thead>
            <tr>
              <th>Category</th>
              <th>Events</th>
            </tr>
          </thead>
          <tbody>
            {topCategories.map((row) => (
              <tr key={String(row.category)}>
                <td>{String(row.category)}</td>
                <td>{String(row.events)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </>
  );
}
