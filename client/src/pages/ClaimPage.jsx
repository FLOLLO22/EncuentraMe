import { useState } from 'react';
import { Link, useParams } from 'react-router';
import { api } from '../api/client';
import useFetch from '../components/useFetch';
import PageHeader from '../components/PageHeader';
import Modal from '../components/Modal';
import Field from '../components/Field';
import { ClaimStatusBadge, PostStatusBadge, TypeBadge } from '../components/Badges';
import { ErrorAlert, Loading } from '../components/Feedback';
import { useToast } from '../components/Toasts';
import { formatDateTime } from '../utils/format';
import { containsContactData } from '../utils/validation';

const ACTIONS = {
  accept: { label: 'Aceptar solicitud', variant: 'success', help: 'Confirmas que las respuestas coinciden. Podrán coordinar la entrega por mensajes.' },
  reject: { label: 'Rechazar', variant: 'outline-danger', help: 'La persona será notificada de que no se aceptó su solicitud.' },
  complete: { label: 'Confirmar entrega', variant: 'primary', help: 'Marca el objeto como devuelto. La publicación quedará resuelta.' },
  cancel: { label: 'Cancelar aceptación', variant: 'outline-secondary', help: 'Úsalo si la entrega no se concretó; la publicación vuelve a recibir solicitudes.' },
  withdraw: { label: 'Retirar mi solicitud', variant: 'outline-danger', help: 'Tu solicitud dejará de estar activa.' },
};

const ROLE_NAMES = { CLAIMANT: 'Solicitante', AUTHOR: 'Autor', MODERATOR: 'Moderación' };

function Chat({ claim }) {
  const { data, loading, error, reload } = useFetch(() => api.get(`/claims/${claim.id}/messages`), [claim.id]);
  const [body, setBody] = useState('');
  const [busy, setBusy] = useState(false);
  const [sendError, setSendError] = useState(null);

  const send = async (e) => {
    e.preventDefault();
    if (!body.trim()) return;
    setBusy(true);
    setSendError(null);
    try {
      await api.post(`/claims/${claim.id}/messages`, { body: body.trim() });
      setBody('');
      reload();
    } catch (err) {
      setSendError(err);
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="card mt-3">
      <div className="card-body">
        <div className="d-flex justify-content-between align-items-center">
          <h2 className="h6 mb-0">Mensajes privados</h2>
          <button type="button" className="btn btn-sm btn-link" onClick={reload} aria-label="Actualizar mensajes"><i className="bi bi-arrow-clockwise" aria-hidden="true" /></button>
        </div>
        <p className="small text-secondary">Solo los ven las personas involucradas y la moderación. Para la entrega, acuerden un lugar público de la comunidad.</p>
        <ErrorAlert error={error} />
        {loading && !data && <Loading />}
        <div className="chat d-flex flex-column gap-2 mb-2" aria-live="polite">
          {data?.length === 0 && <p className="small text-secondary text-center my-3">Aún no hay mensajes.</p>}
          {data?.map((m) => (
            <div key={m.id} className={`bubble ${m.mine ? 'mine' : 'theirs'}`}>
              <div className="small fw-semibold">{m.mine ? 'Tú' : `${m.senderName} · ${ROLE_NAMES[m.senderRole]}`}</div>
              <div>{m.body}</div>
              <div className="small opacity-75 text-end">{formatDateTime(m.createdAt)}</div>
            </div>
          ))}
        </div>
        {claim.canMessage ? (
          <form onSubmit={send}>
            <ErrorAlert error={sendError} />
            {containsContactData(body) && <div className="alert alert-warning small py-1">Piénsalo antes de compartir tu teléfono o correo; puedes coordinar todo aquí.</div>}
            <div className="input-group">
              <label className="visually-hidden" htmlFor="msg">Mensaje</label>
              <textarea id="msg" className="form-control" rows={2} value={body} onChange={(e) => setBody(e.target.value)} maxLength={1000} placeholder="Escribe un mensaje…" />
              <button type="submit" className="btn btn-primary" disabled={busy || !body.trim()}>Enviar</button>
            </div>
          </form>
        ) : <p className="small text-secondary mb-0">La conversación está cerrada.</p>}
      </div>
    </div>
  );
}

export default function ClaimPage() {
  const { id } = useParams();
  const notify = useToast();
  const { data: claim, loading, error, reload, setData } = useFetch(() => api.get(`/claims/${id}`), [id]);
  const [action, setAction] = useState(null);
  const [note, setNote] = useState('');
  const [busy, setBusy] = useState(false);

  if (loading && !claim) return <Loading />;
  if (error) return <ErrorAlert error={error} onRetry={error.status === 404 ? undefined : reload} />;
  if (!claim) return null;

  const run = async () => {
    setBusy(true);
    try {
      const body = action === 'withdraw' ? undefined : { note: note.trim() || null };
      setData(await api.post(`/claims/${claim.id}/${action}`, body));
      notify('Solicitud actualizada');
      setAction(null);
      setNote('');
    } catch (e) {
      notify(e.message, 'danger');
    } finally {
      setBusy(false);
    }
  };

  const available = [];
  if (claim.canDecide && claim.status === 'PENDING') available.push('accept', 'reject');
  if (claim.canDecide && claim.status === 'ACCEPTED') available.push('complete', 'cancel');
  if (claim.canWithdraw) available.push('withdraw');

  return (
    <>
      <PageHeader title="Solicitud de recuperación" subtitle={`Enviada ${formatDateTime(claim.createdAt)}`}>
        <Link to={`/publicaciones/${claim.postId}`} className="btn btn-outline-secondary">Ver publicación</Link>
      </PageHeader>
      <div className="row g-3">
        <div className="col-lg-7">
          <div className="card">
            <div className="card-body">
              <div className="d-flex flex-wrap gap-1 mb-2"><TypeBadge type={claim.postType} /><PostStatusBadge status={claim.postStatus} /><ClaimStatusBadge status={claim.status} /></div>
              <h2 className="h5">{claim.postTitle}</h2>
              <p className="small text-secondary mb-2">Solicitante: {claim.claimantName} · Autor del anuncio: {claim.authorName}</p>
              <h3 className="h6 mt-3">Declaración</h3>
              <p style={{ whiteSpace: 'pre-wrap' }}>{claim.statement}</p>
              {claim.answers.length > 0 && (
                <>
                  <h3 className="h6">Respuestas de verificación</h3>
                  <dl className="mb-0">
                    {claim.answers.map((a, i) => <div key={i} className="mb-2"><dt className="small">{a.question}</dt><dd className="mb-0">{a.answer}</dd></div>)}
                  </dl>
                </>
              )}
              {claim.decisionNote && <div className="alert alert-light mt-3 mb-0 small"><strong>Nota:</strong> {claim.decisionNote}</div>}
            </div>
          </div>
          <Chat claim={claim} />
        </div>
        <div className="col-lg-5">
          {claim.postPrivateDetails && (
            <div className="card border-start border-4 border-warning mb-3">
              <div className="card-body">
                <h2 className="h6"><i className="bi bi-lock me-1" aria-hidden="true" />Detalles privados del anuncio</h2>
                <p className="small mb-1" style={{ whiteSpace: 'pre-wrap' }}>{claim.postPrivateDetails}</p>
                <p className="small text-secondary mb-0">Compáralos con la declaración. El solicitante no los ve.</p>
              </div>
            </div>
          )}
          <div className="card">
            <div className="card-body">
              <h2 className="h6">Acciones</h2>
              {available.length === 0 && <p className="small text-secondary mb-0">No hay acciones disponibles en este estado.</p>}
              <div className="d-grid gap-2">
                {available.map((a) => <button key={a} type="button" className={`btn btn-${ACTIONS[a].variant}`} onClick={() => setAction(a)}>{ACTIONS[a].label}</button>)}
              </div>
            </div>
          </div>
        </div>
      </div>
      {action && (
        <Modal title={ACTIONS[action].label} onClose={() => setAction(null)} footer={(
          <>
            <button type="button" className="btn btn-outline-secondary" onClick={() => setAction(null)} disabled={busy}>Volver</button>
            <button type="button" className="btn btn-primary" onClick={run} disabled={busy}>Confirmar</button>
          </>
        )}>
          <p>{ACTIONS[action].help}</p>
          {action !== 'withdraw' && (
            <Field id="note" label="Nota (opcional, la verá el solicitante)">
              <textarea id="note" rows={2} className="form-control" value={note} onChange={(e) => setNote(e.target.value)} maxLength={500} />
            </Field>
          )}
        </Modal>
      )}
    </>
  );
}
