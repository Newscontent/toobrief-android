import { FormEvent, useState } from "react";
import { Navigate } from "react-router-dom";
import { useAuth } from "../auth";

export function LoginPage() {
  const { username, loading, login } = useAuth();
  const [user, setUser] = useState("admin");
  const [password, setPassword] = useState("");
  const [error, setError] = useState("");

  if (!loading && username) {
    return <Navigate to="/" replace />;
  }

  const onSubmit = async (event: FormEvent) => {
    event.preventDefault();
    setError("");
    try {
      await login(user, password);
    } catch {
      setError("Invalid username or password");
    }
  };

  return (
    <div className="login-page">
      <form className="login-card" onSubmit={onSubmit}>
        <h1>Admin Login</h1>
        <p className="muted">Trusted News operations dashboard</p>
        {error ? <p className="error">{error}</p> : null}
        <label htmlFor="username">Username</label>
        <input
          id="username"
          value={user}
          onChange={(e) => setUser(e.target.value)}
          autoComplete="username"
        />
        <label htmlFor="password">Password</label>
        <input
          id="password"
          type="password"
          value={password}
          onChange={(e) => setPassword(e.target.value)}
          autoComplete="current-password"
        />
        <button className="primary" type="submit">
          Sign in
        </button>
      </form>
    </div>
  );
}
