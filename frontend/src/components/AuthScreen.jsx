import { useState } from "react";
import { Wallet } from "lucide-react";
import { request, storeTokenPair } from "../api";

export default function AuthScreen({ onAuthenticated }) {
  const [mode, setMode] = useState("login");
  const [form, setForm] = useState({ name: "", email: "", password: "" });
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);

  async function submit(event) {
    event.preventDefault();
    setError("");
    setBusy(true);
    try {
      const result = await request(`/auth/${mode}`, {
        method: "POST",
        body: JSON.stringify(
          mode === "register"
            ? form
            : { email: form.email, password: form.password },
        ),
      });
      if (mode === "register") {
        setMode("login");
        setError("Account created. Sign in to continue.");
        return;
      }
      storeTokenPair(result);
      onAuthenticated(result.token);
    } catch (err) {
      setError(err.message || "Unable to connect to the API.");
    } finally {
      setBusy(false);
    }
  }

  return (
    <main className="auth-layout">
      <section className="auth-story">
        <span className="eyebrow">PERSONAL FINANCE, CLARIFIED</span>
        <h1>
          Your money,
          <br />
          <em>in focus.</em>
        </h1>
        <p>Track the everyday decisions that shape your bigger picture.</p>
        <div className="story-line" />
      </section>
      <section className="auth-panel">
        <div className="brand-mark">
          <Wallet size={18} /> ledgerly
        </div>
        <div className="auth-copy">
          <span className="eyebrow">WELCOME BACK</span>
          <h2>{mode === "login" ? "Sign in to your ledger" : "Start your ledger"}</h2>
          <p>
            {mode === "login"
              ? "Pick up where you left off."
              : "A calmer way to understand your spending."}
          </p>
        </div>
        <form onSubmit={submit}>
          {mode === "register" && (
            <label>
              Name
              <input
                type="text"
                required
                maxLength={100}
                value={form.name}
                onChange={(event) => setForm({ ...form, name: event.target.value })}
                placeholder="Your name"
              />
            </label>
          )}
          <label>
            Email
            <input
              type="email"
              required
              maxLength={100}
              value={form.email}
              onChange={(event) => setForm({ ...form, email: event.target.value })}
              placeholder="you@example.com"
            />
          </label>
          <label>
            Password
            <input
              type="password"
              required
              minLength="6"
              maxLength="72"
              value={form.password}
              onChange={(event) => setForm({ ...form, password: event.target.value })}
              placeholder="At least 6 characters"
            />
          </label>
          {error && <div className="form-message">{error}</div>}
          <button className="primary-button" disabled={busy}>
            {busy
              ? "Please wait..."
              : mode === "login"
                ? "Enter dashboard"
                : "Create account"}
          </button>
        </form>
        <button
          className="text-button"
          onClick={() => {
            setMode(mode === "login" ? "register" : "login");
            setError("");
          }}
        >
          {mode === "login"
            ? "New here? Create an account"
            : "Already have an account? Sign in"}
        </button>
      </section>
    </main>
  );
}