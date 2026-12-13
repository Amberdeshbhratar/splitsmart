import React, { useState } from 'react';
import { Link, Route, Routes, useNavigate, useParams } from 'react-router';
import ExpenseEditor from './ExpenseEditor.jsx';
import GroupPage from './GroupPage.jsx';
import { LoadError, Loading, useLoad } from './loading.jsx';
import { api } from './shared.jsx';

const HomeLink = () => <Link className="action quiet" to="/">All groups</Link>;

/** Everything under /groups/:groupId. Loads the group once and shares it between its pages. */
export default function GroupRoutes({ auth, notify }) {
  const { groupId } = useParams(), navigate = useNavigate(), base = `/groups/${groupId}`;
  const call = (path = '', method = 'GET', body) => api(base + path, { method, body, token: auth.accessToken });
  const { data, error, reload } = useLoad(async () => {
    const [group, members, balances, suggestions, settlements] = await Promise.all(['', '/members', '/balances', '/settlement-suggestions', '/settlements'].map(x => call(x)));
    return { group, members, suggestions, settlements, yourBalance: Number(balances[auth.userId] || 0) };
  }, [groupId, auth.accessToken]);

  if (!data) return <main className="page"><title>SplitSmart</title>{error ? <LoadError error={error} retry={reload}><HomeLink /></LoadError> : <Loading label="Loading the group" rows={4} />}</main>;
  const { group, members } = data;

  /** Runs a change, refreshes, then shows either the result or the server's reason. Returns whether it worked. */
  const change = async (action, message) => {
    try { const text = await action(); await reload(); notify(message || text); return true; } catch (e) { notify(e.message, 'error'); return false; }
  };
  const save = async (body, id) => {
    await call(id ? `/expenses/${id}` : '/expenses', id ? 'PUT' : 'POST', body);
    await reload(); notify(id ? 'Expense updated' : 'Expense added to the group'); navigate(base);
  };
  const pay = (s, amount) => change(async () => {
    const p = await call('/settlements', 'POST', { payerUserId: s.payerUserId, payeeUserId: s.payeeUserId, amount });
    return p.status === 'PENDING' ? `Payment recorded. ${p.payeeName} needs to confirm it.` : 'Payment recorded. Balances updated.';
  });
  const resolve = (p, how) => change(() => how === 'cancel' ? call(`/settlements/${p.id}`, 'DELETE') : call(`/settlements/${p.id}/${how}`, 'POST'), { confirm: 'Payment confirmed', decline: 'Payment removed', cancel: 'Payment cancelled' }[how]);
  const groupAction = async (what, member) => {
    if (what === 'leave') {
      try { await call('/leave', 'POST'); notify(`You left ${group.name}`); navigate('/'); } catch (e) { notify(e.message, 'error'); }
      return;
    }
    if (what === 'admin') return change(() => call('/admin', 'PUT', { userId: member.id }), `${member.name} is now the admin`);
    if (what === 'remove') return change(() => call(`/members/${member.id}`, 'DELETE'), `${member.name} was removed`);
    return change(() => call('/archive', 'PUT', { archived: what === 'archive' }), what === 'archive' ? 'Group archived' : 'Group restored');
  };

  const editor = { group, members, auth, back: base };
  return <Routes>
    <Route index element={<GroupPage key={groupId} group={group} data={data} auth={auth} call={call}
      removeExpense={x => change(() => call(`/expenses/${x.id}`, 'DELETE'), 'Expense deleted')}
      rename={name => change(() => call('', 'PUT', { name }), 'Group name updated')}
      invite={email => change(async () => (await call('/members', 'POST', { email })).status === 'ADDED' ? 'Member added to the group' : 'Invitation sent. Ask them to check their spam folder too.')}
      pay={pay} resolve={resolve} groupAction={groupAction} />} />
    <Route path="expenses/new" element={<ExpenseEditor {...editor} save={save} />} />
    <Route path="expenses/:expenseId" element={<EditExpense {...editor} call={call} save={save} />} />
    <Route path="*" element={<main className="page"><LoadError error={Error('There is no page at this address.')} retry={() => navigate(base)} /></main>} />
  </Routes>;
}

/** Loads the expense by its ID, so the link also works after a refresh. */
function EditExpense({ call, save, ...editor }) {
  const { expenseId } = useParams();
  const { data: expense, error, reload } = useLoad(() => call(`/expenses/${expenseId}`), [expenseId]);
  const locked = expense?.locked && Error('Someone in this expense has left the group, so it can’t be changed.');
  if (!expense || locked) return <main className="page narrow-page">{error || locked ? <LoadError error={error || locked} retry={reload}><Link className="action quiet" to={editor.back}>Back to {editor.group.name}</Link></LoadError> : <Loading label="Loading the expense" />}</main>;
  return <ExpenseEditor key={expense.id} {...editor} expense={expense} save={body => save(body, expense.id)} />;
}
