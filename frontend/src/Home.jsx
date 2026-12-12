import React, { useState } from 'react';
import { ArrowLeft, ChevronRight, Plus } from 'lucide-react';
import { Link, useNavigate } from 'react-router';
import { Empty, LoadError, Loading, useLoad } from './loading.jsx';
import { api, money } from './shared.jsx';

function Balance({ amount }) {
  if (amount > 0) return <span className="owed">You’re owed {money(amount)}</span>;
  if (amount < 0) return <span className="owing">You owe {money(-amount)}</span>;
  return <span>Settled up</span>;
}

export default function Home({ auth, notify, archived }) {
  const navigate = useNavigate(), [name, setName] = useState(''), [busy, setBusy] = useState(false);
  const { data: groups, error, reload } = useLoad(() => api('/groups', { token: auth.accessToken }), [auth.accessToken]);
  const create = async e => {
    e.preventDefault(); if (!name.trim()) return;
    setBusy(true);
    try { const g = await api('/groups', { method: 'POST', token: auth.accessToken, body: { name } }); notify('Group created'); navigate(`/groups/${g.id}`); } catch (x) { notify(x.message, 'error'); setBusy(false); }
  };
  const total = sign => (groups || []).reduce((sum, g) => sum + Math.max(0, sign * Math.round(g.yourBalance * 100)), 0) / 100;
  const shown = groups?.filter(g => g.archived === archived), archivedCount = groups?.filter(g => g.archived).length;
  return <main className="page">
    <title>{archived ? 'Archived groups · SplitSmart' : 'SplitSmart'}</title>
    <section className="home-hero"><div><h1>{archived ? 'Archived groups' : 'Groups'}</h1><p>Everything you share, in one calm place.</p></div>
      {!archived && <form className="create-inline" onSubmit={create}><input value={name} maxLength="255" onChange={e => setName(e.target.value)} placeholder="e.g. Goa trip" aria-label="New group name" /><button disabled={busy}><Plus size={18} />Create group</button></form>}</section>
    {error && !groups ? <LoadError error={error} retry={reload} /> : !groups ? <Loading label="Loading your groups" /> : <>
      {!archived && groups.length > 0 && <section className="balance-strip totals" aria-label="Across all your groups">
        <article><small>You are owed in total</small><strong className={`money ${total(1) ? 'owed' : ''}`}>{money(total(1))}</strong></article>
        <article><small>You owe in total</small><strong className={`money ${total(-1) ? 'owing' : ''}`}>{money(total(-1))}</strong></article>
      </section>}
      {shown.length > 0 ? <section className="groups-grid">{shown.map(g => <Link className="group-card" key={g.id} to={`/groups/${g.id}`}><span className="group-card-icon">{g.name[0]}</span><div><h2>{g.name}</h2><p>{g.memberCount} member{g.memberCount === 1 ? '' : 's'}</p><p className="card-balance"><Balance amount={g.yourBalance} /></p></div><ChevronRight size={20} /></Link>)}</section>
        : archived ? <Empty title="No archived groups"><p>Groups you archive are kept here, so you can look back at them.</p></Empty>
          : <Empty title={archivedCount ? 'No active groups' : 'Start your first group'}><p>Create a group for a trip, a flat or a night out. Then add people and expenses, and SplitSmart works out who pays whom.</p></Empty>}
      {archived ? <p><Link className="text-link" to="/"><ArrowLeft size={17} />Active groups</Link></p> : archivedCount > 0 && <p><Link className="text-link" to="/archived">Archived groups ({archivedCount})</Link></p>}
    </>}
  </main>;
}
