import React, { useState } from 'react';
import { ArrowLeft } from 'lucide-react';
import { Link } from 'react-router';
import { api, ConfirmButton } from './shared.jsx';

export default function Account({ auth, update, notify, deleted }) {
  const [name, setName] = useState(auth.name), [current, setCurrent] = useState(''), [next, setNext] = useState(''), [password, setPassword] = useState('');
  const run = async action => { try { await action(); } catch (e) { notify(e.message, 'error'); } };
  const call = (path, method, body) => api(`/account${path}`, { method, token: auth.accessToken, body });
  return <main className="page narrow-page">
    <title>Your account · SplitSmart</title>
    <Link className="back" to="/"><ArrowLeft size={17} />All groups</Link>
    <header><h1>Your account</h1><p>{auth.email}</p></header>
    <section className="card account-card"><h2>Name</h2>
      <form onSubmit={e => { e.preventDefault(); run(async () => { const p = await call('', 'PUT', { name }); update({ ...auth, name: p.name }); notify('Name updated'); }); }}>
        <label>Your name<input required maxLength="120" autoComplete="name" value={name} onChange={e => setName(e.target.value)} /></label>
        <button className="action">Save name</button>
      </form>
    </section>
    <section className="card account-card"><h2>Password</h2><p>Changing it signs you out on your other devices.</p>
      <form onSubmit={e => { e.preventDefault(); run(async () => { update(await call('/password', 'PUT', { currentPassword: current, newPassword: next })); setCurrent(''); setNext(''); notify('Password changed'); }); }}>
        <label>Current password<input required type="password" autoComplete="current-password" value={current} onChange={e => setCurrent(e.target.value)} /></label>
        <label>New password<input required type="password" minLength="8" autoComplete="new-password" placeholder="At least 8 characters" value={next} onChange={e => setNext(e.target.value)} /></label>
        <button className="action">Change password</button>
      </form>
    </section>
    <section className="card account-card"><h2>Delete account</h2>
      <p>You need to be settled up in every group first. Your name and email are erased, and shared expenses show “Deleted user”. This can't be undone.</p>
      <label>Password<input type="password" autoComplete="current-password" value={password} onChange={e => setPassword(e.target.value)} /></label>
      {password && <ConfirmButton className="action danger" question="Delete your account for good?" yes="Delete account" onConfirm={() => run(async () => { await call('/delete', 'POST', { password }); deleted(); })}>Delete my account</ConfirmButton>}
    </section>
  </main>;
}
