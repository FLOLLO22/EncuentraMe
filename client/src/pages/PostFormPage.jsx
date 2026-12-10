import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router';
import { api, upload } from '../api/client';
import useFetch from '../components/useFetch';
import PageHeader from '../components/PageHeader';
import Field, { inputClass } from '../components/Field';
import AuthImage from '../components/AuthImage';
import { ErrorAlert, Loading } from '../components/Feedback';
import { useToast } from '../components/Toasts';
import { isoDate } from '../utils/format';
import { containsContactData, validatePost } from '../utils/validation';

const MAX_IMAGES = 4;
const MAX_BYTES = 5 * 1024 * 1024;

function ImagesManager({ post, onChange }) {
  const notify = useToast();
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);

  const add = async (e) => {
    const files = Array.from(e.target.files || []);
    e.target.value = '';
    setError(null);
    let current = post;
    for (const file of files) {
      if (current.images.length >= MAX_IMAGES) { setError(new Error(`Máximo ${MAX_IMAGES} fotos`)); break; }
      if (!['image/jpeg', 'image/png'].includes(file.type)) { setError(new Error(`${file.name}: usa JPG o PNG`)); continue; }
      if (file.size > MAX_BYTES) { setError(new Error(`${file.name}: supera 5 MB`)); continue; }
      setBusy(true);
      try {
        current = await upload(`/posts/${post.id}/images`, file);
        onChange(current);
      } catch (err) {
        setError(err);
      } finally {
        setBusy(false);
      }
    }
  };

  const remove = async (imageId) => {
    setBusy(true);
    try {
      onChange(await api.del(`/posts/${post.id}/images/${imageId}`));
      notify('Foto eliminada');
    } catch (err) {
      setError(err);
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="card mt-3">
      <div className="card-body">
        <h2 className="h6">Fotografías ({post.images.length}/{MAX_IMAGES})</h2>
        <p className="small text-secondary">Opcional. JPG o PNG de hasta 5 MB. Eliminamos automáticamente la ubicación y otros metadatos de las fotos. Evita mostrar documentos con datos personales.</p>
        <ErrorAlert error={error} />
        <div className="d-flex flex-wrap gap-2 mb-2">
          {post.images.map((im) => (
            <div key={im.id} className="position-relative">
              <AuthImage imageId={im.id} alt="Foto de la publicación" className="thumb" />
              <button type="button" className="btn btn-sm btn-danger position-absolute top-0 end-0 py-0 px-1" onClick={() => remove(im.id)} disabled={busy} aria-label="Eliminar foto"><i className="bi bi-x" aria-hidden="true" /></button>
            </div>
          ))}
        </div>
        {post.images.length < MAX_IMAGES && (
          <>
            <label htmlFor="photos" className="btn btn-outline-primary btn-sm">{busy ? 'Subiendo…' : 'Agregar fotos'}</label>
            <input id="photos" type="file" accept="image/jpeg,image/png" multiple className="visually-hidden" onChange={add} disabled={busy} />
          </>
        )}
      </div>
    </div>
  );
}

function PostForm({ initial, onSaved }) {
  const notify = useToast();
  const categories = useFetch(() => api.get('/categories'), []);
  const zones = useFetch(() => api.get('/zones'), []);
  const isNew = !initial;
  const [form, setForm] = useState(() => ({
    type: initial?.type || '',
    title: initial?.title || '',
    description: initial?.description || '',
    privateDetails: initial?.privateDetails || '',
    categoryId: initial?.category.id || '',
    zoneId: initial?.zone.id || '',
    incidentDate: initial?.incidentDate || isoDate(),
    questions: initial?.questions.map((q) => q.question) || [],
  }));
  const [errors, setErrors] = useState({});
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);
  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value });
  const today = isoDate();

  const submit = async (e) => {
    e.preventDefault();
    const v = validatePost(form, today);
    form.questions.forEach((q, i) => { if (!q.trim()) v[`q${i}`] = 'Escribe la pregunta o quítala'; });
    setErrors(v);
    if (Object.keys(v).length) return;
    const body = { ...form, categoryId: Number(form.categoryId), zoneId: Number(form.zoneId),
      title: form.title.trim(), description: form.description.trim(), privateDetails: form.privateDetails.trim() || null,
      questions: form.type === 'FOUND' ? form.questions.map((q) => q.trim()) : [] };
    setBusy(true);
    setError(null);
    try {
      const saved = isNew ? await api.post('/posts', body) : await api.put(`/posts/${initial.id}`, body);
      notify(isNew ? 'Publicación creada' : 'Cambios guardados');
      onSaved(saved);
    } catch (err) {
      setError(err);
      if (err.fields) setErrors(err.fields);
    } finally {
      setBusy(false);
    }
  };

  return (
    <form className="card" onSubmit={submit} noValidate>
      <div className="card-body">
        <ErrorAlert error={error} />
        {isNew && (
          <fieldset className="mb-3">
            <legend className="form-label fs-6">¿Qué quieres publicar? *</legend>
            <div className="btn-group w-100" role="group">
              <input type="radio" className="btn-check" name="type" id="t-lost" checked={form.type === 'LOST'} onChange={() => setForm({ ...form, type: 'LOST' })} />
              <label className="btn btn-outline-danger" htmlFor="t-lost"><i className="bi bi-question-circle me-1" aria-hidden="true" />Perdí algo</label>
              <input type="radio" className="btn-check" name="type" id="t-found" checked={form.type === 'FOUND'} onChange={() => setForm({ ...form, type: 'FOUND' })} />
              <label className="btn btn-outline-success" htmlFor="t-found"><i className="bi bi-box2-heart me-1" aria-hidden="true" />Encontré algo</label>
            </div>
            {errors.type && <div className="invalid-feedback d-block">{errors.type}</div>}
          </fieldset>
        )}
        <Field id="title" label="Título *" error={errors.title}>
          <input id="title" className={inputClass(errors.title)} value={form.title} onChange={set('title')} maxLength={120} placeholder="Ej. Llaves con llavero azul" />
        </Field>
        <Field id="description" label="Descripción pública *" error={errors.description}
          hint={form.type === 'FOUND' ? 'Describe lo general. No reveles detalles que solo el dueño conocería.' : 'Describe el objeto y dónde crees que lo perdiste.'}>
          <textarea id="description" rows={4} className={inputClass(errors.description)} value={form.description} onChange={set('description')} maxLength={2000} />
        </Field>
        <div className="row">
          <Field id="categoryId" label="Categoría *" error={errors.categoryId} className="col-md-4 mb-3">
            <select id="categoryId" className={`form-select${errors.categoryId ? ' is-invalid' : ''}`} value={form.categoryId} onChange={set('categoryId')}>
              <option value="">Selecciona…</option>
              {(categories.data || []).map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
            </select>
          </Field>
          <Field id="zoneId" label="Zona *" error={errors.zoneId} className="col-md-4 mb-3">
            <select id="zoneId" className={`form-select${errors.zoneId ? ' is-invalid' : ''}`} value={form.zoneId} onChange={set('zoneId')}>
              <option value="">Selecciona…</option>
              {(zones.data || []).map((z) => <option key={z.id} value={z.id}>{z.name}</option>)}
            </select>
          </Field>
          <Field id="incidentDate" label="Fecha aproximada *" error={errors.incidentDate} className="col-md-4 mb-3">
            <input id="incidentDate" type="date" max={today} className={inputClass(errors.incidentDate)} value={form.incidentDate} onChange={set('incidentDate')} />
          </Field>
        </div>
        <Field id="privateDetails" label="Detalles privados (opcional)" error={errors.privateDetails}
          hint="Solo los verán tú y la moderación. Ej. número de serie, contenido, marcas ocultas. Sirven para comprobar quién es el dueño.">
          <textarea id="privateDetails" rows={2} className={inputClass(errors.privateDetails)} value={form.privateDetails} onChange={set('privateDetails')} maxLength={1000} />
        </Field>
        {containsContactData(form.title) && <div className="alert alert-warning small">Evita incluir teléfonos o correos en el título.</div>}

        {form.type === 'FOUND' && (
          <fieldset className="mb-3">
            <legend className="form-label fs-6">Preguntas de verificación (hasta 3)</legend>
            <p className="small text-secondary">Quien reclame el objeto deberá responderlas. Pregunta algo que solo el dueño sepa, sin incluir la respuesta.</p>
            {form.questions.map((q, i) => (
              <div className="input-group mb-2" key={i}>
                <label className="visually-hidden" htmlFor={`q${i}`}>Pregunta {i + 1}</label>
                <input id={`q${i}`} className={inputClass(errors[`q${i}`])} value={q} maxLength={200} placeholder="Ej. ¿Qué tiene escrito por dentro?"
                  onChange={(e) => setForm({ ...form, questions: form.questions.map((x, j) => (j === i ? e.target.value : x)) })} />
                <button type="button" className="btn btn-outline-danger" aria-label={`Quitar pregunta ${i + 1}`} onClick={() => setForm({ ...form, questions: form.questions.filter((_, j) => j !== i) })}><i className="bi bi-trash" aria-hidden="true" /></button>
              </div>
            ))}
            {form.questions.length < 3 && <button type="button" className="btn btn-sm btn-outline-primary" onClick={() => setForm({ ...form, questions: [...form.questions, ''] })}>Agregar pregunta</button>}
          </fieldset>
        )}
      </div>
      <div className="card-footer bg-white d-flex justify-content-end gap-2">
        <Link to={isNew ? '/' : `/publicaciones/${initial.id}`} className="btn btn-outline-secondary">Cancelar</Link>
        <button type="submit" className="btn btn-primary" disabled={busy}>
          {busy && <span className="spinner-border spinner-border-sm me-2" aria-hidden="true" />}{isNew ? 'Publicar y agregar fotos' : 'Guardar cambios'}
        </button>
      </div>
    </form>
  );
}

export default function PostFormPage() {
  const { id } = useParams();
  const navigate = useNavigate();
  const existing = useFetch(() => (id ? api.get(`/posts/${id}`) : Promise.resolve(null)), [id]);
  const [post, setPost] = useState(null);
  const current = post || existing.data;

  if (id && existing.loading) return <Loading />;
  if (existing.error) return <ErrorAlert error={existing.error} />;
  if (id && current && !current.mine) return <ErrorAlert error={new Error('Solo puedes editar tus publicaciones')} />;

  return (
    <>
      <PageHeader title={id ? 'Editar publicación' : 'Nueva publicación'} subtitle="No publiques teléfono, domicilio ni datos personales" />
      <div className="row justify-content-center">
        <div className="col-lg-9">
          {(!current || id) && !post && (
            <PostForm initial={existing.data} onSaved={(saved) => (id ? navigate(`/publicaciones/${saved.id}`) : setPost(saved))} />
          )}
          {post && !id && (
            <div className="alert alert-success d-flex justify-content-between align-items-center flex-wrap gap-2">
              <span>¡Publicado! Agrega fotos si quieres y luego revisa tu publicación.</span>
              <Link to={`/publicaciones/${post.id}`} className="btn btn-sm btn-success">Ver publicación</Link>
            </div>
          )}
          {current && <ImagesManager post={current} onChange={(p) => (id ? existing.setData(p) : setPost(p))} />}
        </div>
      </div>
    </>
  );
}
