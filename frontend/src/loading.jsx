import React, { useCallback, useEffect, useRef, useState } from 'react';

/**
 * Loads data for a page. Keeps showing the old data while refreshing, and ignores answers that arrive after the page moved on.
 * `reload` resolves once the new data is in.
 */
export function useLoad(load, deps) {
  const [state, setState] = useState({ loading: true }), latest = useRef(0);
  const run = useCallback(async () => {
    const id = ++latest.current;
    setState(old => ({ data: old.data, loading: true }));
    try {
      const data = await load();
      if (id === latest.current) setState({ data, loading: false });
    } catch (error) {
      if (id === latest.current) setState(old => ({ data: old.data, error, loading: false }));
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, deps);
  useEffect(() => { run(); return () => { latest.current++; }; }, [run]);
  return { ...state, reload: run };
}

export const Loading = ({ label = 'Loading…', rows = 3 }) => <div className="loading" role="status" aria-label={label}>{Array.from({ length: rows }, (_, i) => <span className="skeleton" key={i} />)}</div>;

export function LoadError({ error, retry, children }) {
  return <div className="empty" role="alert"><h2>{navigator.onLine ? 'That didn’t load' : 'You’re offline'}</h2><p>{navigator.onLine ? error.message : 'Connect to the internet to see the latest balances.'}</p><div className="actions"><button className="action" onClick={retry}>Try again</button>{children}</div></div>;
}

export const Empty = ({ title, children }) => <div className="empty"><h2>{title}</h2>{children}</div>;
