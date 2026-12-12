import React, { useState } from 'react';
import { ArrowLeft, CircleCheck, Pencil, Plus } from 'lucide-react';
import { Link } from 'react-router';
import ExpenseList from './ExpenseList.jsx';
import { Avatar, ConfirmButton, InvitePeople, day, money } from './shared.jsx';

function Suggestion({ s, auth, names, waiting, readOnly, pay }) {
  const left = Math.round((s.amount - waiting) * 100) / 100, involved = [s.payerUserId, s.payeeUserId].includes(auth.userId);
  const [editing, setEditing] = useState(false), [amount, setAmount] = useState(''), [busy, setBusy] = useState(false);
  const who = id => id === auth.userId ? 'You' : names[id];
  return <div className="payment-row">
    <p><b>{who(s.payerUserId)}</b> {s.payerUserId === auth.userId ? 'pay' : 'pays'} <b>{s.payeeUserId === auth.userId ? 'you' : who(s.payeeUserId)}</b> <strong className="money">{money(s.amount)}</strong>{waiting > 0 && <small>{money(waiting)} waiting to be confirmed</small>}</p>
    {involved && !readOnly && left > 0 && !editing && <button className="action quiet" onClick={() => { setAmount(left); setEditing(true); }}>Record payment</button>}
    {editing && <form className="pay-form" onSubmit={async e => { e.preventDefault(); setBusy(true); if (await pay(s, Number(amount))) setEditing(false); setBusy(false); }}>
      <label>Amount paid<input required autoFocus type="number" inputMode="decimal" min="0.01" max={left} step="0.01" value={amount} onChange={e => setAmount(e.target.value)} /></label>
      <button className="action" disabled={busy}>Save payment</button><button type="button" className="action quiet" onClick={() => setEditing(false)}>Cancel</button>
    </form>}
  </div>;
}

function Payment({ p, auth, readOnly, resolve }) {
  const pending = p.status === 'PENDING', toMe = p.payeeUserId === auth.userId, byMe = p.payerUserId === auth.userId;
  return <div className="payment-row">
    <p><b>{byMe ? 'You' : p.payerName}</b> paid <b>{toMe ? 'you' : p.payeeName}</b> <strong className="money">{money(p.amount)}</strong><small>{day(p.createdAt)} · {pending ? (toMe ? 'Did you receive this?' : `Waiting for ${p.payeeName} to confirm`) : 'Confirmed'}</small></p>
    {!readOnly && <div className="actions">
      {pending && toMe && <><button className="action" onClick={() => resolve(p, 'confirm')}>Yes, received</button><button className="action quiet" onClick={() => resolve(p, 'decline')}>No</button></>}
      {pending && byMe && <button className="action quiet" onClick={() => resolve(p, 'cancel')}>Cancel</button>}
      {!pending && toMe && <ConfirmButton question="Remove this payment?" yes="Remove" onConfirm={() => resolve(p, 'decline')}>Undo</ConfirmButton>}
    </div>}
  </div>;
}

export default function GroupPage({ group, data, auth, call, rename, invite, removeExpense, pay, resolve, groupAction }) {
  const [n, setN] = useState(group.name), [editing, setEditing] = useState(false);
  const names = Object.fromEntries(data.members.map(m => [m.id, m.name])), isAdmin = group.adminUserId === auth.userId, readOnly = group.archived;
  const waitingFor = s => data.settlements.filter(p => p.status === 'PENDING' && p.payerUserId === s.payerUserId && p.payeeUserId === s.payeeUserId).reduce((sum, p) => sum + Number(p.amount), 0);
  return <main className={readOnly ? 'page' : 'page has-bar'}>
    <title>{`${group.name} · SplitSmart`}</title>
    <Link className="back" to="/"><ArrowLeft size={17} />All groups</Link>
    {readOnly && <p className="archived-note" role="status">This group is archived, so nothing can be changed.{isAdmin && <button className="action quiet" onClick={() => groupAction('restore')}>Restore group</button>}</p>}
    <header className="detail-hero"><div>
      {editing ? <form className="rename-group" onSubmit={e => { e.preventDefault(); rename(n); setEditing(false); }}><input required maxLength="255" aria-label="Group name" value={n} onChange={e => setN(e.target.value)} /><button>Save</button></form>
        : <><div className="title-row"><h1>{group.name}</h1>{!readOnly && <button className="title-edit" aria-label="Rename group" onClick={() => setEditing(true)}><Pencil size={17} /></button>}</div><p>{group.memberCount} {group.memberCount === 1 ? 'person' : 'people sharing expenses'}</p></>}
    </div>{!readOnly && <Link className="add-expense-button" to="expenses/new"><Plus size={19} />Add expense</Link>}</header>
    <section className="balance-strip">
      <article><small>You are owed</small><strong className={`money ${data.yourBalance > 0 ? 'owed' : ''}`}>{money(Math.max(data.yourBalance, 0))}</strong></article>
      <article><small>You owe</small><strong className={`money ${data.yourBalance < 0 ? 'owing' : ''}`}>{money(Math.max(-data.yourBalance, 0))}</strong></article>
    </section>
    <section className="card"><h2>Settle up</h2>
      {data.suggestions.length ? data.suggestions.map(s => <Suggestion key={`${s.payerUserId}-${s.payeeUserId}-${s.amount}`} s={s} auth={auth} names={names} waiting={waitingFor(s)} readOnly={readOnly} pay={pay} />) : <p className="settled"><CircleCheck size={19} />Everyone is settled up</p>}
    </section>
    <section className="detail-layout">
      <div className="stack">
        <ExpenseList auth={auth} members={data.members} readOnly={readOnly} version={data} call={call} remove={removeExpense} />
        {data.settlements.length > 0 && <section className="card"><h2>Payments</h2>{data.settlements.map(p => <Payment key={p.id} p={p} auth={auth} readOnly={readOnly} resolve={resolve} />)}</section>}
      </div>
      <aside className="card members-card">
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
