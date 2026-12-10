// Estados comunes de interfaz: carga, vacío y error.
export function Loading({ text = 'Cargando…' }) {
  return (
    <div className="d-flex align-items-center gap-2 text-secondary py-4 justify-content-center" role="status">
      <span className="spinner-border spinner-border-sm" aria-hidden="true" />
      <span>{text}</span>
    </div>
  );
}

export function EmptyState({ icon = 'inbox', title, children }) {
  return (
    <div className="text-center text-secondary py-5">
      <i className={`bi bi-${icon} fs-1 d-block mb-2`} aria-hidden="true" />
      <p className="fw-semibold mb-1">{title}</p>
      {children && <div className="small">{children}</div>}
    </div>
  );
}

export function ErrorAlert({ error, onRetry }) {
  if (!error) return null;
  return (
    <div className="alert alert-danger d-flex justify-content-between align-items-center gap-2" role="alert">
      <span><i className="bi bi-exclamation-triangle me-2" aria-hidden="true" />{error.message || String(error)}</span>
      {onRetry && <button type="button" className="btn btn-sm btn-outline-danger" onClick={onRetry}>Reintentar</button>}
    </div>
  );
}
