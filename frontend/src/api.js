const configuredApiUrl = import.meta.env.VITE_API_URL?.trim();
const defaultApiUrl =
  window.location.hostname === "localhost" ||
  window.location.hostname === "127.0.0.1"
    ? "http://localhost:8080"
    : "https://expense-tracker-backend-q5a1.onrender.com";
export const API_URL = (configuredApiUrl || defaultApiUrl).replace(/\/$/, "");

function expireSession() {
  localStorage.removeItem("ledgerly-token");
  localStorage.removeItem("ledgerly-refresh-token");
  window.dispatchEvent(new Event("auth-expired"));
}

async function getError(response) {
  const body = await response.text();
  if (!body) return `Request failed (${response.status})`;
  try {
    const parsed = JSON.parse(body);
    if (parsed.message || parsed.error) return parsed.message || parsed.error;
    if (parsed && typeof parsed === "object" && !Array.isArray(parsed)) {
      return Object.entries(parsed)
        .map(([field, message]) => `${field}: ${message}`)
        .join("\n");
    }
    return body;
  } catch {
    return body;
  }
}

async function send(path, options, accessToken) {
  const headers = {
    ...(options.body instanceof FormData
      ? {}
      : { "Content-Type": "application/json" }),
    ...(options.headers || {}),
  };
  if (accessToken) headers.Authorization = `Bearer ${accessToken}`;
  return fetch(`${API_URL}${path}`, { ...options, headers });
}

export async function request(path, options = {}, token) {
  const { responseType, ...fetchOptions } = options;
  const authRoute = path.startsWith("/auth/");
  let accessToken = token || (!authRoute && localStorage.getItem("ledgerly-token"));
  let response = await send(path, fetchOptions, accessToken);

  if (response.status === 401 && accessToken && path !== "/auth/refresh") {
    const refreshToken = localStorage.getItem("ledgerly-refresh-token");
    if (refreshToken) {
      const refreshResponse = await send(
        "/auth/refresh",
        {
          method: "POST",
          body: JSON.stringify({ refreshToken }),
        },
        null,
      );
      if (refreshResponse.ok) {
        const renewed = await refreshResponse.json();
        localStorage.setItem("ledgerly-token", renewed.token);
        localStorage.setItem("ledgerly-refresh-token", renewed.refreshToken);
        window.dispatchEvent(
          new CustomEvent("auth-refreshed", { detail: { token: renewed.token } }),
        );
        response = await send(path, fetchOptions, renewed.token);
      } else {
        expireSession();
        throw new Error("Your session expired. Please sign in again.");
      }
    } else {
      expireSession();
      throw new Error("Your session expired. Please sign in again.");
    }
  }

  if (response.status === 401 && accessToken) expireSession();
  if (!response.ok) throw new Error(await getError(response));
  if (responseType === "blob") return response.blob();
  if (response.headers.get("content-type")?.includes("application/json")) {
    return response.json();
  }
  return response.text();
}

export function storeTokenPair(tokens) {
  localStorage.setItem("ledgerly-token", tokens.token);
  localStorage.setItem("ledgerly-refresh-token", tokens.refreshToken);
}

export function clearTokenPair() {
  localStorage.removeItem("ledgerly-token");
  localStorage.removeItem("ledgerly-refresh-token");
}