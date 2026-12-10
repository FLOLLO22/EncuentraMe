import { useState } from 'react';
import { Link } from 'react-router';
import { api } from '../api/client';
import useFetch from '../components/useFetch';
import PageHeader from '../components/PageHeader';
import Pagination from '../components/Pagination';
import { PostStatusBadge, TypeBadge } from '../components/Badges';
import { EmptyState, ErrorAlert, Loading } from '../components/Feedback';
import { formatDate } from '../utils/format';

export default function MyPostsPage() {
  const [page, setPage] = useState(0);
  const { data, loading, error, reload } = useFetch(() => api.get('/posts/mine', { page, size: 20 }), [page]);
  return (
    <>
      <PageHeader title="Mis publicaciones"><Link to="/publicar" className="btn btn-primary">Publicar</Link></PageHeader>
      <ErrorAlert error={error} onRetry={reload} />
      <div className="card"><div className="card-body">
        {loading && <Loading />}
        {!loading && data?.items.length === 0 && <EmptyState icon="card-list" title="Aún no has publicado nada" />}
        {!loading && data?.items.length > 0 && (
          <ul className="list-group list-group-flush">
            {data.items.map((p) => (
              <li key={p.id} className="list-group-item d-flex flex-wrap justify-content-between align-items-center gap-2 px-0">
                <div><Link to={`/publicaciones/${p.id}`} className="fw-semibold">{p.title}</Link><div className="small text-secondary">{p.zone.name} · {formatDate(p.incidentDate)}</div></div>
                <div className="d-flex gap-1"><TypeBadge type={p.type} /><PostStatusBadge status={p.status} /></div>
              </li>
            ))}
          </ul>
        )}
        {data && <Pagination page={data.page} totalPages={data.totalPages} totalItems={data.totalItems} onChange={setPage} />}
      </div></div>
    </>
  );
}
