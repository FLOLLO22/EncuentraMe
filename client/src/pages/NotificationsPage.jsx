import { useState } from 'react';
import { useNavigate } from 'react-router';
import { api } from '../api/client';
import useFetch from '../components/useFetch';
import PageHeader from '../components/PageHeader';
import Pagination from '../components/Pagination';
import { EmptyState, ErrorAlert, Loading } from '../components/Feedback';
import { formatDateTime } from '../utils/format';

export default function NotificationsPage() {
  const navigate = useNavigate();
  const [page, setPage] = useState(0);
  const { data, loading, error, reload } = useFetch(() => api.get('/notifications', { page, size: 20 }), [page]);

  const open = async (n) => {
    if (!n.read) await api.post(`/notifications/${n.id}/read`).catch(() => {});
    if (n.link) navigate(n.link);
    else reload();
  };

  return (
    <>
      <PageHeader title="Notificaciones">
        <button type="button" className="btn btn-outline-primary" onClick={async () => { await api.post('/notifications/read-all'); reload(); }}>Marcar todas como leídas</button>
      </PageHeader>
      <ErrorAlert error={error} onRetry={reload} />
      <div className="card"><div className="card-body">
        {loading && <Loading />}
        {!loading && data?.items.length === 0 && <EmptyState icon="bell" title="No tienes notificaciones" />}
        {!loading && data?.items.length > 0 && (
          <div className="list-group list-group-flush">
            {data.items.map((n) => (
              <button key={n.id} type="button" onClick={() => open(n)} className={`list-group-item list-group-item-action ${n.read ? '' : 'notif-unread fw-semibold'}`}>
                <div>{n.message}</div>
                <div className="small text-secondary fw-normal">{formatDateTime(n.createdAt)}{!n.read && ' · nueva'}</div>
              </button>
            ))}
          </div>
        )}
        {data && <Pagination page={data.page} totalPages={data.totalPages} totalItems={data.totalItems} onChange={setPage} />}
      </div></div>
    </>
  );
}
