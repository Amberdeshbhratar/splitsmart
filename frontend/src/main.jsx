import React, { useEffect, useState } from 'react';
import { createRoot } from 'react-dom/client';
import { BrowserRouter, Link, Route, Routes, useLocation, useNavigate } from 'react-router';
import './app.css';
import Account from './Account.jsx';
import Auth from './Auth.jsx';
import GroupRoutes from './GroupRoutes.jsx';
import Home from './Home.jsx';
import { Avatar, useToast } from './shared.jsx';

const KEY = 'splitsmart-auth';
const saved = () => { try { return JSON.parse(localStorage.getItem(KEY)) || null; } catch { return null; } };

const NotFound = () => <main className="page"><title>Not found · SplitSmart</title><div className="empty"><h2>There’s nothing here</h2><p>The link may be wrong or out of date.</p><Link className="action" to="/">All groups</Link></div></main>;

function Signed({ auth, setAuth, logout }) {
  const [toast, notify] = useToast(), { pathname } = useLocation();
  useEffect(() => { window.scrollTo(0, 0); }, [pathname]);
  return <div className="plain-shell">
    <header className="app-header"><div><Link className="wordmark" to="/"><span className="logo">S</span><b>SplitSmart</b></Link><nav className="account-nav"><Link to="/account" aria-label="Your account"><Avatar name={auth.name} /><span className="name">{auth.name}</span></Link><button className="link" onClick={logout}>Log out</button></nav></div></header>
    {toast}
    <Routes>
      <Route path="/" element={<Home key="active" auth={auth} notify={notify} archived={false} />} />
      <Route path="/archived" element={<Home key="archived" auth={auth} notify={notify} archived />} />
      <Route path="/account" element={<Account auth={auth} update={setAuth} notify={notify} deleted={logout} />} />
      <Route path="/groups/:groupId/*" element={<GroupScope auth={auth} notify={notify} />} />
      <Route path="*" element={<NotFound />} />
    </Routes>
  </div>;
}

/** Starts fresh for each group, so one group's data never shows under another's address. */
function GroupScope(props) {
  const id = useLocation().pathname.split('/')[2];
  return <GroupRoutes key={id} {...props} />;
}

function App() {
  const [auth, setAuthState] = useState(saved), [message, setMessage] = useState(''), navigate = useNavigate();
  const setAuth = value => { if (value) localStorage.setItem(KEY, JSON.stringify(value)); else localStorage.removeItem(KEY); setAuthState(value); };
  useEffect(() => {
    const expired = () => { setMessage('Your session expired. Please sign in again.'); setAuth(null); };
    window.addEventListener('splitsmart-session-expired', expired);
    return () => window.removeEventListener('splitsmart-session-expired', expired);
  }, []);
  // Signing in keeps the address, so a link opened while signed out still leads to the right page.
  return auth ? <Signed auth={auth} setAuth={setAuth} logout={() => { setMessage(''); setAuth(null); navigate('/'); }} /> : <Auth message={message} done={setAuth} />;
}

createRoot(document.getElementById('root')).render(<BrowserRouter><App /></BrowserRouter>);

if (import.meta.env.PROD && 'serviceWorker' in navigator) navigator.serviceWorker.register('/sw.js').catch(() => { /* the app works without it */ });
