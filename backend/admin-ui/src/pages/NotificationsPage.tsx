import { FormEvent, useEffect, useState } from "react";
import { api } from "../api";

type Notification = {
  id: number;
  title: string;
  body: string;
  sent: boolean;
  createdAtEpochMillis: number;
};

export function NotificationsPage() {
  const [items, setItems] = useState<Notification[]>([]);
  const [title, setTitle] = useState("");
  const [body, setBody] = useState("");
  const [topic, setTopic] = useState("breaking");
  const [message, setMessage] = useState("");
  const [error, setError] = useState("");

  const load = () => {
    api
      .notifications()
      .then((payload) => setItems(payload.notifications as Notification[]))
      .catch((err) => setError(String(err)));
  };

  useEffect(() => {
    load();
  }, []);

  const onSubmit = async (event: FormEvent) => {
    event.preventDefault();
    setMessage("");
    try {
      const result = (await api.sendNotification({ title, body, topic })) as {
        sent: boolean;
      };
      setMessage(result.sent ? "Notification sent" : "Queued (FCM disabled)");
      setTitle("");
      setBody("");
      load();
    } catch (err) {
      setError(String(err));
    }
  };

  return (
    <>
      <h2 className="page-title">Notifications</h2>
      <form className="panel" onSubmit={onSubmit}>
        <label htmlFor="title">Title</label>
        <input id="title" value={title} onChange={(e) => setTitle(e.target.value)} required />
        <label htmlFor="body">Body</label>
        <textarea id="body" rows={3} value={body} onChange={(e) => setBody(e.target.value)} required />
        <label htmlFor="topic">FCM topic</label>
        <input id="topic" value={topic} onChange={(e) => setTopic(e.target.value)} />
        <button className="primary" type="submit">
          Send notification
        </button>
        {message ? <p className="muted">{message}</p> : null}
      </form>
      {error ? <p className="error">{error}</p> : null}
      <table>
        <thead>
          <tr>
            <th>Title</th>
            <th>Body</th>
            <th>Sent</th>
          </tr>
        </thead>
        <tbody>
          {items.map((item) => (
            <tr key={item.id}>
              <td>{item.title}</td>
              <td>{item.body}</td>
              <td>{item.sent ? "Yes" : "No"}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </>
  );
}
