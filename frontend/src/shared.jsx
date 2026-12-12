import React, { useEffect, useState } from 'react';
import { BedDouble, Car, Clapperboard, HeartPulse, ReceiptText, ShoppingBag, Tag, Utensils } from 'lucide-react';

const API = import.meta.env.VITE_API_URL || '/api';

export const money = n => new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR', maximumFractionDigits: 2 }).format(Number(n || 0));
export const day = value => new Date(value).toLocaleDateString('en-IN', { day: 'numeric', month: 'short', year: 'numeric' });

export async function api(path, { method = 'GET', token, body } = {}) {
  const r = await fetch(API + path, { method, headers: { 'Content-Type': 'application/json', ...(token && { Authorization: `Bearer ${token}` }) }, ...(body && { body: JSON.stringify(body) }) })
    .catch(() => { throw Error('Can’t reach SplitSmart. Check your connection and try again.'); });
  const d = r.status === 204 ? null : await r.json().catch(() => ({}));
  if (!r.ok) {
    if (r.status === 401 && token) window.dispatchEvent(new Event('splitsmart-session-expired'));
    throw Object.assign(Error(d?.message || 'Request failed.'), { code: d?.code });
  }
  return d;
}

export const CATEGORIES = { FOOD: [Utensils, 'Food'], TRAVEL: [Car, 'Travel'], STAY: [BedDouble, 'Stay'], SHOPPING: [ShoppingBag, 'Shopping'], BILLS: [ReceiptText, 'Bills'], ENTERTAINMENT: [Clapperboard, 'Entertainment'], HEALTH: [HeartPulse, 'Health'], OTHER: [Tag, 'Other'] };

export const Avatar = ({ name }) => <span className="avatar">{(name || '?')[0]?.toUpperCase()}</span>;

/** Asks once more before running, for actions that are hard to take back. */
export function ConfirmButton({ children, question, yes = 'Yes', onConfirm, className = 'action quiet' }) {
  const [asking, setAsking] = useState(false), [busy, setBusy] = useState(false);
  if (!asking) return <button type="button" className={className} onClick={() => setAsking(true)}>{children}</button>;
  return <span className="confirm" role="group" aria-label={question}>
    <span>{question}</span>
    <button type="button" className="action danger" disabled={busy} onClick={async () => { setBusy(true); try { await onConfirm(); } finally { setBusy(false); setAsking(false); } }}>{yes}</button>
    <button type="button" className="action quiet" disabled={busy} onClick={() => setAsking(false)}>Cancel</button>
  </span>;
}

export function InvitePeople({ token, onInvite }) {
  const [q, setQ] = useState(''), [items, setItems] = useState([]), valid = /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(q.trim());
  useEffect(() => {
    if (q.trim().length < 2) return setItems([]);
    let ok = true;
    const t = setTimeout(async () => { try { const r = await api(`/users/search?q=${encodeURIComponent(q)}`, { token }); if (ok) setItems(r); } catch { /* suggestions are optional */ } }, 180);
    return () => { ok = false; clearTimeout(t); };
  }, [q, token]);
  const go = email => { onInvite(email); setQ(''); setItems([]); };
  return <div className="picker invite-picker">
    <input value={q} onChange={e => setQ(e.target.value)} placeholder="Name or full email" aria-label="Name or full email" />
    {(items.length > 0 || valid) && <div className="suggestions">
      {items.map(p => <button className="person" type="button" key={p.email} onClick={() => go(p.email)}><b>{p.name}</b><small>{p.email}</small></button>)}
      {valid && !items.some(p => p.email === q.trim().toLowerCase()) && <button className="person invite-action" type="button" onClick={() => go(q.trim())}><b>Invite {q.trim()}</b><small>Send an invitation by email</small></button>}
    </div>}
  </div>;
}
