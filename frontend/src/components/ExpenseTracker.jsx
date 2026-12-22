import { useEffect, useMemo, useState } from "react";
import {
  ArrowDownRight,
  ArrowUpRight,
  BarChart3,
  CalendarDays,
  Download,
  LogOut,
  Plus,
  Search,
  Trash2,
  Wallet,
  X,
} from "lucide-react";
import { clearTokenPair, request } from "../api";
import AuthScreen from "./AuthScreen";
import SharedExpensesPanel from "./SharedExpensesPanel";

const categories = [
  "Food",
  "Transport",
  "Housing",
  "Health",
  "Shopping",
  "Entertainment",
  "Other",
];

const emptyForm = {
  title: "",
  amount: "",
  category: "Food",
  type: "Expense",
  date: new Date().toISOString().slice(0, 10),
  description: "",
};

function money(value) {
  return new Intl.NumberFormat("en-US", {
    style: "currency",
    currency: "USD",
  }).format(Number(value || 0));
}

function download(blob, fileName) {
  const url = URL.createObjectURL(blob);
  const link = document.createElement("a");
  link.href = url;
  link.download = fileName;
  link.click();
  URL.revokeObjectURL(url);
}

export default function ExpenseTracker() {
  const [token, setToken] = useState(localStorage.getItem("ledgerly-token"));
  const [expenses, setExpenses] = useState([]);
  const [summary, setSummary] = useState({ totalExpense: 0, totalTransactions: 0 });
  const [monthly, setMonthly] = useState([]);
  const [query, setQuery] = useState("");
  const [category, setCategory] = useState("All");
  const [modal, setModal] = useState(false);
  const [form, setForm] = useState(emptyForm);
  const [receipt, setReceipt] = useState(null);
  const [ocrResult, setOcrResult] = useState(null);
  const [ocrBusy, setOcrBusy] = useState(false);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    const handleExpired = () => setToken(null);
    const handleRefreshed = (event) => setToken(event.detail.token);
    window.addEventListener("auth-expired", handleExpired);
    window.addEventListener("auth-refreshed", handleRefreshed);
    return () => {
      window.removeEventListener("auth-expired", handleExpired);
      window.removeEventListener("auth-refreshed", handleRefreshed);
    };
  }, []);

  async function loadData() {
    setLoading(true);
    setError("");
    try {
      const [all, totals, trend] = await Promise.all([
        request("/expenses", {}, token),
        request("/expenses/summary", {}, token),
        request("/expenses/monthly", {}, token),
      ]);
      setExpenses(all);
      setSummary(totals);
      setMonthly(trend || []);
    } catch (requestError) {
      setError(requestError.message || "Could not load your ledger.");
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    if (token) loadData();
  }, [token]);

  function logout() {
    clearTokenPair();
    setToken(null);
  }

  async function analyzeReceipt(file) {
    if (!file) return;
    const extension = file.name.split(".").pop()?.toLowerCase();
    const supportedExtensions = ["jpg", "jpeg", "png"];
    if (!supportedExtensions.includes(extension)) {
      setReceipt(null);
      setOcrResult({
        message: "Only JPG and PNG receipts are supported.",
      });
      return;
    }
    if (file.size > 10 * 1024 * 1024) {
      setReceipt(null);
      setOcrResult({
        message: "Receipt file must be 10 MB or smaller.",
      });
      return;
    }

    setReceipt(file);
    setOcrResult(null);
    setOcrBusy(true);
    try {
      const body = new FormData();
      body.append("file", file);
      const result = await request("/expenses/receipt/ocr", { method: "POST", body }, token);
      setOcrResult(result);
      setForm((current) => ({
        ...current,
        title: result.merchant || current.title,
        amount: result.amount ? String(result.amount) : current.amount,
        description: result.rawText || current.description,
      }));
    } catch (requestError) {
      setOcrResult({ message: requestError.message || "Could not read this receipt." });
    } finally {
      setOcrBusy(false);
    }
  }

  async function saveExpense(event) {
    event.preventDefault();
    try {
      const expense = await request("/expenses", {
        method: "POST",
        body: JSON.stringify({ ...form, amount: Number(form.amount) }),
      }, token);
      if (receipt) {
        const body = new FormData();
        body.append("file", receipt);
        await request(`/expenses/${expense.id}/receipt`, { method: "POST", body }, token);
      }
      setModal(false);
      setForm(emptyForm);
      setReceipt(null);
      setOcrResult(null);
      loadData();
    } catch (requestError) {
      setError(requestError.message || "Could not save this expense or upload its receipt.");
    }
  }

  async function removeExpense(id) {
    if (!window.confirm("Delete this expense?")) return;
    try {
      await request(`/expenses/${id}`, { method: "DELETE" }, token);
      loadData();
    } catch (requestError) {
      setError(requestError.message || "Could not delete this expense.");
    }
  }

  async function downloadReport() {
    try {
      download(await request("/expenses/report/pdf", { responseType: "blob" }, token), "Expense_Report.pdf");
    } catch (requestError) {
      setError(requestError.message || "Could not export PDF.");
    }
  }

  async function downloadCsv() {
    try {
      download(await request("/expenses/export/csv", { responseType: "blob" }, token), "expenses.csv");
    } catch (requestError) {
      setError(requestError.message || "Could not export CSV.");
    }
  }

  const visibleExpenses = useMemo(
    () => expenses.filter((item) =>
      (category === "All" || item.category === category) &&
      `${item.title || ""} ${item.description || ""} ${item.category || ""}`
        .toLowerCase()
        .includes(query.toLowerCase()),
    ),
    [expenses, category, query],
  );
  const maxMonth = Math.max(...monthly.map((item) => Number(item.totalAmount || 0)), 1);

  if (!token) return <AuthScreen onAuthenticated={setToken} />;

  return (
    <div className="app-shell">
      <aside>
        <div className="brand-mark"><Wallet size={18} /> ledgerly</div>
        <nav><a className="active"><BarChart3 size={17} /> Overview</a></nav>
        <div className="sidebar-bottom">
          <div className="profile-dot">U</div>
          <button className="icon-button" title="Sign out" onClick={logout}><LogOut size={17} /></button>
        </div>
      </aside>
      <main className="dashboard">
        <header>
          <div>
            <span className="eyebrow">{new Date().toLocaleDateString("en-US", { weekday: "long", month: "long", day: "numeric" }).toUpperCase()}</span>
            <h1>Good to see you.</h1>
          </div>
          <div className="header-actions">
            <button className="secondary-button" onClick={downloadCsv}><Download size={16} /> Export CSV</button>
            <button className="secondary-button" onClick={downloadReport}><Download size={16} /> Export PDF</button>
            <button className="primary-button compact" onClick={() => setModal(true)}><Plus size={17} /> Add expense</button>
          </div>
        </header>
        {error && <div className="notice">{error}<button onClick={() => setError("")}><X size={15} /></button></div>}
        <section className="summary-grid">
          <article className="summary-card accent"><div className="card-label">TOTAL SPEND <ArrowDownRight size={15} /></div><strong>{money(summary.totalExpense)}</strong><small>Across your recorded expenses</small></article>
          <article className="summary-card"><div className="card-label">TRANSACTIONS <ArrowUpRight size={15} /></div><strong>{summary.totalTransactions}</strong><small>Items in your ledger</small></article>
          <article className="summary-card"><div className="card-label">AVERAGE SPEND</div><strong>{money(summary.totalTransactions ? summary.totalExpense / summary.totalTransactions : 0)}</strong><small>Per transaction</small></article>
        </section>
        <section className="content-grid">
          <article className="panel trend-panel">
            <div className="panel-heading"><div><span className="eyebrow">MOMENTUM</span><h2>Monthly spending</h2></div><CalendarDays size={19} /></div>
            <div className="chart">
              {monthly.length ? monthly.map((item) => <div className="bar-wrap" key={item.month}><span>{money(item.totalAmount)}</span><div className="bar" style={{ height: `${Math.max(8, (Number(item.totalAmount) / maxMonth) * 100)}%` }} /><small>{item.month}</small></div>) : <div className="empty-state">Your monthly rhythm will appear here.</div>}
            </div>
          </article>
          <article className="panel insight-panel"><span className="eyebrow">LEDGER NOTE</span><h2>{summary.totalTransactions ? "Small entries add up." : "Start with one entry."}</h2><p>{summary.totalTransactions ? "Keep logging the ordinary purchases. Patterns become useful when they become visible." : "Add your first expense to start seeing your spending in context."}</p><div className="insight-rule" /></article>
        </section>
        <SharedExpensesPanel token={token} />
        <section className="panel expenses-panel">
          <div className="panel-heading">
            <div><span className="eyebrow">RECENT ACTIVITY</span><h2>Your expenses</h2></div>
            <div className="filters">
              <div className="search"><Search size={16} /><input value={query} onChange={(event) => setQuery(event.target.value)} placeholder="Search ledger" /></div>
              <select value={category} onChange={(event) => setCategory(event.target.value)}><option>All</option>{categories.map((item) => <option key={item}>{item}</option>)}</select>
            </div>
          </div>
          {loading ? <div className="empty-state">Loading your ledger...</div> : visibleExpenses.length ? (
            <div className="table-wrap"><table><thead><tr><th>DETAIL</th><th>CATEGORY</th><th>DATE</th><th>AMOUNT</th><th /></tr></thead><tbody>
              {visibleExpenses.map((item) => <tr key={item.id}><td><strong>{item.title}</strong><small>{item.description}</small></td><td><span className="category-pill">{item.category}</span></td><td>{item.date}</td><td className="amount">{money(item.amount)}</td><td><button className="delete-button" title="Delete expense" onClick={() => removeExpense(item.id)}><Trash2 size={15} /></button></td></tr>)}
            </tbody></table></div>
          ) : <div className="empty-state">No expenses match your filters.</div>}
        </section>
      </main>
      {modal && <div className="modal-backdrop" onMouseDown={(event) => event.target === event.currentTarget && setModal(false)}>
        <form className="modal" onSubmit={saveExpense}>
          <div className="modal-heading"><div><span className="eyebrow">NEW ENTRY</span><h2>Add an expense</h2></div><button type="button" className="icon-button" onClick={() => setModal(false)}><X size={18} /></button></div>
          <label>What was it?<input required maxLength={255} value={form.title} onChange={(event) => setForm({ ...form, title: event.target.value })} placeholder="Coffee with a friend" /></label>
          <div className="form-row"><label>Amount<input required type="number" min="0.01" step="0.01" value={form.amount} onChange={(event) => setForm({ ...form, amount: event.target.value })} placeholder="0.00" /></label><label>Category<select required value={form.category} onChange={(event) => setForm({ ...form, category: event.target.value })}>{categories.map((item) => <option key={item}>{item}</option>)}</select></label></div>
          <div className="form-row"><label>Date<input required type="date" value={form.date} onChange={(event) => setForm({ ...form, date: event.target.value })} /></label><label>Type<select required value={form.type} onChange={(event) => setForm({ ...form, type: event.target.value })}><option>Expense</option><option>Income</option></select></label></div>
          <label>Description<textarea required maxLength={1000} rows="3" value={form.description} onChange={(event) => setForm({ ...form, description: event.target.value })} placeholder="A little context helps later." /></label>
          <label>Receipt file<input type="file" accept=".jpg,.jpeg,.png,image/jpeg,image/png" onChange={(event) => analyzeReceipt(event.target.files?.[0])} /></label>
          {ocrBusy && <div className="form-message">Reading receipt...</div>}
          {ocrResult && !ocrBusy && <div className="form-message">{ocrResult.message || "Receipt analyzed. Review the fields before saving."}</div>}
          <button className="primary-button" type="submit"><Plus size={17} /> {ocrBusy ? "Reading receipt..." : "Save expense"}</button>
        </form>
      </div>}
    </div>
  );
}