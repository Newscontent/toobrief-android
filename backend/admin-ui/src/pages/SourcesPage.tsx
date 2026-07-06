import { useEffect, useState } from "react";
import { api } from "../api";

type Source = {
  id: string;
  name: string;
  providerName: string;
  enabled: boolean;
  trustScore: number;
  errorCount: number;
  totalArticlesFetched: number;
};

export function SourcesPage() {
  const [sources, setSources] = useState<Source[]>([]);
  const [error, setError] = useState("");

  const load = () => {
    api
      .sources()
      .then((payload) => setSources(payload.sources as Source[]))
      .catch((err) => setError(String(err)));
  };

  useEffect(() => {
    load();
  }, []);

  const toggle = async (source: Source) => {
    await api.patchSource(source.id, { enabled: !source.enabled });
    load();
  };

  const updateTrust = async (source: Source, trustScore: number) => {
    await api.patchSource(source.id, { trustScore });
    load();
  };

  return (
    <>
      <h2 className="page-title">Sources</h2>
      {error ? <p className="error">{error}</p> : null}
      <table>
        <thead>
          <tr>
            <th>Name</th>
            <th>Provider</th>
            <th>Enabled</th>
            <th>Trust</th>
            <th>Errors</th>
            <th>Fetched</th>
            <th>Actions</th>
          </tr>
        </thead>
        <tbody>
          {sources.map((source) => (
            <tr key={source.id}>
              <td>{source.name}</td>
              <td>{source.providerName}</td>
              <td>{source.enabled ? "Yes" : "No"}</td>
              <td>{source.trustScore.toFixed(2)}</td>
              <td>{source.errorCount}</td>
              <td>{source.totalArticlesFetched}</td>
              <td className="actions">
                <button className="secondary" onClick={() => toggle(source)}>
                  {source.enabled ? "Disable" : "Enable"}
                </button>
                <button
                  className="secondary"
                  onClick={() => updateTrust(source, Math.min(1, source.trustScore + 0.1))}
                >
                  Trust +
                </button>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </>
  );
}
