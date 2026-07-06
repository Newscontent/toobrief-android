import { useEffect, useState } from "react";
import { api } from "../api";

export function IngestPage() {
  const [data, setData] = useState<Record<string, unknown> | null>(null);
  const [taskId, setTaskId] = useState("");
  const [error, setError] = useState("");

  const load = () => {
    api
      .ingest()
      .then(setData)
      .catch((err) => setError(String(err)));
  };

  useEffect(() => {
    load();
  }, []);

  const run = async () => {
    const result = await api.runIngest();
    setTaskId(result.taskId);
    setTimeout(load, 3000);
  };

  return (
    <>
      <h2 className="page-title">Ingest</h2>
      <div className="actions" style={{ marginBottom: "1rem" }}>
        <button className="primary" onClick={run}>
          Run ingest now
        </button>
        <button className="secondary" onClick={load}>
          Refresh
        </button>
      </div>
      {taskId ? <p className="muted">Queued task: {taskId}</p> : null}
      {error ? <p className="error">{error}</p> : null}
      <div className="panel">
        <pre style={{ whiteSpace: "pre-wrap", margin: 0 }}>
          {JSON.stringify(data, null, 2)}
        </pre>
      </div>
    </>
  );
}
