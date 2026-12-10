export default function Pagination({ page, totalPages, totalItems, onChange }) {
  if (!totalPages || totalPages <= 1) {
    return totalItems ? <p className="small text-secondary mb-0">{totalItems} registro(s)</p> : null;
  }
  return (
    <nav className="d-flex flex-wrap justify-content-between align-items-center gap-2" aria-label="Paginación">
      <span className="small text-secondary">{totalItems} registros · página {page + 1} de {totalPages}</span>
      <ul className="pagination pagination-sm mb-0">
        <li className={`page-item ${page === 0 ? 'disabled' : ''}`}>
          <button type="button" className="page-link" onClick={() => onChange(page - 1)} disabled={page === 0}>Anterior</button>
        </li>
        <li className={`page-item ${page + 1 >= totalPages ? 'disabled' : ''}`}>
          <button type="button" className="page-link" onClick={() => onChange(page + 1)} disabled={page + 1 >= totalPages}>Siguiente</button>
        </li>
      </ul>
    </nav>
  );
}
