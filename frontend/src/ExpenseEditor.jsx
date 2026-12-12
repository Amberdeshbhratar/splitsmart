import React, { useState } from 'react';
import { ArrowLeft, Check } from 'lucide-react';
import { Link } from 'react-router';
import { CATEGORIES, money } from './shared.jsx';
import { previewSplit } from './split.js';

const SPLITS = {
  EQUAL: ['Equally', 'The total is divided evenly between the selected people.'],
  SHARES: ['By shares', 'Give each person shares; more shares means a larger portion.', 'Shares'],
  EXACT: ['Exact amounts', 'Enter what each selected person owes. The amounts must total the bill.', 'Amount owed'],
  ADJUSTMENT: ['By adjustment', 'Add or subtract an amount for someone; the rest is divided evenly.', 'Adjustment'],
};
// en-CA gives the YYYY-MM-DD format date inputs need, in the user's own time zone.
const today = () => new Date().toLocaleDateString('en-CA');

export default function ExpenseEditor({ group, members, auth, expense, back, save }) {
  const [f, setF] = useState({ description: expense?.description || '', amount: expense?.totalAmount || '', payer: String(expense?.paidByUserId || auth.userId), date: expense?.expenseDate || today(), category: expense?.category || 'OTHER', notes: expense?.notes || '' });
  const [picked, setPicked] = useState(() => expense ? expense.splits.map(p => members.find(m => m.id === p.userId)).filter(Boolean) : members.filter(m => m.id === auth.userId));
  const [type, setType] = useState(expense?.splitType || 'EQUAL');
  const [values, setValues] = useState(() => Object.fromEntries((expense?.splits || []).filter(p => p.allocation != null).map(p => [p.email, p.allocation])));
  const [e, setE] = useState(''), [busy, setBusy] = useState(false);
  const set = key => x => setF({ ...f, [key]: x.target.value });
  const nameOf = m => m.id === auth.userId ? 'You' : m.name;
  const isPicked = m => picked.some(x => x.id === m.id);
  const toggle = m => setPicked(p => isPicked(m) ? p.filter(x => x.id !== m.id) : [...p, m]);
  const preview = previewSplit(type, f.amount, picked.map(m => values[m.email]));
  const submit = async x => {
    x.preventDefault(); setBusy(true); setE('');
    try {
      await save({
        description: f.description, totalAmount: Number(f.amount), paidByUserId: Number(f.payer), expenseDate: f.date, category: f.category, notes: f.notes,
        participantEmails: picked.map(m => m.email), splitType: type, allocations: Object.fromEntries(picked.map(m => [m.email, Number(values[m.email] || 0)])),
      });
    } catch (y) { setE(y.message); setBusy(false); }
  };
  return <main className="page narrow-page">
    <title>{`${expense ? 'Edit expense' : 'Add expense'} · ${group.name}`}</title>
    <Link className="back" to={back}><ArrowLeft size={17} />{group.name}</Link>
    <section className="expense-page-card">
      <h1>{expense ? 'Edit expense' : 'Add an expense'}</h1>
      <form className="expense-form" onSubmit={submit}>
        <label>Description<input required maxLength="255" value={f.description} onChange={set('description')} placeholder="e.g. Dinner at Toit" /></label>
        <div className="form-row">
          <label>Amount<input required min="0.01" step="0.01" type="number" inputMode="decimal" placeholder="₹0.00" value={f.amount} onChange={set('amount')} /></label>
          <label>Paid by<select value={f.payer} onChange={set('payer')}>{members.map(m => <option value={m.id} key={m.id}>{nameOf(m)}</option>)}</select></label>
        </div>
        <div className="form-row">
          <label>Date<input required type="date" max={today()} value={f.date} onChange={set('date')} /></label>
          <label>Category<select value={f.category} onChange={set('category')}>{Object.entries(CATEGORIES).map(([key, [, name]]) => <option value={key} key={key}>{name}</option>)}</select></label>
        </div>
        <fieldset className="member-picker"><legend>Split with</legend>{members.map(m => <button type="button" aria-pressed={isPicked(m)} className={isPicked(m) ? 'member-choice selected' : 'member-choice'} key={m.id} onClick={() => toggle(m)}>{isPicked(m) && <Check size={16} />}{nameOf(m)}</button>)}</fieldset>
        <div className="split-tabs">{Object.entries(SPLITS).map(([key, [name]]) => <button className={type === key ? 'chosen' : ''} aria-pressed={type === key} type="button" key={key} onClick={() => setType(key)}>{name}</button>)}</div>
        <p className="split-help">{SPLITS[type][1]}</p>
        {type !== 'EQUAL' && <div className="allocation-list">{picked.map(m => <label key={m.id}>{nameOf(m)}<input required type="number" inputMode={type === 'ADJUSTMENT' ? undefined : 'decimal'} step="0.01" min={type === 'ADJUSTMENT' ? undefined : '0'} value={values[m.email] ?? ''} onChange={x => setValues({ ...values, [m.email]: x.target.value })} placeholder={SPLITS[type][2]} /></label>)}</div>}
        <div className="split-preview" aria-live="polite"><b>Who owes what</b>
          {preview.problem ? <p className={preview.off ? 'off' : ''}>{preview.off ? `${money(preview.off)} ${preview.problem}` : preview.problem}</p>
            : <ul className="breakdown">{picked.map((m, i) => <li key={m.id}><span>{nameOf(m)}</span><span className="money">{money(preview.amounts[i])}</span></li>)}</ul>}
        </div>
        <label>Notes<textarea rows="3" maxLength="1000" value={f.notes} onChange={set('notes')} placeholder="Optional" /></label>
        {e && <p className="error" role="alert">{e}</p>}
        <button disabled={busy || !!preview.problem}>{busy ? 'Saving…' : 'Save expense'}</button>
      </form>
    </section>
  </main>;
}
