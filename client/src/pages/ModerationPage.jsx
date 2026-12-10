import { useState } from 'react';
import { Link } from 'react-router';
import { api } from '../api/client';
import useFetch from '../components/useFetch';
import PageHeader from '../components/PageHeader';
import Pagination from '../components/Pagination';
import { PostStatusBadge, TypeBadge } from '../components/Badges';
import { EmptyState, ErrorAlert, Loading } from '../components/Feedback';
import { useToast } from '../components/Toasts';
import { formatDateTime, REPORT_REASONS } from '../utils/format';

function Reports() {
  const notify = useToast();
  const [status, setStatus] = useState('OPEN');
  const [page, setPage] = useState(0);
  const { data, loading, error, reload } = useFetch(() => api.get('/moderation/reports', { status, page, size: 20 }), [status, page]);
  const dismiss = async (id) => {
    try {
      await api.post(`/moderation/reports/${id}/dismiss`);
      notify('Reporte descartado');
      reload();
    } catch (e) {
      notify(e.message, 'danger');
    }
  };
  return (
    <>
      <div className="mb-2" style={{ maxWidth: 240 }}>
        <label htmlFor="rstatus" className="form-label small">Estado</label>
        <select id="rstatus" className="form-select" value={status} onChange={(e) => { setStatus(e.target.value); setPage(0); }}>
          <option value="OPEN">Abiertos</option><option value="ACTIONED">Atendidos</option><option value="DISMISSED">Descartados</option>
        </select>
      </div>
      <ErrorAlert error={error} onRetry={reload} />
      {loading && <Loading />}
      {!loading && data?.items.length === 0 && <EmptyState icon="flag" title="No hay reportes en este estado" />}
      {!loading && data?.items.length > 0 && (
        <div className="table-responsive">
          <table className="table table-sm align-middle">
            <thead><tr><th>Publicación</th><th>Motivo</th><th className="d-none d-md-table-cell">Reportó</th><th className="d-none d-md-table-cell">Fecha</th><th /></tr></thead>
            <tbody>
              {data.items.map((r) => (
                <tr key={r.id}>
                  <td><Link to={`/publicaciones/${r.postId}`}>{r.postTitle}</Link> <PostStatusBadge status={r.postStatus} />{r.postHidden && <span className="badge text-bg-warning ms-1">Oculta</span>}<div className="small text-secondary">Autor: {r.postAuthor}</div></td>
                  <td>{REPORT_REASONS[r.reason]}{r.details && <div className="small text-secondary">{r.details}</div>}</td>
                  <td className="d-none d-md-table-cell">{r.reporterName}</td>
                  <td className="d-none d-md-table-cell small">{formatDateTime(r.createdAt)}</td>
                  <td className="text-end">{r.status === 'OPEN' && <button type="button" className="btn btn-sm btn-outline-secondary" onClick={() => dismiss(r.id)}>Descartar</button>}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {data && <Pagination page={data.page} totalPages={data.totalPages} totalItems={data.totalItems} onChange={setPage} />}
    </>
  );
}

function Hidden() {
  const [page, setPage] = useState(0);
  const { data, loading, error, reload } = useFetch(() => api.get('/moderation/hidden-posts', { page, size: 20 }), [page]);
  return (
    <>
      <ErrorAlert error={error} onRetry={reload} />
      {loading && <Loading />}
      {!loading && data?.items.length === 0 && <EmptyState icon="eye" title="No hay publicaciones ocultas" />}
      <ul className="list-group list-group-flush">
        {data?.items.map((p) => (
          <li key={p.id} className="list-group-item d-flex justify-content-between align-items-center px-0">
            <span><Link to={`/publicaciones/${p.id}`}>{p.title}</Link> <span className="small text-secondary">· {p.authorName}</span></span>
            <TypeBadge type={p.type} />
          </li>
        ))}
      </ul>
      {data && <Pagination page={data.page} totalPages={data.totalPages} totalItems={data.totalItems} onChange={setPage} />}
    </>
  );
}

function Log() {
  const [page, setPage] = useState(0);
  const { data, loading, error, reload } = useFetch(() => api.get('/moderation/actions', { page, size: 25 }), [page]);
  return (
    <>
      <ErrorAlert error={error} onRetry={reload} />
      {loading && <Loading />}
      {!loading && data?.items.length === 0 && <EmptyState icon="journal" title="Sin acciones registradas" />}
      {!loading && data?.items.length > 0 && (
        <div className="table-responsive">
          <table className="table table-sm">
            <thead><tr><th>Fecha</th><th>Quién</th><th>Acción</th><th>Objetivo</th><th className="d-none d-md-table-cell">Motivo</th></tr></thead>
            <tbody>
              {data.items.map((a) => (
                <tr key={a.id}>
                  <td className="small text-nowrap">{formatDateTime(a.createdAt)}</td><td>{a.actorName}</td><td><code>{a.action}</code></td>
                  <td>{a.targetType === 'POST' ? <Link to={`/publicaciones/${a.targetId}`}>Publicación #{a.targetId}</Link> : `${a.targetType} #${a.targetId}`}</td>
                  <td className="d-none d-md-table-cell small">{a.reason || '—'}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {data && <Pagination page={data.page} totalPages={data.totalPages} totalItems={data.totalItems} onChange={setPage} />}
    </>
  );
}

const TABS = { reports: ['Reportes', Reports], hidden: ['Ocultas', Hidden], log: ['Bitácora', Log] };

export default function ModerationPage() {
  const [tab, setTab] = useState('reports');
  const Current = TABS[tab][1];
  return (
    <>
      <PageHeader title="Moderación" subtitle="Reportes de la comunidad y registro de acciones" />
      <ul className="nav nav-tabs mb-3" role="tablist">
        {Object.entries(TABS).map(([k, [label]]) => (
          <li className="nav-item" key={k} role="presentation">
            <button type="button" role="tab" aria-selected={tab === k} className={`nav-link ${tab === k ? 'active' : ''}`} onClick={() => setTab(k)}>{label}</button>
          </li>
        ))}
      </ul>
      <div className="card"><div className="card-body"><Current /></div></div>
    </>
  );
}
