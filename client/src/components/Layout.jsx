import { useEffect, useState } from 'react';
import { NavLink, Outlet, useLocation, useNavigate } from 'react-router';
import { api } from '../api/client';
import { useAuth } from '../auth/AuthContext';

export default function Layout() {
  const { user, isAdmin, canModerate, logout } = useAuth();
  const [open, setOpen] = useState(false);
  const [unread, setUnread] = useState(0);
  const navigate = useNavigate();
  const location = useLocation();

  // Contador de notificaciones: se consulta al navegar y cada 60 s.
  useEffect(() => {
    let cancelled = false;
    const load = () => api.get('/notifications/unread-count').then((d) => !cancelled && setUnread(d.count)).catch(() => {});
    load();
    const t = setInterval(load, 60000);
    return () => {
      cancelled = true;
      clearInterval(t);
    };
  }, [location.pathname]);

  const links = [
    { to: '/', label: 'Explorar', icon: 'search', end: true },
    { to: '/publicar', label: 'Publicar', icon: 'plus-circle' },
    { to: '/mis-publicaciones', label: 'Mis publicaciones', icon: 'card-list' },
    { to: '/mis-solicitudes', label: 'Mis solicitudes', icon: 'chat-square-text' },
    ...(canModerate ? [{ to: '/moderacion', label: 'Moderación', icon: 'shield-check' }] : []),
    ...(isAdmin ? [{ to: '/admin', label: 'Administración', icon: 'gear' }] : []),
  ];

  return (
    <>
      <a href="#contenido" className="visually-hidden-focusable">Saltar al contenido</a>
      <nav className="navbar navbar-expand-xl navbar-dark bg-brand sticky-top">
        <div className="container-fluid">
          <NavLink className="navbar-brand fw-bold" to="/"><i className="bi bi-search-heart me-2" aria-hidden="true" />EncuentraMe</NavLink>
          <div className="d-flex align-items-center gap-2 order-xl-last">
            <NavLink to="/notificaciones" className="btn btn-sm btn-outline-light position-relative" aria-label={`Notificaciones: ${unread} sin leer`}>
              <i className="bi bi-bell" aria-hidden="true" />
              {unread > 0 && <span className="position-absolute top-0 start-100 translate-middle badge rounded-pill text-bg-danger">{unread > 99 ? '99+' : unread}</span>}
            </NavLink>
            <button className="navbar-toggler" type="button" aria-controls="menu" aria-expanded={open} aria-label="Abrir menú" onClick={() => setOpen((o) => !o)}>
              <span className="navbar-toggler-icon" />
            </button>
          </div>
          <div className={`collapse navbar-collapse ${open ? 'show' : ''}`} id="menu">
            <ul className="navbar-nav me-auto">
              {links.map((l) => (
                <li className="nav-item" key={l.to}>
                  <NavLink className="nav-link text-nowrap" to={l.to} end={l.end} onClick={() => setOpen(false)}>
                    <i className={`bi bi-${l.icon} me-1`} aria-hidden="true" />{l.label}
                  </NavLink>
                </li>
              ))}
            </ul>
            <div className="d-flex align-items-center gap-2 me-xl-2">
              <NavLink to="/perfil" className="nav-link text-white small" onClick={() => setOpen(false)}>
                <i className="bi bi-person-circle me-1" aria-hidden="true" />{user?.name}
              </NavLink>
              <button type="button" className="btn btn-sm btn-outline-light" onClick={async () => { await logout(); navigate('/login', { replace: true }); }}>Salir</button>
            </div>
          </div>
        </div>
      </nav>
      <main id="contenido" className="container-xl py-4"><Outlet /></main>
    </>
  );
}
