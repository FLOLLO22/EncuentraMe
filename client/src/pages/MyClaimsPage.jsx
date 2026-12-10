import { useState } from 'react';
import { Link } from 'react-router';
import { api } from '../api/client';
import useFetch from '../components/useFetch';
import PageHeader from '../components/PageHeader';
import Pagination from '../components/Pagination';
import { ClaimStatusBadge, TypeBadge } from '../components/Badges';
import { EmptyState, ErrorAlert, Loading } from '../components/Feedback';
import { formatDateTime } from '../utils/format';

export default function MyClaimsPage() {
  const [page, setPage] = useState(0);
  const { data, loading, error, reload } = useFetch(() => api.get('/claims/mine', { page, size: 20 }), [page]);
  return (
    <>
      <PageHeader title="Mis solicitudes" subtitle="Solicitudes de recuperación que has enviado" />
      <ErrorAlert error={error} onRetry={reload} />
      <div className="card"><div className="card-body">
        {loading && <Loading />}
        {!loading && data?.items.length === 0 && <EmptyState icon="chat-square-text" title="No has enviado solicitudes" />}
        {!loading && data?.items.length > 0 && (
          <ul className="list-group list-group-flush">
            {data.items.map((c) => (
              <li key={c.id} className="list-group-item d-flex flex-wrap justify-content-between align-items-center gap-2 px-0">
                <div><Link to={`/solicitudes/${c.id}`} className="fw-semibold">{c.postTitle}</Link><div className="small text-secondary">{formatDateTime(c.createdAt)}</div></div>
                <div className="d-flex gap-1"><TypeBadge type={c.postType} /><ClaimStatusBadge status={c.status} /></div>
              </li>
            ))}
          </ul>
        )}
        {data && <Pagination page={data.page} totalPages={data.totalPages} totalItems={data.totalItems} onChange={setPage} />}
      </div></div>
    </>
  );
}
