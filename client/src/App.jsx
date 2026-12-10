import { BrowserRouter, Route, Routes } from 'react-router';
import { AuthProvider } from './auth/AuthContext';
import { ToastProvider } from './components/Toasts';
import Layout from './components/Layout';
import { RequireAuth, RequireRole } from './components/Guards';
import { ForgotPasswordPage, LoginPage, RegisterPage, ResetPasswordPage, VerifyPage } from './pages/AuthPages';
import FeedPage from './pages/FeedPage';
import PostDetailPage from './pages/PostDetailPage';
import PostFormPage from './pages/PostFormPage';
import MyPostsPage from './pages/MyPostsPage';
import MyClaimsPage from './pages/MyClaimsPage';
import ClaimPage from './pages/ClaimPage';
import NotificationsPage from './pages/NotificationsPage';
import ModerationPage from './pages/ModerationPage';
import AdminPage from './pages/AdminPage';
import ProfilePage from './pages/ProfilePage';
import { EmptyState } from './components/Feedback';

export default function App() {
  return (
    <AuthProvider>
      <ToastProvider>
        <BrowserRouter>
          <Routes>
            <Route path="/login" element={<LoginPage />} />
            <Route path="/registro" element={<RegisterPage />} />
            <Route path="/verificar" element={<VerifyPage />} />
            <Route path="/recuperar" element={<ForgotPasswordPage />} />
            <Route path="/restablecer" element={<ResetPasswordPage />} />
            <Route element={<RequireAuth />}>
              <Route element={<Layout />}>
                <Route index element={<FeedPage />} />
                <Route path="publicar" element={<PostFormPage />} />
                <Route path="publicaciones/:id" element={<PostDetailPage />} />
                <Route path="publicaciones/:id/editar" element={<PostFormPage />} />
                <Route path="mis-publicaciones" element={<MyPostsPage />} />
                <Route path="mis-solicitudes" element={<MyClaimsPage />} />
                <Route path="solicitudes/:id" element={<ClaimPage />} />
                <Route path="notificaciones" element={<NotificationsPage />} />
                <Route path="perfil" element={<ProfilePage />} />
                <Route element={<RequireRole moderate />}>
                  <Route path="moderacion" element={<ModerationPage />} />
                </Route>
                <Route element={<RequireRole admin />}>
                  <Route path="admin" element={<AdminPage />} />
                </Route>
                <Route path="*" element={<EmptyState icon="signpost-split" title="Página no encontrada" />} />
              </Route>
            </Route>
          </Routes>
        </BrowserRouter>
      </ToastProvider>
    </AuthProvider>
  );
}
