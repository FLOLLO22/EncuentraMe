import { useCallback, useEffect, useRef, useState } from 'react';

/**
 * Carga datos asíncronos con estados de carga/error.
 * `deps` define cuándo recargar; `reload()` fuerza una nueva carga.
 */
export default function useFetch(loader, deps) {
  const [state, setState] = useState({ data: null, loading: true, error: null });
  const [version, setVersion] = useState(0);
  const loaderRef = useRef(loader);
  const key = JSON.stringify(deps);
  const [prevKey, setPrevKey] = useState(key);

  // Patrón recomendado por React para reaccionar a cambios de props durante el render.
  if (prevKey !== key) {
    setPrevKey(key);
    setState((s) => ({ ...s, loading: true, error: null }));
  }

  useEffect(() => {
    loaderRef.current = loader;
  });

  useEffect(() => {
    let cancelled = false;
    loaderRef.current()
      .then((data) => !cancelled && setState({ data, loading: false, error: null }))
      .catch((error) => !cancelled && setState((s) => ({ ...s, loading: false, error })));
    return () => {
      cancelled = true;
    };
  }, [key, version]);

  const reload = useCallback(() => {
    setState((s) => ({ ...s, loading: true, error: null }));
    setVersion((v) => v + 1);
  }, []);

  const setData = useCallback((data) => setState((s) => ({ ...s, data })), []);

  return { ...state, reload, setData };
}
