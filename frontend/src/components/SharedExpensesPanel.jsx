import { useEffect, useState } from "react";
import { X } from "lucide-react";
import { request } from "../api";

function money(value) {
  return new Intl.NumberFormat("en-US", {
    style: "currency",
    currency: "USD",
  }).format(Number(value || 0));
}

export default function SharedExpensesPanel({ token }) {
  const [groups, setGroups] = useState([]);
  const [selectedGroupId, setSelectedGroupId] = useState("");
  const [balances, setBalances] = useState([]);
  const [sharedExpenses, setSharedExpenses] = useState([]);
  const [groupName, setGroupName] = useState("");
  const [memberEmail, setMemberEmail] = useState("");
  const [sharedForm, setSharedForm] = useState({
    description: "",
    totalAmount: "",
    payerEmail: "",
    date: new Date().toISOString().slice(0, 10),
    shares: "",
    splitType: "AMOUNT",
  });
  const [settlement, setSettlement] = useState({ toUserEmail: "", amount: "" });
  const [sharingError, setSharingError] = useState("");

  async function loadGroups() {
    const result = await request("/groups", {}, token);
    setGroups(result);
    if (!selectedGroupId && result.length) setSelectedGroupId(String(result[0].id));
  }

  async function loadGroupData(groupId) {
    if (!groupId) return;
    const [nextBalances, nextExpenses] = await Promise.all([
      request(`/groups/${groupId}/balances`, {}, token),
      request(`/groups/${groupId}/expenses`, {}, token),
    ]);
    setBalances(nextBalances);
    setSharedExpenses(nextExpenses);
  }

  useEffect(() => {
    loadGroups().catch(() => setSharingError("Could not load shared groups."));
  }, [token]);

  useEffect(() => {
    loadGroupData(selectedGroupId).catch(() => setSharingError("Could not load group balances."));
  }, [selectedGroupId, token]);

  async function createGroup(event) {
    event.preventDefault();
    try {
      const group = await request("/groups", {
        method: "POST",
        body: JSON.stringify({ name: groupName }),
      }, token);
      setGroups((current) => [...current, group]);
      setSelectedGroupId(String(group.id));
      setGroupName("");
    } catch (error) {
      setSharingError(error.message || "Could not create group.");
    }
  }

  async function addMember(event) {
    event.preventDefault();
    try {
      const group = await request(`/groups/${selectedGroupId}/members`, {
        method: "POST",
        body: JSON.stringify({ email: memberEmail }),
      }, token);
      setGroups((current) => current.map((item) => item.id === group.id ? group : item));
      setMemberEmail("");
    } catch (error) {
      setSharingError(error.message || "Could not add member.");
    }
  }

  async function createSharedExpense(event) {
    event.preventDefault();
    try {
      const shares = sharedForm.shares.split(",").filter(Boolean).map((entry) => {
        const [userEmail, value] = entry.split(":").map((part) => part.trim());
        return sharedForm.splitType === "PERCENTAGE"
          ? { userEmail, percentage: value }
          : { userEmail, amount: value };
      });
      await request(`/groups/${selectedGroupId}/expenses`, {
        method: "POST",
        body: JSON.stringify({
          description: sharedForm.description,
          totalAmount: sharedForm.totalAmount,
          payerEmail: sharedForm.payerEmail,
          date: sharedForm.date,
          splitType: sharedForm.splitType,
          shares,
        }),
      }, token);
      setSharedForm((current) => ({ ...current, description: "", totalAmount: "", shares: "" }));
      await loadGroupData(selectedGroupId);
    } catch (error) {
      setSharingError(error.message || "Could not create shared expense.");
    }
  }

  async function settle(event) {
    event.preventDefault();
    try {
      await request(`/groups/${selectedGroupId}/settlements`, {
        method: "POST",
        body: JSON.stringify({ ...settlement, amount: Number(settlement.amount) }),
      }, token);
      setSettlement({ toUserEmail: "", amount: "" });
      await loadGroupData(selectedGroupId);
    } catch (error) {
      setSharingError(error.message || "Could not record settlement.");
    }
  }

  const selectedGroup = groups.find((group) => String(group.id) === String(selectedGroupId));

  return (
    <section className="panel shared-panel">
      <div className="panel-heading">
        <div><span className="eyebrow">GROUP LEDGER</span><h2>Shared expenses</h2></div>
        <span>{balances.length ? `${balances.length} open balance${balances.length === 1 ? "" : "s"}` : "Settled up"}</span>
      </div>
      {sharingError && <div className="form-message">{sharingError}<button onClick={() => setSharingError("")}><X size={14} /></button></div>}
      <form className="form-row" onSubmit={createGroup}>
        <label>New group<input required value={groupName} onChange={(event) => setGroupName(event.target.value)} placeholder="Roommates" /></label>
        <button className="secondary-button" type="submit">Create group</button>
      </form>
      {groups.length ? (
        <>
          <label>Group<select value={selectedGroupId} onChange={(event) => setSelectedGroupId(event.target.value)}>{groups.map((group) => <option key={group.id} value={group.id}>{group.name}</option>)}</select></label>
          <p>{selectedGroup?.members.map((member) => member.name).join(", ")}</p>
          <form className="form-row" onSubmit={addMember}>
            <label>Add member by email<input required type="email" value={memberEmail} onChange={(event) => setMemberEmail(event.target.value)} placeholder="friend@example.com" /></label>
            <button className="secondary-button" type="submit">Add member</button>
          </form>
          <div className="summary-grid">
            {balances.length ? balances.map((balance) => <article className="summary-card" key={`${balance.debtorEmail}-${balance.creditorEmail}`}><strong>{balance.debtorName} owes {balance.creditorName}</strong><small>{money(balance.amount)}</small></article>) : <article className="summary-card accent"><strong>Everyone is settled</strong><small>No outstanding balance in this group.</small></article>}
          </div>
          <form onSubmit={createSharedExpense}>
            <h3>Record a shared expense</h3>
            <div className="form-row"><label>Description<input required value={sharedForm.description} onChange={(event) => setSharedForm({ ...sharedForm, description: event.target.value })} placeholder="Groceries" /></label><label>Total<input required type="number" min="0.01" step="0.01" value={sharedForm.totalAmount} onChange={(event) => setSharedForm({ ...sharedForm, totalAmount: event.target.value })} /></label></div>
            <div className="form-row"><label>Paid by<input required type="email" value={sharedForm.payerEmail} onChange={(event) => setSharedForm({ ...sharedForm, payerEmail: event.target.value })} placeholder="payer@example.com" /></label><label>Split type<select value={sharedForm.splitType} onChange={(event) => setSharedForm({ ...sharedForm, splitType: event.target.value, shares: "" })}><option value="AMOUNT">Exact amounts</option><option value="PERCENTAGE">Percentages</option></select></label></div>
            <label>Shares (email:{sharedForm.splitType === "PERCENTAGE" ? "percent" : "amount"})<input required value={sharedForm.shares} onChange={(event) => setSharedForm({ ...sharedForm, shares: event.target.value })} placeholder={sharedForm.splitType === "PERCENTAGE" ? "a@example.com:60,b@example.com:40" : "a@example.com:10,b@example.com:10"} /></label>
            <small>{sharedForm.splitType === "PERCENTAGE" ? "Percentages must total 100%." : "Use exact amounts; unequal shares are supported."}</small>
            <button className="primary-button" type="submit">Add shared expense</button>
          </form>
          <form className="form-row" onSubmit={settle}>
            <label>Settle with<input required type="email" value={settlement.toUserEmail} onChange={(event) => setSettlement({ ...settlement, toUserEmail: event.target.value })} placeholder="creditor@example.com" /></label><label>Amount<input required type="number" min="0.01" step="0.01" value={settlement.amount} onChange={(event) => setSettlement({ ...settlement, amount: event.target.value })} /></label><button className="secondary-button" type="submit">Record payment</button>
          </form>
          <small>{sharedExpenses.length} shared expense{sharedExpenses.length === 1 ? "" : "s"} recorded</small>
        </>
      ) : <div className="empty-state">Create a group to start splitting expenses.</div>}
    </section>
  );
}