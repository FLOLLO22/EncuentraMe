import { useState } from 'react';
import { Link, useSearchParams } from 'react-router';
import { api } from '../api/client';
import useFetch from '../components/useFetch';
import PageHeader from '../components/PageHeader';
import Pagination from '../components/Pagination';
import PostCard from '../components/PostCard';
import { EmptyState, ErrorAlert, Loading } from '../components/Feedback';

const KEYS = ['q', 'type', 'categoryId', 'zoneId', 'status', 'from', 'to', 'page'];

export default function FeedPage() {
  const [params, setParams] = useSearchParams();
  const f = Object.fromEntries(KEYS.map((k) => [k, params.get(k) || '']));
  const [q, setQ] = useState(f.q);
  const categories = useFetch(() => api.get('/categories'), []);
  const zones = useFetch(() => api.get('/zones'), []);
  const { data, loading, error, reload } = useFetch(() => api.get('/posts', { ...f, size: 12 }), [params.toString()]);

  const setFilter = (changes) => {
    const next = { ...f, page: '', ...changes };
    setParams(Object.fromEntries(Object.entries(next).filter(([, v]) => v !== '' && v !== '0')));
  };
  const sel = (k) => (e) => setFilter({ [k]: e.target.value });

  return (
    <>
      <PageHeader title="Explorar" subtitle="Publicaciones recientes de tu comunidad">
        <Link to="/publicar" className="btn btn-primary"><i className="bi bi-plus-lg me-1" aria-hidden="true" />Publicar</Link>
      </PageHeader>
      <div className="card mb-3">
        <div className="card-body">
          <form className="row g-2" onSubmit={(e) => { e.preventDefault(); setFilter({ q: q.trim() }); }} aria-label="Filtros de búsqueda">
            <div className="col-12 col-lg-4">
              <label htmlFor="q" className="form-label small">Buscar</label>
              <div className="input-group">
                <input id="q" className="form-control" placeholder="Ej. llaves, cartera, sudadera" value={q} onChange={(e) => setQ(e.target.value)} />
                <button className="btn btn-outline-primary" type="submit" aria-label="Buscar"><i className="bi bi-search" aria-hidden="true" /></button>
              </div>
            </div>
            <div className="col-6 col-lg-2">
              <label htmlFor="type" className="form-label small">Tipo</label>
              <select id="type" className="form-select" value={f.type} onChange={sel('type')}>
                <option value="">Todos</option><option value="LOST">Perdidos</option><option value="FOUND">Encontrados</option>
              </select>
            </div>
            <div className="col-6 col-lg-2">
              <label htmlFor="status" className="form-label small">Estado</label>
              <select id="status" className="form-select" value={f.status} onChange={sel('status')}>
                <option value="">Abiertos</option><option value="PUBLISHED">Sin solicitudes</option><option value="IN_REVIEW">En revisión</option><option value="RESOLVED">Devueltos</option>
              </select>
            </div>
            <div className="col-6 col-lg-2">
              <label htmlFor="cat" className="form-label small">Categoría</label>
              <select id="cat" className="form-select" value={f.categoryId} onChange={sel('categoryId')}>
                <option value="">Todas</option>
                {(categories.data || []).map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
              </select>
            </div>
            <div className="col-6 col-lg-2">
              <label htmlFor="zone" className="form-label small">Zona</label>
              <select id="zone" className="form-select" value={f.zoneId} onChange={sel('zoneId')}>
                <option value="">Todas</option>
                {(zones.data || []).map((z) => <option key={z.id} value={z.id}>{z.name}</option>)}
              </select>
            </div>
            <div className="col-6 col-lg-2">
              <label htmlFor="from" className="form-label small">Desde (fecha del suceso)</label>
              <input id="from" type="date" className="form-control" value={f.from} max={f.to || undefined} onChange={sel('from')} />
            </div>
            <div className="col-6 col-lg-2">
              <label htmlFor="to" className="form-label small">Hasta</label>
              <input id="to" type="date" className="form-control" value={f.to} min={f.from || undefined} onChange={sel('to')} />
            </div>
            {params.toString() && (
              <div className="col-12 col-lg-2 d-flex align-items-end">
                <button type="button" className="btn btn-link" onClick={() => { setQ(''); setParams({}); }}>Limpiar filtros</button>
              </div>
            )}
          </form>
        </div>
      </div>
      <ErrorAlert error={error} onRetry={reload} />
      {loading && <Loading />}
      {!loading && data?.items.length === 0 && (
        <EmptyState icon="search" title="No encontramos publicaciones">Prueba con otros filtros o <Link to="/publicar">publica un objeto</Link>.</EmptyState>
      )}
      {!loading && data?.items.length > 0 && (
        <div className="row row-cols-1 row-cols-sm-2 row-cols-lg-3 row-cols-xl-4 g-3 mb-3">
          {data.items.map((p) => <div className="col" key={p.id}><PostCard post={p} /></div>)}
        </div>
      )}
      {data && <Pagination page={data.page} totalPages={data.totalPages} totalItems={data.totalItems} onChange={(page) => setFilter({ page: String(page) })} />}
    </>
  );
}
