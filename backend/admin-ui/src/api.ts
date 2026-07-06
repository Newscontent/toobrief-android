const API_BASE = "";

async function request<T>(path: string, options: RequestInit = {}): Promise<T> {
  const response = await fetch(`${API_BASE}${path}`, {
    ...options,
    credentials: "include",
    headers: {
      "Content-Type": "application/json",
      ...(options.headers || {}),
    },
  });
  if (response.status === 401) {
    throw new Error("unauthorized");
  }
  if (!response.ok) {
    const text = await response.text();
    throw new Error(text || `Request failed: ${response.status}`);
  }
  if (response.status === 204) {
    return undefined as T;
  }
  return response.json() as Promise<T>;
}

export const api = {
  login: (username: string, password: string) =>
    request("/api/v1/admin/login", {
      method: "POST",
      body: JSON.stringify({ username, password }),
    }),
  logout: () => request("/api/v1/admin/logout", { method: "POST" }),
  me: () => request<{ username: string; role: string }>("/api/v1/admin/me"),
  dashboard: () => request<Record<string, unknown>>("/api/v1/admin/dashboard"),
  articles: (params: URLSearchParams) =>
    request<Record<string, unknown>>(`/api/v1/admin/articles?${params}`),
  pending: () =>
    request<{ articles: Array<Record<string, unknown>>; total: number }>(
      "/api/v1/admin/articles/pending",
    ),
  approve: (id: string) =>
    request(`/api/v1/admin/articles/${id}/approve`, {
      method: "POST",
      body: JSON.stringify({ note: "" }),
    }),
  reject: (id: string) =>
    request(`/api/v1/admin/articles/${id}/reject`, {
      method: "POST",
      body: JSON.stringify({ note: "" }),
    }),
  boost: (id: string) =>
    request(`/api/v1/admin/articles/${id}/boost`, {
      method: "POST",
      body: JSON.stringify({ note: "" }),
    }),
  sources: () =>
    request<{ sources: Array<Record<string, unknown>> }>("/api/v1/admin/sources"),
  patchSource: (id: string, body: Record<string, unknown>) =>
    request(`/api/v1/admin/sources/${id}`, {
      method: "PATCH",
      body: JSON.stringify(body),
    }),
  ingest: () => request<Record<string, unknown>>("/api/v1/admin/ingest"),
  runIngest: () =>
    request<{ accepted: boolean; taskId: string }>("/api/v1/admin/ingest/run", {
      method: "POST",
    }),
  analytics: () => request<Record<string, unknown>>("/api/v1/admin/analytics"),
  notifications: () =>
    request<{ notifications: Array<Record<string, unknown>> }>(
      "/api/v1/admin/notifications",
    ),
  sendNotification: (body: Record<string, unknown>) =>
    request("/api/v1/admin/notifications/send", {
      method: "POST",
      body: JSON.stringify(body),
    }),
};
