import React, { useEffect, useState } from 'react';
import { createRoot } from 'react-dom/client';
import './styles.css';
import './form-fixes.css';
import './dashboard.css';
import './features.css';
import Account from './Account.jsx';
import Auth from './Auth.jsx';
import ExpenseEditor from './ExpenseEditor.jsx';
import GroupPage from './GroupPage.jsx';
import { api, Avatar } from './shared.jsx';

const KEY = 'splitsmart-auth';
const saved = () => { try { return JSON.parse(localStorage.getItem(KEY)) || null; } catch { return null; } };

function Toast({ notice, onClose }) {
  if (!notice) return null;
  return <div className={`toast ${notice.tone || 'success'}`} role="status"><span>{notice.tone === 'error' ? '!' : '✓'}</span><p>{notice.message}</p><button onClick={onClose} aria-label="Dismiss notification">×</button></div>;
}

function Header({ auth, home, account, logout }) {
  return <header className="app-header"><button className="wordmark" onClick={home}><span className="logo">S</span><b>SplitSmart</b></button><div><Avatar name={auth.name} /><button className="link" onClick={account} aria-label="Your account">{auth.name}</button><button className="link" onClick={logout}>Log out</button></div></header>;
}

function Groups({ groups, open, create }) {
  const [n, setN] = useState(''), [showArchived, setShowArchived] = useState(false);
  const archived = groups.filter(g => g.archived), shown = showArchived ? archived : groups.filter(g => !g.archived);
  return <main className="page">
    <section className="home-hero"><div><p className="eyebrow">YOUR SPACE</p><h1>{showArchived ? 'Archived groups' : 'Groups'}</h1><p>Everything you share, in one calm place.</p></div>
      <form className="create-inline" onSubmit={e => { e.preventDefault(); if (n.trim()) { create(n); setN(''); } }}><input value={n} maxLength="255" onChange={e => setN(e.target.value)} placeholder="e.g. Goa trip" aria-label="New group name" /><button>Create group</button></form></section>
    <section className="groups-grid">{shown.map(g => <button className="group-card" key={g.id} onClick={() => open(g.id)}><span className="group-card-icon">{g.name[0]}</span><div><h2>{g.name}</h2><p>{g.memberCount} member{g.memberCount === 1 ? '' : 's'}</p></div><span className="open-arrow">→</span></button>)}</section>
    {(archived.length > 0 || showArchived) && <p><button className="link" onClick={() => setShowArchived(!showArchived)}>{showArchived ? '← Active groups' : `Archived groups (${archived.length})`}</button></p>}
  </main>;
}

function Dashboard({ auth, setAuth, logout }) {
  const [groups, setGroups] = useState([]), [active, setActive] = useState(), [data, setData] = useState(), [page, setPage] = useState('groups'), [editing, setEditing] = useState(), [notice, setNotice] = useState();
  const notify = (message, tone = 'success') => setNotice({ message, tone });
  useEffect(() => { if (!notice) return; const t = setTimeout(() => setNotice(null), 4500); return () => clearTimeout(t); }, [notice]);
  const call = (path, method = 'GET', body) => api(path, { method, body, token: auth.accessToken });
  const load = async id => {
    const [gs, members, balances, suggestions, expenses, settlements] = await Promise.all([call('/groups'), ...['members', 'balances', 'settlement-suggestions', 'expenses', 'settlements'].map(x => call(`/groups/${id}/${x}`))]);
    setGroups(gs); setActive(gs.find(g => g.id === id)); setData({ members, expenses, suggestions, settlements, yourBalance: Number(balances[auth.userId] || 0) });
  };
  /** Runs a change, then shows either the result or the server's reason. Returns whether it worked. */
  const run = async (action, message) => { try { const text = await action(); if (message || text) notify(message || text); return true; } catch (e) { notify(e.message, 'error'); return false; } };
  const open = id => run(async () => { await load(id); setPage('detail'); });
  const home = () => { setPage('groups'); run(async () => { setGroups(await call('/groups')); }); };
  useEffect(() => { home(); }, []);
  const path = active && `/groups/${active.id}`;
  const change = (action, message) => run(async () => { const text = await action(); await load(active.id); return typeof text === 'string' ? text : undefined; }, message);

  const save = async body => {
    await call(`${path}/expenses${editing ? `/${editing.id}` : ''}`, editing ? 'PUT' : 'POST', body);
    notify(editing ? 'Expense updated' : 'Expense added to the group'); await load(active.id);
  };
  const pay = (s, amount) => change(async () => {
    const p = await call(`${path}/settlements`, 'POST', { payerUserId: s.payerUserId, payeeUserId: s.payeeUserId, amount });
    return p.status === 'PENDING' ? `Payment recorded. ${p.payeeName} needs to confirm it.` : 'Payment recorded. Balances updated.';
  });
  const resolve = (p, how) => change(() => how === 'cancel' ? call(`${path}/settlements/${p.id}`, 'DELETE') : call(`${path}/settlements/${p.id}/${how}`, 'POST'), { confirm: 'Payment confirmed', decline: 'Payment removed', cancel: 'Payment cancelled' }[how]);
  const groupAction = (what, member) => {
    if (what === 'leave') return run(async () => { await call(`${path}/leave`, 'POST'); home(); }, `You left ${active.name}`);
    if (what === 'admin') return change(() => call(`${path}/admin`, 'PUT', { userId: member.id }), `${member.name} is now the admin`);
    if (what === 'remove') return change(() => call(`${path}/members/${member.id}`, 'DELETE'), `${member.name} was removed`);
    return change(() => call(`${path}/archive`, 'PUT', { archived: what === 'archive' }), what === 'archive' ? 'Group archived' : 'Group restored');
  };

  return <div className="plain-shell">
    <Header auth={auth} home={home} account={() => setPage('account')} logout={logout} /><Toast notice={notice} onClose={() => setNotice(null)} />
    {page === 'groups' && <Groups groups={groups} open={open} create={name => run(async () => { const g = await call('/groups', 'POST', { name }); await load(g.id); setPage('detail'); }, 'Group created')} />}
    {page === 'account' && <Account auth={auth} back={home} update={setAuth} notify={notify} deleted={logout} />}
    {page === 'detail' && active && <GroupPage key={active.id} group={active} data={data} auth={auth} back={home}
      add={() => { setEditing(); setPage('editor'); }} edit={x => { setEditing(x); setPage('editor'); }}
      removeExpense={x => change(() => call(`${path}/expenses/${x.id}`, 'DELETE'), 'Expense deleted')}
      rename={name => change(async () => { await call(path, 'PUT', { name }); }, 'Group name updated')}
      invite={email => change(async () => (await call(`${path}/members`, 'POST', { email })).status === 'ADDED' ? 'Member added to the group' : 'Invitation email sent')}
      pay={pay} resolve={resolve} groupAction={groupAction} />}
    {page === 'editor' && active && <ExpenseEditor group={active} members={data.members} auth={auth} expense={editing} onBack={() => setPage('detail')} save={save} />}
  </div>;
}

function App() {
  const [auth, setAuthState] = useState(saved), [message, setMessage] = useState('');
  const setAuth = value => { if (value) localStorage.setItem(KEY, JSON.stringify(value)); else localStorage.removeItem(KEY); setAuthState(value); };
  useEffect(() => {
    const expired = () => { setMessage('Your session expired. Please sign in again.'); setAuth(null); };
    window.addEventListener('splitsmart-session-expired', expired);
    return () => window.removeEventListener('splitsmart-session-expired', expired);
  }, []);
  return auth ? <Dashboard auth={auth} setAuth={setAuth} logout={() => { setMessage(''); setAuth(null); }} /> : <Auth message={message} done={setAuth} />;
}

createRoot(document.getElementById('root')).render(<App />);
