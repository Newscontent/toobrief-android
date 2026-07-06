import { NavLink, Outlet } from "react-router-dom";
import { useAuth } from "../auth";

export function Layout() {
  const { username, logout } = useAuth();

  return (
    <div className="app-shell">
      <aside className="sidebar">
        <h1>Trusted News</h1>
        <nav>
          <NavLink to="/" end>
            Dashboard
          </NavLink>
          <NavLink to="/articles">Articles</NavLink>
          <NavLink to="/pending">Pending</NavLink>
          <NavLink to="/sources">Sources</NavLink>
          <NavLink to="/ingest">Ingest</NavLink>
          <NavLink to="/analytics">Analytics</NavLink>
          <NavLink to="/notifications">Notifications</NavLink>
        </nav>
        <p className="muted" style={{ marginTop: "1.5rem" }}>
          Signed in as {username}
        </p>
        <button className="linkish" onClick={() => logout()}>
          Log out
        </button>
      </aside>
      <main className="content">
        <Outlet />
      </main>
    </div>
  );
}
