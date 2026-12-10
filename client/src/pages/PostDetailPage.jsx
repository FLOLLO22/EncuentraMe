import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router';
import { api } from '../api/client';
import useFetch from '../components/useFetch';
import AuthImage from '../components/AuthImage';
import Modal, { ConfirmDialog } from '../components/Modal';
import Field, { inputClass } from '../components/Field';
import { ClaimStatusBadge, PostStatusBadge, TypeBadge } from '../components/Badges';
import { EmptyState, ErrorAlert, Loading } from '../components/Feedback';
import { useToast } from '../components/Toasts';
import { formatDate, formatDateTime, REPORT_REASONS } from '../utils/format';

function ClaimModal({ post, onClose, onDone }) {
  const notify = useToast();
  const [statement, setStatement] = useState('');
  const [answers, setAnswers] = useState(Object.fromEntries(post.questions.map((q) => [q.id, ''])));
  const [errors, setErrors] = useState({});
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);
  const isFound = post.type === 'FOUND';

  const submit = async (e) => {
    e.preventDefault();
    const v = {};
    if (statement.trim().length < 15) v.statement = 'Escribe al menos 15 caracteres';
    post.questions.forEach((q) => { if (!answers[q.id].trim()) v[`q${q.id}`] = 'Responde esta pregunta'; });
    setErrors(v);
    if (Object.keys(v).length) return;
    setBusy(true);
    setError(null);
    try {
      const claim = await api.post(`/posts/${post.id}/claims`, {
        statement: statement.trim(),
        answers: post.questions.map((q) => ({ questionId: q.id, answer: answers[q.id].trim() })),
      });
      notify('Solicitud enviada. Te avisaremos cuando la revisen.');
      onDone(claim.id);
    } catch (err) {
      setError(err);
    } finally {
      setBusy(false);
    }
  };

  return (
    <Modal title={isFound ? 'Solicitar este objeto' : 'Creo que lo encontré'} onClose={onClose} footer={(
      <>
        <button type="button" className="btn btn-outline-secondary" onClick={onClose} disabled={busy}>Cancelar</button>
        <button type="submit" form="claim-form" className="btn btn-primary" disabled={busy}>Enviar solicitud privada</button>
      </>
    )}>
      <p className="small text-secondary">
        Tu solicitud solo la verán {isFound ? 'quien encontró el objeto' : 'quien lo perdió'} y la moderación.
        No compartas tu teléfono ni domicilio: coordinen la entrega por mensajes dentro de la app.
      </p>
      <ErrorAlert error={error} />
      <form id="claim-form" onSubmit={submit} noValidate>
        <Field id="statement" label={isFound ? 'Describe el objeto y por qué es tuyo *' : '¿Dónde y cuándo lo encontraste? *'} error={errors.statement}
          hint={isFound ? 'Menciona detalles que no aparecen en la publicación (marcas, contenido, daños).' : undefined}>
          <textarea id="statement" rows={4} className={inputClass(errors.statement)} value={statement} onChange={(e) => setStatement(e.target.value)} maxLength={1000} />
        </Field>
        {post.questions.map((q, i) => (
          <Field key={q.id} id={`q${q.id}`} label={`Pregunta ${i + 1}: ${q.question} *`} error={errors[`q${q.id}`]}>
            <input id={`q${q.id}`} className={inputClass(errors[`q${q.id}`])} value={answers[q.id]} onChange={(e) => setAnswers({ ...answers, [q.id]: e.target.value })} maxLength={500} />
          </Field>
        ))}
      </form>
    </Modal>
  );
}

function ReportModal({ postId, onClose }) {
  const notify = useToast();
  const [reason, setReason] = useState('');
  const [details, setDetails] = useState('');
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);

  const submit = async (e) => {
    e.preventDefault();
    if (!reason) return setError(new Error('Selecciona un motivo'));
    setBusy(true);
    try {
      await api.post(`/posts/${postId}/reports`, { reason, details: details.trim() || null });
      notify('Reporte enviado. Gracias por ayudar a la comunidad.');
      onClose();
    } catch (err) {
      setError(err);
    } finally {
      setBusy(false);
    }
  };

  return (
    <Modal title="Reportar publicación" onClose={onClose} footer={(
      <>
        <button type="button" className="btn btn-outline-secondary" onClick={onClose}>Cancelar</button>
        <button type="submit" form="report-form" className="btn btn-danger" disabled={busy}>Reportar</button>
      </>
    )}>
      <ErrorAlert error={error} />
      <form id="report-form" onSubmit={submit}>
        <fieldset className="mb-3">
          <legend className="form-label fs-6">Motivo *</legend>
          {Object.entries(REPORT_REASONS).map(([k, v]) => (
            <div className="form-check" key={k}>
              <input className="form-check-input" type="radio" name="reason" id={`r-${k}`} value={k} checked={reason === k} onChange={() => setReason(k)} />
              <label className="form-check-label" htmlFor={`r-${k}`}>{v}</label>
            </div>
          ))}
        </fieldset>
        <Field id="details" label="Detalles (opcional)">
          <textarea id="details" rows={2} className="form-control" value={details} onChange={(e) => setDetails(e.target.value)} maxLength={500} />
        </Field>
      </form>
    </Modal>
  );
}

function ClaimsList({ postId }) {
  const { data, loading, error } = useFetch(() => api.get(`/posts/${postId}/claims`), [postId]);
  return (
    <div className="card mt-3">
      <div className="card-body">
        <h2 className="h6">Solicitudes recibidas</h2>
        <ErrorAlert error={error} />
        {loading && <Loading />}
        {data?.length === 0 && <p className="small text-secondary mb-0">Aún no hay solicitudes.</p>}
        {data?.length > 0 && (
          <ul className="list-group list-group-flush">
            {data.map((c) => (
              <li key={c.id} className="list-group-item d-flex justify-content-between align-items-center px-0">
                <span>{c.claimantName} <span className="small text-secondary">· {formatDateTime(c.createdAt)}</span></span>
                <span className="d-flex gap-2 align-items-center"><ClaimStatusBadge status={c.status} /><Link to={`/solicitudes/${c.id}`} className="btn btn-sm btn-outline-primary">Revisar</Link></span>
              </li>
            ))}
          </ul>
        )}
      </div>
    </div>
  );
}

function ModerationBar({ post, onChanged }) {
  const notify = useToast();
  const [action, setAction] = useState(null);
  const [reason, setReason] = useState('');
  const [busy, setBusy] = useState(false);
  const labels = { hide: 'Ocultar temporalmente', restore: 'Restaurar visibilidad', remove: 'Retirar publicación' };

  const run = async () => {
    setBusy(true);
    try {
      await api.post(`/moderation/posts/${post.id}/${action}`, { reason: reason.trim() || null });
      notify('Acción registrada en la bitácora');
      setAction(null);
      onChanged();
    } catch (e) {
      notify(e.message, 'danger');
    } finally {
      setBusy(false);
    }
  };

  if (post.status === 'REMOVED') return null;
  return (
    <div className="alert alert-secondary d-flex flex-wrap align-items-center gap-2">
      <i className="bi bi-shield-check" aria-hidden="true" /><strong className="me-auto">Moderación</strong>
      {post.hidden
        ? <button type="button" className="btn btn-sm btn-outline-success" onClick={() => setAction('restore')}>{labels.restore}</button>
        : <button type="button" className="btn btn-sm btn-outline-warning" onClick={() => setAction('hide')}>{labels.hide}</button>}
      <button type="button" className="btn btn-sm btn-outline-danger" onClick={() => setAction('remove')}>{labels.remove}</button>
      {action && (
        <Modal title={labels[action]} onClose={() => setAction(null)} footer={(
          <>
            <button type="button" className="btn btn-outline-secondary" onClick={() => setAction(null)}>Cancelar</button>
            <button type="button" className={`btn btn-${action === 'remove' ? 'danger' : 'primary'}`} disabled={busy} onClick={run}>Confirmar</button>
          </>
        )}>
          {action === 'remove' && <p className="text-danger small">Es definitivo: se cancelarán las solicitudes activas y se notificará al autor.</p>}
          <Field id="mod-reason" label="Motivo (queda en la bitácora)">
            <textarea id="mod-reason" rows={2} className="form-control" value={reason} onChange={(e) => setReason(e.target.value)} maxLength={500} />
          </Field>
        </Modal>
      )}
    </div>
  );
}

export default function PostDetailPage() {
  const { id } = useParams();
  const navigate = useNavigate();
  const notify = useToast();
  const { data: post, loading, error, reload } = useFetch(() => api.get(`/posts/${id}`), [id]);
  const [current, setCurrent] = useState(0);
  const [modal, setModal] = useState(null);
  const [busy, setBusy] = useState(false);

  if (loading && !post) return <Loading />;
  if (error) return <ErrorAlert error={error} onRetry={error.status === 404 ? undefined : reload} />;
  if (!post) return null;
  const img = post.images[Math.min(current, post.images.length - 1)];

  const close = async () => {
    setBusy(true);
    try {
      await api.post(`/posts/${post.id}/close`, {});
      notify('Publicación cerrada');
      setModal(null);
      reload();
    } catch (e) {
      notify(e.message, 'danger');
    } finally {
      setBusy(false);
    }
  };

  return (
    <>
      <nav aria-label="breadcrumb"><ol className="breadcrumb small"><li className="breadcrumb-item"><Link to="/">Explorar</Link></li><li className="breadcrumb-item active" aria-current="page">{post.title}</li></ol></nav>
      {post.canModerate && !post.mine && <ModerationBar post={post} onChanged={reload} />}
      {post.hidden && <div className="alert alert-warning"><i className="bi bi-eye-slash me-1" aria-hidden="true" />Esta publicación está oculta para la comunidad mientras moderación la revisa.</div>}
      <div className="row g-3">
        <div className="col-lg-7">
          <div className="card">
            <div className="card-body">
              {img ? (
                <>
                  <AuthImage key={img.id} imageId={img.id} alt={`Foto ${current + 1} de ${post.title}`} className="gallery-img" />
                  {post.images.length > 1 && (
                    <div className="d-flex gap-2 mt-2 flex-wrap">
                      {post.images.map((im, i) => (
                        <button key={im.id} type="button" className={`btn p-0 border ${i === current ? 'border-primary border-2' : ''}`} onClick={() => setCurrent(i)} aria-label={`Ver foto ${i + 1}`}>
                          <AuthImage imageId={im.id} alt="" className="thumb" />
                        </button>
                      ))}
                    </div>
                  )}
                </>
              ) : <div className="post-cover-empty rounded"><i className="bi bi-image" aria-hidden="true" /><span className="visually-hidden">Sin fotografías</span></div>}
            </div>
          </div>
        </div>
        <div className="col-lg-5">
          <div className="card">
            <div className="card-body">
              <div className="d-flex flex-wrap gap-1 mb-2"><TypeBadge type={post.type} /><PostStatusBadge status={post.status} /></div>
              <h1 className="h4">{post.title}</h1>
              <p style={{ whiteSpace: 'pre-wrap' }}>{post.description}</p>
              <dl className="row small mb-0">
                <dt className="col-5">Categoría</dt><dd className="col-7">{post.category.name}</dd>
                <dt className="col-5">Zona</dt><dd className="col-7">{post.zone.name}</dd>
                <dt className="col-5">{post.type === 'LOST' ? 'Se perdió' : 'Se encontró'}</dt><dd className="col-7">{formatDate(post.incidentDate)}</dd>
                <dt className="col-5">Publicado por</dt><dd className="col-7">{post.authorName}</dd>
                <dt className="col-5">Fecha</dt><dd className="col-7">{formatDateTime(post.createdAt)}</dd>
              </dl>
            </div>
          </div>

          {post.privateDetails && (
            <div className="card mt-3 border-start border-4 border-warning">
              <div className="card-body">
                <h2 className="h6"><i className="bi bi-lock me-1" aria-hidden="true" />Detalles privados</h2>
                <p className="small mb-1" style={{ whiteSpace: 'pre-wrap' }}>{post.privateDetails}</p>
                <p className="small text-secondary mb-0">Solo los ves tú{post.mine ? '' : ' (moderación)'}. Úsalos para validar solicitudes.</p>
              </div>
            </div>
          )}

          <div className="d-grid gap-2 mt-3">
            {post.canClaim && (
              <button type="button" className="btn btn-primary" onClick={() => setModal('claim')}>
                <i className="bi bi-hand-index me-1" aria-hidden="true" />{post.type === 'FOUND' ? 'Es mío: solicitar' : 'Creo que lo encontré'}
              </button>
            )}
            {post.myClaimId && <Link to={`/solicitudes/${post.myClaimId}`} className="btn btn-outline-primary">Ver mi solicitud</Link>}
            {post.mine && ['PUBLISHED', 'IN_REVIEW'].includes(post.status) && (
              <div className="d-flex gap-2">
                <Link to={`/publicaciones/${post.id}/editar`} className="btn btn-outline-primary flex-fill"><i className="bi bi-pencil me-1" aria-hidden="true" />Editar</Link>
                <button type="button" className="btn btn-outline-secondary flex-fill" onClick={() => setModal('close')}>Cerrar publicación</button>
              </div>
            )}
            {!post.mine && <button type="button" className="btn btn-link text-danger" onClick={() => setModal('report')}><i className="bi bi-flag me-1" aria-hidden="true" />Reportar</button>}
          </div>

          {(post.mine || post.canModerate) && <ClaimsList postId={post.id} />}
          {post.questions.length > 0 && post.mine && (
            <div className="card mt-3"><div className="card-body small"><h2 className="h6">Tus preguntas de verificación</h2><ol className="mb-0">{post.questions.map((q) => <li key={q.id}>{q.question}</li>)}</ol></div></div>
          )}
        </div>
      </div>
      {!post.images.length && !post.mine && post.status === 'RESOLVED' && <EmptyState icon="check2-circle" title="Este objeto ya fue devuelto" />}

      {modal === 'claim' && <ClaimModal post={post} onClose={() => setModal(null)} onDone={(claimId) => navigate(`/solicitudes/${claimId}`)} />}
      {modal === 'report' && <ReportModal postId={post.id} onClose={() => setModal(null)} />}
      {modal === 'close' && (
        <ConfirmDialog title="Cerrar publicación" busy={busy} confirmText="Cerrar"
          message="Ya no recibirá solicitudes y las que estén activas se cancelarán. Esta acción no se puede deshacer."
          onConfirm={close} onCancel={() => setModal(null)} />
      )}
    </>
  );
}
