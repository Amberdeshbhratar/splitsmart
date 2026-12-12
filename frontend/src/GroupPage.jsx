import React, { useState } from 'react';
import { Avatar, CATEGORIES, ConfirmButton, InvitePeople, day, money } from './shared.jsx';

function ExpenseRow({ x, auth, readOnly, edit, remove }) {
  const [open, setOpen] = useState(false), [icon, category] = CATEGORIES[x.category] || CATEGORIES.OTHER;
  const mine = x.splits.find(s => s.userId === auth.userId);
  return <article className="expense-item">
    <button className="expense-summary" aria-expanded={open} onClick={() => setOpen(!open)}>
      <span className="expense-mark" aria-hidden="true">{icon}</span>
      <span className="expense-text"><b>{x.description}</b><small>{x.paidByUserId === auth.userId ? 'You' : x.paidByName} paid · {day(x.expenseDate)} · {mine ? `your share ${money(mine.owedAmount)}` : 'not split with you'}</small></span>
      <strong>{money(x.totalAmount)}</strong><span className="chevron" aria-hidden="true">{open ? '▴' : '▾'}</span>
    </button>
    {open && <div className="expense-detail">
      <p><b>{category}</b>{x.notes && <> · <span className="notes">{x.notes}</span></>}</p>
      <ul>{x.splits.map(s => <li key={s.userId}><span>{s.userId === auth.userId ? 'You' : s.name}</span><span>{money(s.owedAmount)}</span></li>)}</ul>
      {x.locked ? <small>Someone in this expense has left the group, so it can't be changed.</small>
        : !readOnly && <div className="actions"><button className="action quiet" onClick={() => edit(x)}>Edit</button><ConfirmButton question={`Delete “${x.description}”?`} yes="Delete" onConfirm={() => remove(x)}>Delete</ConfirmButton></div>}
    </div>}
  </article>;
}

function Suggestion({ s, auth, names, waiting, readOnly, pay }) {
  const left = Math.round((s.amount - waiting) * 100) / 100, involved = [s.payerUserId, s.payeeUserId].includes(auth.userId);
  const [editing, setEditing] = useState(false), [amount, setAmount] = useState(''), [busy, setBusy] = useState(false);
  const who = id => id === auth.userId ? 'You' : names[id];
  return <div className="payment-row">
    <p><b>{who(s.payerUserId)}</b> → <b>{who(s.payeeUserId)}</b> <strong>{money(s.amount)}</strong>{waiting > 0 && <small>{money(waiting)} waiting to be confirmed</small>}</p>
    {involved && !readOnly && left > 0 && !editing && <button className="action" onClick={() => { setAmount(left); setEditing(true); }}>Record payment</button>}
    {editing && <form className="pay-form" onSubmit={async e => { e.preventDefault(); setBusy(true); if (await pay(s, Number(amount))) setEditing(false); setBusy(false); }}>
      <label>Amount paid<input required autoFocus type="number" min="0.01" max={left} step="0.01" value={amount} onChange={e => setAmount(e.target.value)} /></label>
      <button className="action" disabled={busy}>Save payment</button><button type="button" className="action quiet" onClick={() => setEditing(false)}>Cancel</button>
    </form>}
  </div>;
}

function Payment({ p, auth, readOnly, resolve }) {
  const pending = p.status === 'PENDING', toMe = p.payeeUserId === auth.userId, byMe = p.payerUserId === auth.userId;
  return <div className="payment-row">
    <p><b>{byMe ? 'You' : p.payerName}</b> paid <b>{toMe ? 'you' : p.payeeName}</b> <strong>{money(p.amount)}</strong><small>{day(p.createdAt)} · {pending ? (toMe ? 'Did you receive this?' : `Waiting for ${p.payeeName} to confirm`) : 'Confirmed'}</small></p>
    {!readOnly && <div className="actions">
      {pending && toMe && <><button className="action" onClick={() => resolve(p, 'confirm')}>Yes, received</button><button className="action quiet" onClick={() => resolve(p, 'decline')}>No</button></>}
      {pending && byMe && <button className="action quiet" onClick={() => resolve(p, 'cancel')}>Cancel</button>}
      {!pending && toMe && <ConfirmButton question="Remove this payment?" yes="Remove" onConfirm={() => resolve(p, 'decline')}>Undo</ConfirmButton>}
    </div>}
  </div>;
}

export default function GroupPage({ group, data, auth, back, add, rename, invite, edit, removeExpense, pay, resolve, groupAction }) {
  const [n, setN] = useState(group.name), [editing, setEditing] = useState(false);
  const names = Object.fromEntries(data.members.map(m => [m.id, m.name])), isAdmin = group.adminUserId === auth.userId, readOnly = group.archived;
  const waitingFor = s => data.settlements.filter(p => p.status === 'PENDING' && p.payerUserId === s.payerUserId && p.payeeUserId === s.payeeUserId).reduce((sum, p) => sum + Number(p.amount), 0);
  return <main className="page">
    <button className="back" onClick={back}>← All groups</button>
    {readOnly && <p className="archived-note" role="status">This group is archived, so nothing can be changed.{isAdmin && <button className="action quiet" onClick={() => groupAction('restore')}>Restore group</button>}</p>}
    <header className="detail-hero"><div><p className="eyebrow">GROUP</p>
      {editing ? <form className="rename-group" onSubmit={e => { e.preventDefault(); rename(n); setEditing(false); }}><input required maxLength="255" aria-label="Group name" value={n} onChange={e => setN(e.target.value)} /><button>Save</button></form>
        : <><h1>{group.name} {!readOnly && <button className="title-edit" onClick={() => setEditing(true)}>Edit</button>}</h1><p>{group.memberCount} {group.memberCount === 1 ? 'person' : 'people sharing expenses'}</p></>}
    </div>{!readOnly && <button className="add-expense-button" onClick={add}><span>＋</span>Add expense</button>}</header>
    <section className="balance-strip">
      <article><small>YOU ARE OWED</small><strong>{money(Math.max(data.yourBalance, 0))}</strong></article>
      <article><small>YOU OWE</small><strong className="red">{money(Math.max(-data.yourBalance, 0))}</strong></article>
      <article className="settle"><small>SETTLE UP</small>{data.suggestions.length ? data.suggestions.map(s => <Suggestion key={`${s.payerUserId}-${s.payeeUserId}-${s.amount}`} s={s} auth={auth} names={names} waiting={waitingFor(s)} readOnly={readOnly} pay={pay} />) : <p>✓ Everyone is settled up.</p>}</article>
    </section>
    <section className="detail-layout">
      <div className="stack">
        <section className="card activity"><div className="section-heading"><div><p className="eyebrow">ACTIVITY</p><h2>All expenses</h2></div><span>{data.expenses.length} total</span></div>
          {data.expenses.length ? data.expenses.map(x => <ExpenseRow key={x.id} x={x} auth={auth} readOnly={readOnly} edit={edit} remove={removeExpense} />) : <p>No expenses yet.</p>}</section>
        {data.settlements.length > 0 && <section className="card"><p className="eyebrow">PAYMENTS</p><h2>Recorded payments</h2>{data.settlements.map(p => <Payment key={p.id} p={p} auth={auth} readOnly={readOnly} resolve={resolve} />)}</section>}
      </div>
      <aside className="card members-card"><p className="eyebrow">PEOPLE</p>
        {readOnly ? <h2>Members</h2> : <><h2>Add people</h2><InvitePeople token={auth.accessToken} onInvite={invite} /></>}
        <div className="people-list">{data.members.map(m => <div className="person-line" key={m.id}><Avatar name={m.name} />
          <div><b>{m.id === auth.userId ? 'You' : m.name}{m.id === group.adminUserId && <span className="badge">Admin</span>}</b><small>{m.email}</small>
            {isAdmin && m.id !== auth.userId && <div className="actions"><ConfirmButton question={`Make ${m.name} the admin instead of you?`} onConfirm={() => groupAction('admin', m)}>Make admin</ConfirmButton>{!readOnly && <ConfirmButton question={`Remove ${m.name}?`} yes="Remove" onConfirm={() => groupAction('remove', m)}>Remove</ConfirmButton>}</div>}
          </div></div>)}</div>
        <div className="actions group-actions">
          {isAdmin && !readOnly && <ConfirmButton question="Archive this group? You can restore it later." yes="Archive" onConfirm={() => groupAction('archive')}>Archive group</ConfirmButton>}
          <ConfirmButton question={`Leave ${group.name}?`} yes="Leave" onConfirm={() => groupAction('leave')}>Leave group</ConfirmButton>
        </div>
      </aside>
    </section>
  </main>;
}
