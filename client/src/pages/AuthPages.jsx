import { useEffect, useRef, useState } from 'react';
import { Link, Navigate, useLocation, useNavigate, useSearchParams } from 'react-router';
import { api } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import Field, { inputClass } from '../components/Field';
import { ErrorAlert, Loading } from '../components/Feedback';
import useFetch from '../components/useFetch';
import { EMAIL_RULE, PASSWORD_RULE } from '../utils/validation';

function AuthCard({ title, subtitle, children }) {
  return (
    <div className="auth-wrapper">
      <div className="card auth-card p-4">
        <p className="text-center mb-1 fw-bold fs-4"><i className="bi bi-search-heart me-2 text-primary" aria-hidden="true" />EncuentraMe</p>
        <h1 className="h5 text-center mb-1">{title}</h1>
        {subtitle && <p className="text-center text-secondary small mb-3">{subtitle}</p>}
        {children}
      </div>
    </div>
  );
}

function SubmitButton({ busy, children }) {
  return (
    <button type="submit" className="btn btn-primary w-100" disabled={busy}>
      {busy && <span className="spinner-border spinner-border-sm me-2" aria-hidden="true" />}{children}
    </button>
  );
}

export function LoginPage() {
  const { user, ready, login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [form, setForm] = useState({ email: '', password: '' });
  const [errors, setErrors] = useState({});
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);
  const [resent, setResent] = useState(null);

  if (!ready) return <Loading />;
  if (user) return <Navigate to={location.state?.from || '/'} replace />;

  const submit = async (e) => {
    e.preventDefault();
    const v = {};
    if (!EMAIL_RULE.test(form.email.trim())) v.email = 'Escribe un correo válido';
    if (!form.password) v.password = 'Escribe tu contraseña';
    setErrors(v);
    if (Object.keys(v).length) return;
    setBusy(true);
    setError(null);
    try {
      await login(form.email.trim(), form.password);
      navigate(location.state?.from || '/', { replace: true });
    } catch (err) {
      setError(err);
    } finally {
      setBusy(false);
    }
  };

  const resend = async () => {
    try {
      await api.post('/auth/resend-verification', { email: form.email.trim() });
      setResent('Si tu cuenta está pendiente, te enviamos un nuevo enlace.');
    } catch (err) {
      setResent(err.message);
    }
  };

  return (
    <AuthCard title="Inicia sesión" subtitle="Objetos perdidos y encontrados de tu comunidad">
      <ErrorAlert error={error} />
      {error?.status === 403 && /verifica/i.test(error.message) && (
        <div className="small mb-3">
          <button type="button" className="btn btn-link btn-sm p-0" onClick={resend}>Reenviar enlace de verificación</button>
          {resent && <div className="text-secondary">{resent}</div>}
        </div>
      )}
      <form onSubmit={submit} noValidate>
        <Field id="email" label="Correo" error={errors.email}>
          <input id="email" type="email" autoComplete="email" className={inputClass(errors.email)} value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} />
        </Field>
        <Field id="password" label="Contraseña" error={errors.password}>
          <input id="password" type="password" autoComplete="current-password" className={inputClass(errors.password)} value={form.password} onChange={(e) => setForm({ ...form, password: e.target.value })} />
        </Field>
        <SubmitButton busy={busy}>Entrar</SubmitButton>
      </form>
      <div className="d-flex justify-content-between small mt-3">
        <Link to="/recuperar">¿Olvidaste tu contraseña?</Link>
        <Link to="/registro">Crear cuenta</Link>
      </div>
    </AuthCard>
  );
}

export function RegisterPage() {
  const community = useFetch(() => api.get('/community/public'), []);
  const [form, setForm] = useState({ name: '', email: '', password: '', confirm: '' });
  const [errors, setErrors] = useState({});
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);
  const [done, setDone] = useState(false);
  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value });
  const domains = community.data?.allowedDomains || [];

  const submit = async (e) => {
    e.preventDefault();
    const v = {};
    if (!form.name.trim()) v.name = 'Tu nombre es obligatorio';
    const email = form.email.trim().toLowerCase();
    if (!EMAIL_RULE.test(email)) v.email = 'Escribe un correo válido';
    else if (domains.length && !domains.includes(email.split('@')[1])) v.email = `Usa tu correo de ${domains.join(' o ')}`;
    if (!PASSWORD_RULE.test(form.password)) v.password = 'Mínimo 8 caracteres, con letras y números';
    if (form.password !== form.confirm) v.confirm = 'Las contraseñas no coinciden';
    setErrors(v);
    if (Object.keys(v).length) return;
    setBusy(true);
    setError(null);
    try {
      await api.post('/auth/register', { name: form.name.trim(), email, password: form.password });
      setDone(true);
    } catch (err) {
      setError(err);
      if (err.fields) setErrors(err.fields);
    } finally {
      setBusy(false);
    }
  };

  if (done) {
    return (
      <AuthCard title="Revisa tu correo">
        <p className="text-center">Te enviamos un enlace a <strong>{form.email.trim()}</strong> para verificar tu cuenta. El enlace vence en 24 horas.</p>
        <Link to="/login" className="btn btn-outline-primary w-100">Ir a iniciar sesión</Link>
      </AuthCard>
    );
  }

  return (
    <AuthCard title={`Únete a ${community.data?.name || 'tu comunidad'}`} subtitle={domains.length ? `Solo correos ${domains.map((d) => '@' + d).join(', ')}` : 'Verificaremos tu correo'}>
      <ErrorAlert error={error || community.error} />
      <form onSubmit={submit} noValidate>
        <Field id="name" label="Nombre completo" error={errors.name} hint="Los demás solo verán tu nombre y la inicial de tu apellido">
          <input id="name" autoComplete="name" className={inputClass(errors.name)} value={form.name} onChange={set('name')} maxLength={120} />
        </Field>
        <Field id="email" label="Correo" error={errors.email} hint="Nunca se muestra a otros usuarios">
          <input id="email" type="email" autoComplete="email" className={inputClass(errors.email)} value={form.email} onChange={set('email')} />
        </Field>
        <Field id="password" label="Contraseña" error={errors.password}>
          <input id="password" type="password" autoComplete="new-password" className={inputClass(errors.password)} value={form.password} onChange={set('password')} />
        </Field>
        <Field id="confirm" label="Confirmar contraseña" error={errors.confirm}>
          <input id="confirm" type="password" autoComplete="new-password" className={inputClass(errors.confirm)} value={form.confirm} onChange={set('confirm')} />
        </Field>
        <SubmitButton busy={busy}>Crear cuenta</SubmitButton>
      </form>
      <p className="text-center small mt-3 mb-0"><Link to="/login">Ya tengo cuenta</Link></p>
    </AuthCard>
  );
}

export function VerifyPage() {
  const [params] = useSearchParams();
  const token = params.get('token');
  const [state, setState] = useState(token ? { status: 'loading' } : { status: 'error', message: 'El enlace no es válido' });
  const sent = useRef(false);

  useEffect(() => {
    if (!token || sent.current) return;
    sent.current = true; // el token es de un solo uso: evita el doble envío del modo estricto de React
    api.post('/auth/verify', { token })
      .then(() => setState({ status: 'ok' }))
      .catch((e) => setState({ status: 'error', message: e.message }));
  }, [token]);

  return (
    <AuthCard title="Verificación de correo">
      {state.status === 'loading' && <Loading text="Verificando…" />}
      {state.status === 'ok' && <div className="alert alert-success">¡Listo! Tu correo quedó verificado.</div>}
      {state.status === 'error' && <div className="alert alert-danger">{state.message}</div>}
      <Link to="/login" className="btn btn-primary w-100">Iniciar sesión</Link>
    </AuthCard>
  );
}

export function ForgotPasswordPage() {
  const [email, setEmail] = useState('');
  const [msg, setMsg] = useState(null);
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);

  const submit = async (e) => {
    e.preventDefault();
    if (!EMAIL_RULE.test(email.trim())) return setError(new Error('Escribe un correo válido'));
    setBusy(true);
    setError(null);
    try {
      await api.post('/auth/forgot-password', { email: email.trim() });
      setMsg('Si el correo está registrado, recibirás un enlace para crear una nueva contraseña (válido 1 hora).');
    } catch (err) {
      setError(err);
    } finally {
      setBusy(false);
    }
  };

  return (
    <AuthCard title="Recuperar contraseña">
      <ErrorAlert error={error} />
      {msg ? <div className="alert alert-success">{msg}</div> : (
        <form onSubmit={submit} noValidate>
          <Field id="email" label="Correo de tu cuenta">
            <input id="email" type="email" autoComplete="email" className="form-control" value={email} onChange={(e) => setEmail(e.target.value)} />
          </Field>
          <SubmitButton busy={busy}>Enviar enlace</SubmitButton>
        </form>
      )}
      <p className="text-center small mt-3 mb-0"><Link to="/login">Volver</Link></p>
    </AuthCard>
  );
}

export function ResetPasswordPage() {
  const [params] = useSearchParams();
  const navigate = useNavigate();
  const [pw, setPw] = useState({ password: '', confirm: '' });
  const [errors, setErrors] = useState({});
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);

  const submit = async (e) => {
    e.preventDefault();
    const v = {};
    if (!PASSWORD_RULE.test(pw.password)) v.password = 'Mínimo 8 caracteres, con letras y números';
    if (pw.password !== pw.confirm) v.confirm = 'Las contraseñas no coinciden';
    setErrors(v);
    if (Object.keys(v).length) return;
    setBusy(true);
    setError(null);
    try {
      await api.post('/auth/reset-password', { token: params.get('token') || '', password: pw.password });
      navigate('/login', { replace: true });
    } catch (err) {
      setError(err);
    } finally {
      setBusy(false);
    }
  };

  return (
    <AuthCard title="Nueva contraseña">
      <ErrorAlert error={error} />
      <form onSubmit={submit} noValidate>
        <Field id="password" label="Nueva contraseña" error={errors.password}>
          <input id="password" type="password" autoComplete="new-password" className={inputClass(errors.password)} value={pw.password} onChange={(e) => setPw({ ...pw, password: e.target.value })} />
        </Field>
        <Field id="confirm" label="Confirmar" error={errors.confirm}>
          <input id="confirm" type="password" autoComplete="new-password" className={inputClass(errors.confirm)} value={pw.confirm} onChange={(e) => setPw({ ...pw, confirm: e.target.value })} />
        </Field>
        <SubmitButton busy={busy}>Guardar contraseña</SubmitButton>
      </form>
    </AuthCard>
  );
}
