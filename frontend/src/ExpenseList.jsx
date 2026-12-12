import React, { useEffect, useState } from 'react';
import { ChevronDown, Plus, SlidersHorizontal } from 'lucide-react';
import { Link, useSearchParams } from 'react-router';
import { Empty, LoadError, Loading, useLoad } from './loading.jsx';
import { CATEGORIES, ConfirmButton, day, money } from './shared.jsx';

const FILTERS = ['category', 'paidBy', 'from', 'to'];

function ExpenseRow({ x, auth, readOnly, remove }) {
  const [open, setOpen] = useState(false), [Icon, category] = CATEGORIES[x.category] || CATEGORIES.OTHER;
  const mine = x.splits.find(s => s.userId === auth.userId);
  return <article className="expense-item">
    <button className="expense-summary" aria-expanded={open} onClick={() => setOpen(!open)}>
      <span className="expense-mark" aria-hidden="true"><Icon size={19} /></span>
      <span className="expense-text"><b>{x.description}</b><small>{x.paidByUserId === auth.userId ? 'You' : x.paidByName} paid · {day(x.expenseDate)}</small><small>{mine ? `Your share ${money(mine.owedAmount)}` : 'Not split with you'}</small></span>
      <strong className="money">{money(x.totalAmount)}</strong><ChevronDown size={16} />
    </button>
    {open && <div className="expense-detail">
      <p><b>{category}</b>{x.notes && <> · <span className="notes">{x.notes}</span></>}</p>
      <ul className="breakdown">{x.splits.map(s => <li key={s.userId}><span>{s.userId === auth.userId ? 'You' : s.name}</span><span className="money">{money(s.owedAmount)}</span></li>)}</ul>
      {x.locked ? <small>Someone in this expense has left the group, so it can’t be changed.</small>
        : !readOnly && <div className="actions"><Link className="action quiet" to={`expenses/${x.id}`}>Edit</Link><ConfirmButton question={`Delete “${x.description}”?`} yes="Delete" onConfirm={() => remove(x)}>Delete</ConfirmButton></div>}
    </div>}
  </article>;
}

/** Filters live in the address, so a refresh or a shared link keeps them. `version` changes whenever the group was refreshed. */
export default function ExpenseList({ auth, members, readOnly, version, call, remove }) {
  const [params, setParams] = useSearchParams(), key = params.toString();
  const [text, setText] = useState(params.get('q') || ''), [showFilters, setShowFilters] = useState(FILTERS.some(f => params.has(f)));
  const [more, setMore] = useState({ key, pages: 1 }), pages = more.key === key ? more.pages : 1;
  const set = (name, value) => setParams(old => { const next = new URLSearchParams(old); if (value) next.set(name, value); else next.delete(name); return next; }, { replace: true });
  useEffect(() => {
    if (text.trim() === (params.get('q') || '')) return;
    const t = setTimeout(() => set('q', text.trim()), 300);
    return () => clearTimeout(t);
  }, [text]);
  const { data, error, loading, reload } = useLoad(async () => {
    const results = await Promise.all(Array.from({ length: pages }, (_, page) => call(`/expenses?${new URLSearchParams([...params, ['page', page]])}`)));
    // Someone else adding an expense can push one onto the next page as well.
    const items = [...new Map(results.flatMap(r => r.items).map(x => [x.id, x])).values()];
    return { items, total: results.at(-1).total, hasMore: results.at(-1).hasMore };
  }, [key, pages, version]);
  const filtered = [...params.keys()].length > 0, clear = () => { setText(''); setParams({}, { replace: true }); };
  const empty = data && !filtered && data.total === 0;
  return <section className="card activity" aria-busy={loading}>
    <div className="section-heading"><h2>Expenses</h2>{data && <span>{data.total} {filtered ? 'found' : 'total'}</span>}</div>
    {!empty && <div className="filters" role="search">
      <div className="filter-top"><input type="search" value={text} onChange={e => setText(e.target.value)} placeholder="Search expenses" aria-label="Search expenses" /><button type="button" className="action quiet" aria-expanded={showFilters} onClick={() => setShowFilters(!showFilters)}><SlidersHorizontal size={17} />Filters</button></div>
      {showFilters && <div className="filter-grid">
        <label>Category<select value={params.get('category') || ''} onChange={e => set('category', e.target.value)}><option value="">All</option>{Object.entries(CATEGORIES).map(([k, [, name]]) => <option value={k} key={k}>{name}</option>)}</select></label>
        <label>Paid by<select value={params.get('paidBy') || ''} onChange={e => set('paidBy', e.target.value)}><option value="">Anyone</option>{members.map(m => <option value={m.id} key={m.id}>{m.id === auth.userId ? 'You' : m.name}</option>)}</select></label>
        <label>From<input type="date" value={params.get('from') || ''} max={params.get('to') || undefined} onChange={e => set('from', e.target.value)} /></label>
        <label>To<input type="date" value={params.get('to') || ''} min={params.get('from') || undefined} onChange={e => set('to', e.target.value)} /></label>
      </div>}
      {filtered && <button type="button" className="link" onClick={clear}>Clear search and filters</button>}
    </div>}
    {error ? <LoadError error={error} retry={reload} /> : !data ? <Loading label="Loading expenses" /> : data.items.length ? data.items.map(x => <ExpenseRow key={x.id} x={x} auth={auth} readOnly={readOnly} remove={remove} />)
      : filtered ? <Empty title="Nothing matches"><p>Try a shorter search or fewer filters.</p></Empty>
        : <Empty title="No expenses yet"><p>{readOnly ? 'This group was archived before anything was added.' : 'Add the first one and SplitSmart will work out who owes what.'}</p>{!readOnly && <Link className="action" to="expenses/new"><Plus size={18} />Add an expense</Link>}</Empty>}
    {data?.hasMore && !error && <button className="action quiet load-more" disabled={loading} onClick={() => setMore({ key, pages: pages + 1 })}>{loading ? 'Loading…' : 'Show more'}</button>}
  </section>;
}
