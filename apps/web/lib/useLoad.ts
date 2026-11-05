'use client';

import { useCallback, useEffect, useState } from 'react';

export type LoadState<T> =
  | { kind: 'loading' }
  | { kind: 'error'; message: string }
  | { kind: 'ready'; data: T };

/** Loads data for a screen and exposes loading / error / ready states plus reload(). */
export function useLoad<T>(load: () => Promise<T>, deps: unknown[]): [LoadState<T>, () => void] {
  const [state, setState] = useState<LoadState<T>>({ kind: 'loading' });
  const [tick, setTick] = useState(0);
  // eslint-disable-next-line react-hooks/exhaustive-deps
  const run = useCallback(load, deps);

  useEffect(() => {
    let cancelled = false;
    setState({ kind: 'loading' });
    run()
      .then((data) => !cancelled && setState({ kind: 'ready', data }))
      .catch(
        (e: unknown) =>
          !cancelled &&
          setState({ kind: 'error', message: e instanceof Error ? e.message : 'Failed to load' }),
      );
    return () => {
      cancelled = true;
    };
  }, [run, tick]);

  return [state, () => setTick((t) => t + 1)];
}
