import { useState } from 'react';
import { api } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import useFetch from '../components/useFetch';
import PageHeader from '../components/PageHeader';
import Pagination from '../components/Pagination';
import Field, { inputClass } from '../components/Field';
import { ConfirmDialog } from '../components/Modal';
import { EmptyState, ErrorAlert, Loading } from '../components/Feedback';
import { useToast } from '../components/Toasts';
import { ROLE_LABELS, USER_STATUS } from '../utils/format';

function Users() {
  const notify = useToast();
  const { user: me } = useAuth();
  const [filters, setFilters] = useState({ q: '', role: '', status: '', page: 0 });
  const [q, setQ] = useState('');
  const [confirm, setConfirm] = useState(null);
  const [busy, setBusy] = useState(false);
  const { data, loading, error, reload } = useFetch(() => api.get('/admin/users', { ...filters, size: 20 }), [filters.q, filters.role, filters.status, filters.page]);

  const apply = async () => {
    setBusy(true);
    try {
      if (confirm.kind === 'role') await api.put(`/admin/users/${confirm.user.id}/role`, { role: confirm.value });
      else await api.put(`/admin/users/${confirm.user.id}/status`, { status: confirm.value, reason: null });
      notify('Usuario actualizado');
      setConfirm(null);
      reload();
    } catch (e) {
      notify(e.message, 'danger');
    } finally {
      setBusy(false);
    }
  };

  return (
    <>
      <form className="row g-2 mb-3" onSubmit={(e) => { e.preventDefault(); setFilters({ ...filters, q: q.trim(), page: 0 }); }}>
        <div className="col-md-5"><label htmlFor="uq" className="visually-hidden">Buscar</label><input id="uq" className="form-control" placeholder="Nombre o correo" value={q} onChange={(e) => setQ(e.target.value)} /></div>
        <div className="col-6 col-md-3"><label htmlFor="urole" className="visually-hidden">Rol</label>
          <select id="urole" className="form-select" value={filters.role} onChange={(e) => setFilters({ ...filters, role: e.target.value, page: 0 })}>
            <option value="">Todos los roles</option>{Object.entries(ROLE_LABELS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
          </select></div>
        <div className="col-6 col-md-3"><label htmlFor="ust" className="visually-hidden">Estado</label>
          <select id="ust" className="form-select" value={filters.status} onChange={(e) => setFilters({ ...filters, status: e.target.value, page: 0 })}>
            <option value="">Todos los estados</option>{Object.entries(USER_STATUS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
          </select></div>
        <div className="col-md-1"><button className="btn btn-outline-primary w-100" type="submit" aria-label="Buscar"><i className="bi bi-search" aria-hidden="true" /></button></div>
      </form>
      <ErrorAlert error={error} onRetry={reload} />
      {loading && <Loading />}
      {!loading && data?.items.length === 0 && <EmptyState icon="people" title="Sin resultados" />}
      {!loading && data?.items.length > 0 && (
        <div className="table-responsive">
          <table className="table align-middle">
            <thead><tr><th>Nombre</th><th className="d-none d-md-table-cell">Correo</th><th>Rol</th><th>Estado</th><th className="text-end">Acciones</th></tr></thead>
            <tbody>
              {data.items.map((u) => (
                <tr key={u.id}>
                  <td>{u.name}</td>
                  <td className="d-none d-md-table-cell small">{u.email}</td>
                  <td>
                    {u.id === me.id ? ROLE_LABELS[u.role] : (
                      <select className="form-select form-select-sm" aria-label={`Rol de ${u.name}`} value={u.role} onChange={(e) => setConfirm({ kind: 'role', user: u, value: e.target.value })}>
                        {Object.entries(ROLE_LABELS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
                      </select>
                    )}
                  </td>
                  <td>{USER_STATUS[u.status]}</td>
                  <td className="text-end">
                    {u.id !== me.id && u.status !== 'SUSPENDED' && <button type="button" className="btn btn-sm btn-outline-danger" onClick={() => setConfirm({ kind: 'status', user: u, value: 'SUSPENDED' })}>Suspender</button>}
                    {u.id !== me.id && u.status !== 'ACTIVE' && <button type="button" className="btn btn-sm btn-outline-success ms-1" onClick={() => setConfirm({ kind: 'status', user: u, value: 'ACTIVE' })}>Activar</button>}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {data && <Pagination page={data.page} totalPages={data.totalPages} totalItems={data.totalItems} onChange={(page) => setFilters({ ...filters, page })} />}
      {confirm && (
        <ConfirmDialog busy={busy} variant={confirm.value === 'SUSPENDED' ? 'danger' : 'primary'} title="Confirmar cambio"
          message={confirm.kind === 'role'
            ? `${confirm.user.name} pasará a ser ${ROLE_LABELS[confirm.value]}. Deberá iniciar sesión de nuevo.`
            : confirm.value === 'SUSPENDED' ? `${confirm.user.name} no podrá usar la aplicación y se cerrarán sus sesiones.` : `${confirm.user.name} podrá volver a usar la aplicación.`}
          onConfirm={apply} onCancel={() => setConfirm(null)} />
      )}
    </>
  );
}

function Catalog({ path, title }) {
  const notify = useToast();
  const { data, loading, error, reload } = useFetch(() => api.get(path, { onlyActive: false }), [path]);
  const [name, setName] = useState('');
  const [fieldError, setFieldError] = useState(null);

  const add = async (e) => {
    e.preventDefault();
    if (!name.trim()) return setFieldError('Escribe un nombre');
    try {
      await api.post(path, { name: name.trim(), active: true });
      setName('');
      setFieldError(null);
      notify('Agregado');
      reload();
    } catch (err) {
      setFieldError(err.fields?.name || err.message);
    }
  };
  const toggle = async (item) => {
    try {
      await api.put(`${path}/${item.id}`, { name: item.name, active: !item.active });
      reload();
    } catch (err) {
      notify(err.message, 'danger');
    }
  };

  return (
    <>
      <form className="d-flex gap-2 mb-3 align-items-start" onSubmit={add} noValidate>
        <div className="flex-grow-1" style={{ maxWidth: 400 }}>
          <label htmlFor={`new-${path}`} className="visually-hidden">Nuevo</label>
          <input id={`new-${path}`} className={inputClass(fieldError)} placeholder={`Nueva ${title.toLowerCase()}`} value={name} onChange={(e) => setName(e.target.value)} maxLength={80} />
          {fieldError && <div className="invalid-feedback">{fieldError}</div>}
        </div>
        <button type="submit" className="btn btn-primary">Agregar</button>
      </form>
      <ErrorAlert error={error} onRetry={reload} />
      {loading && <Loading />}
      <ul className="list-group">
        {data?.map((i) => (
          <li key={i.id} className="list-group-item d-flex justify-content-between align-items-center">
            <span className={i.active ? '' : 'text-secondary text-decoration-line-through'}>{i.name}</span>
            <button type="button" className={`btn btn-sm ${i.active ? 'btn-outline-secondary' : 'btn-outline-success'}`} onClick={() => toggle(i)}>{i.active ? 'Desactivar' : 'Activar'}</button>
          </li>
        ))}
      </ul>
    </>
  );
}

function CommunitySettings() {
  const notify = useToast();
  const { data, loading, error, reload } = useFetch(() => api.get('/community/settings'), []);
  const [form, setForm] = useState(null);
  const [errors, setErrors] = useState({});
  const [busy, setBusy] = useState(false);
  const current = form || (data && { ...data, description: data.description || '', domains: data.allowedDomains.join(', ') });

  if (loading && !data) return <Loading />;
  if (error) return <ErrorAlert error={error} onRetry={reload} />;
  const set = (k) => (e) => setForm({ ...current, [k]: e.target.value });

  const save = async (e) => {
    e.preventDefault();
    const domains = current.domains.split(',').map((d) => d.trim().toLowerCase()).filter(Boolean);
    const v = {};
    if (!current.name.trim()) v.name = 'El nombre es obligatorio';
    if (domains.some((d) => !/^[a-z0-9.-]+\.[a-z]{2,}$/.test(d))) v.domains = 'Revisa el formato: ejemplo.edu.mx, otro.com';
    const t = Number(current.autoHideThreshold);
    if (!Number.isInteger(t) || t < 1 || t > 50) v.autoHideThreshold = 'Entre 1 y 50';
    setErrors(v);
    if (Object.keys(v).length) return;
    setBusy(true);
    try {
      await api.put('/community/settings', { name: current.name.trim(), description: current.description.trim() || null, allowedDomains: domains, autoHideThreshold: t });
      notify('Configuración guardada');
      setForm(null);
      reload();
    } catch (err) {
      notify(err.message, 'danger');
      if (err.fields) setErrors(err.fields);
    } finally {
      setBusy(false);
    }
  };

  return (
    <form onSubmit={save} noValidate style={{ maxWidth: 640 }}>
      <Field id="cname" label="Nombre de la comunidad *" error={errors.name}>
        <input id="cname" className={inputClass(errors.name)} value={current.name} onChange={set('name')} maxLength={120} />
      </Field>
      <Field id="cdesc" label="Descripción">
        <textarea id="cdesc" rows={2} className="form-control" value={current.description} onChange={set('description')} maxLength={500} />
      </Field>
      <Field id="cdom" label="Dominios de correo permitidos" error={errors.domains} hint="Separados por coma. Vacío = cualquier correo. Ej. utez.edu.mx">
        <input id="cdom" className={inputClass(errors.domains)} value={current.domains} onChange={set('domains')} />
      </Field>
      <Field id="cthr" label="Reportes para ocultar automáticamente *" error={errors.autoHideThreshold} hint="Número de reportes abiertos de usuarios distintos">
        <input id="cthr" type="number" min="1" max="50" className={inputClass(errors.autoHideThreshold)} value={current.autoHideThreshold} onChange={set('autoHideThreshold')} />
      </Field>
      <button type="submit" className="btn btn-primary" disabled={busy}>Guardar</button>
    </form>
  );
}

const TABS = {
  users: ['Usuarios', () => <Users />],
  categories: ['Categorías', () => <Catalog path="/categories" title="Categoría" />],
  zones: ['Zonas', () => <Catalog path="/zones" title="Zona" />],
  community: ['Comunidad', () => <CommunitySettings />],
};

export default function AdminPage() {
  const [tab, setTab] = useState('users');
  return (
    <>
      <PageHeader title="Administración" subtitle="Usuarios, catálogos y configuración de la comunidad" />
      <ul className="nav nav-tabs mb-3" role="tablist">
        {Object.entries(TABS).map(([k, [label]]) => (
          <li className="nav-item" key={k} role="presentation">
            <button type="button" role="tab" aria-selected={tab === k} className={`nav-link ${tab === k ? 'active' : ''}`} onClick={() => setTab(k)}>{label}</button>
          </li>
        ))}
      </ul>
      <div className="card"><div className="card-body">{TABS[tab][1]()}</div></div>
    </>
  );
}
