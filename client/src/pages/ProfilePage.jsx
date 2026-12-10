import { useState } from 'react';
import { useNavigate } from 'react-router';
import { api } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import PageHeader from '../components/PageHeader';
import Field, { inputClass } from '../components/Field';
import { ErrorAlert } from '../components/Feedback';
import { useToast } from '../components/Toasts';
import { PASSWORD_RULE } from '../utils/validation';
import { ROLE_LABELS } from '../utils/format';

export default function ProfilePage() {
  const { user, updateUser, logout } = useAuth();
  const notify = useToast();
  const navigate = useNavigate();
  const [name, setName] = useState(user.name);
  const [pw, setPw] = useState({ currentPassword: '', newPassword: '', confirm: '' });
  const [errors, setErrors] = useState({});
  const [error, setError] = useState(null);

  const saveName = async (e) => {
    e.preventDefault();
    if (!name.trim()) return setErrors({ name: 'El nombre es obligatorio' });
    try {
      const p = await api.put('/profile', { name: name.trim() });
      updateUser({ name: p.name });
      notify(`Perfil actualizado. Otros te verán como “${p.publicName}”.`);
    } catch (err) {
      setError(err);
    }
  };

  const changePassword = async (e) => {
    e.preventDefault();
    const v = {};
    if (!pw.currentPassword) v.currentPassword = 'Escribe tu contraseña actual';
    if (!PASSWORD_RULE.test(pw.newPassword)) v.newPassword = 'Mínimo 8 caracteres, con letras y números';
    if (pw.newPassword !== pw.confirm) v.confirm = 'No coinciden';
    setErrors(v);
    if (Object.keys(v).length) return;
    try {
      await api.put('/profile/password', { currentPassword: pw.currentPassword, newPassword: pw.newPassword });
      notify('Contraseña actualizada. Inicia sesión de nuevo.');
      await logout();
      navigate('/login', { replace: true });
    } catch (err) {
      setError(err);
    }
  };

  return (
    <>
      <PageHeader title="Mi perfil" subtitle={`${user.email} · ${ROLE_LABELS[user.role]}`} />
      <ErrorAlert error={error} />
      <div className="row g-3">
        <div className="col-lg-6">
          <form className="card card-body" onSubmit={saveName} noValidate>
            <h2 className="h6">Nombre</h2>
            <Field id="pname" label="Nombre completo" error={errors.name} hint="Los demás solo ven tu nombre y la inicial de tu apellido. Tu correo nunca se muestra.">
              <input id="pname" className={inputClass(errors.name)} value={name} onChange={(e) => setName(e.target.value)} maxLength={120} />
            </Field>
            <button type="submit" className="btn btn-primary align-self-start">Guardar</button>
          </form>
        </div>
        <div className="col-lg-6">
          <form className="card card-body" onSubmit={changePassword} noValidate>
            <h2 className="h6">Cambiar contraseña</h2>
            <Field id="cur" label="Contraseña actual" error={errors.currentPassword}>
              <input id="cur" type="password" autoComplete="current-password" className={inputClass(errors.currentPassword)} value={pw.currentPassword} onChange={(e) => setPw({ ...pw, currentPassword: e.target.value })} />
            </Field>
            <Field id="new" label="Nueva contraseña" error={errors.newPassword}>
              <input id="new" type="password" autoComplete="new-password" className={inputClass(errors.newPassword)} value={pw.newPassword} onChange={(e) => setPw({ ...pw, newPassword: e.target.value })} />
            </Field>
            <Field id="conf" label="Confirmar" error={errors.confirm}>
              <input id="conf" type="password" autoComplete="new-password" className={inputClass(errors.confirm)} value={pw.confirm} onChange={(e) => setPw({ ...pw, confirm: e.target.value })} />
            </Field>
            <button type="submit" className="btn btn-outline-primary align-self-start">Cambiar contraseña</button>
          </form>
        </div>
      </div>
    </>
  );
}
