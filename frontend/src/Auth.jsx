import React, { useState } from 'react';
import { MailWarning } from 'lucide-react';
import { api, useToast } from './shared.jsx';

const TITLES = { login: 'Sign in', register: 'Create account', verify: 'Verify your email', forgot: 'Reset your password', reset: 'Choose a new password' };
const ACTIONS = { ...TITLES, verify: 'Verify and continue', forgot: 'Send reset code', reset: 'Save and sign in' };

export default function Auth({ done, message }) {
  const [mode, setMode] = useState('login'), [f, setF] = useState({ name: '', email: '', password: '', code: '' }), [e, setE] = useState(''), [info, setInfo] = useState(message || ''), [busy, setBusy] = useState(false), [toast, notify] = useToast();
  const sent = () => notify('Code sent. If it’s not in your inbox, please check your spam folder.');
  const set = key => x => setF({ ...f, [key]: x.target.value });
  const go = (next, text = '') => { setMode(next); setE(''); setInfo(text); };
  const post = (path, body) => api(`/auth/${path}`, { method: 'POST', body });
  const credentials = { email: f.email, password: f.password };
  const run = async action => {
    setBusy(true); setE('');
    try { await action(); } catch (y) {
      if (y.code === 'EMAIL_NOT_VERIFIED') go('verify', 'Verify your email to finish signing in. Use the code we sent you, or send a new one.');
      else setE(y.message);
    } finally { setBusy(false); }
  };
  const steps = {
    login: async () => done(await post('login', credentials)),
    register: async () => { await post('register', { ...credentials, name: f.name }); setF({ ...f, code: '' }); go('verify', `We sent a 6-digit code to ${f.email}.`); sent(); },
    verify: async () => done(await post('verify-email', { ...credentials, code: f.code })),
    forgot: async () => { await post('forgot-password', { email: f.email }); setF({ ...f, code: '', password: '' }); go('reset', `If ${f.email} has an account, we sent it an 8-digit code.`); notify('If the email isn’t in your inbox, please check your spam folder.'); },
    reset: async () => done(await post('reset-password', { email: f.email, code: f.code, password: f.password })),
  };
  const resend = () => run(async () => { await post('resend-code', credentials); setInfo(`We sent a new code to ${f.email}.`); sent(); });
  const choosing = mode === 'register' || mode === 'reset', digits = mode === 'reset' ? 8 : 6;
  return <main className="auth">
    {toast}
    <title>{`${TITLES[mode]} · SplitSmart`}</title>
    <section className="pitch"><span className="logo">S</span><h1>SplitSmart</h1><h2>Spend together.<br />Settle simply.</h2></section>
    <section className="login">
      <h2>{TITLES[mode]}</h2>{info && <p role="status">{info}</p>}
      {(mode === 'verify' || mode === 'reset') && <p className="hint"><MailWarning size={19} /><span>Can’t find the email? <b>Check your spam or junk folder</b> and mark it “Not spam”. It can take a minute to arrive.</span></p>}
      <form onSubmit={x => { x.preventDefault(); run(steps[mode]); }}>
        {mode === 'register' && <label>Name<input required maxLength="120" autoComplete="name" value={f.name} onChange={set('name')} /></label>}
        {['login', 'register', 'forgot'].includes(mode) && <label>Email<input required type="email" autoComplete="email" value={f.email} onChange={set('email')} /></label>}
        {(mode === 'verify' || mode === 'reset') && <label>{digits}-digit code<input required inputMode="numeric" autoComplete="one-time-code" pattern={`[0-9]{${digits}}`} maxLength={digits} value={f.code} onChange={set('code')} /></label>}
        {['login', 'register', 'reset'].includes(mode) && <label>{mode === 'reset' ? 'New password' : 'Password'}<input required type="password" minLength={choosing ? 8 : undefined} autoComplete={choosing ? 'new-password' : 'current-password'} placeholder={choosing ? 'At least 8 characters' : undefined} value={f.password} onChange={set('password')} /></label>}
        {e && <p className="error" role="alert">{e}</p>}
        <button disabled={busy}>{ACTIONS[mode]}</button>
      </form>
      {mode === 'verify' && <p><button className="link" disabled={busy} onClick={resend}>Send a new code</button></p>}
      {mode === 'reset' && <p><button className="link" disabled={busy} onClick={() => go('forgot')}>Send a new code</button></p>}
      {mode === 'login' && <p><button className="link" onClick={() => go('forgot')}>Forgot password?</button></p>}
      <button className="link" onClick={() => go(mode === 'login' ? 'register' : 'login')}>{mode === 'login' ? 'Create an account' : 'Sign in instead'}</button>
    </section>
  </main>;
}
