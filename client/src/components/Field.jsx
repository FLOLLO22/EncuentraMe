/** Campo de formulario con etiqueta y mensaje de error asociado (accesible). */
export default function Field({ id, label, error, hint, children, className = 'mb-3' }) {
  return (
    <div className={className}>
      <label htmlFor={id} className="form-label">{label}</label>
      {children}
      {hint && !error && <div className="form-text">{hint}</div>}
      {error && <div className="invalid-feedback d-block" id={`${id}-error`}>{error}</div>}
    </div>
  );
}

export function inputClass(error) {
  return `form-control${error ? ' is-invalid' : ''}`;
}
