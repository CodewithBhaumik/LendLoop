import { lazy, StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import '@fontsource-variable/inter';
import './styles.css';
import { AuthProvider, useAuth } from './auth.jsx';
import { Loading, ToastProvider } from './components/ui.jsx';
import Layout from './components/Layout.jsx';
import Login from './pages/Login.jsx';
import Register from './pages/Register.jsx';
import Verify from './pages/Verify.jsx';
import Dashboard from './pages/Dashboard.jsx';
import Explore from './pages/Explore.jsx';
import ListingDetail from './pages/ListingDetail.jsx';
import ListingForm from './pages/ListingForm.jsx';
import MyListings from './pages/MyListings.jsx';
import Messages from './pages/Messages.jsx';
import Deals from './pages/Deals.jsx';
import DealDetail from './pages/DealDetail.jsx';
import Saved from './pages/Saved.jsx';
import Notifications from './pages/Notifications.jsx';
import Profile from './pages/Profile.jsx';
import PublicProfile from './pages/PublicProfile.jsx';
import Cases from './pages/Cases.jsx';
import CaseDetail from './pages/CaseDetail.jsx';
// The QR scanner (ZXing) and the admin pages load on demand, which keeps the first download small.
const Handoff = lazy(() => import('./pages/Handoff.jsx'));
const AdminOverview = lazy(() => import('./pages/admin/AdminOverview.jsx'));
const AdminUsers = lazy(() => import('./pages/admin/AdminUsers.jsx'));
const AdminListings = lazy(() => import('./pages/admin/AdminListings.jsx'));
const AdminDeals = lazy(() => import('./pages/admin/AdminDeals.jsx'));
const TrustQueue = lazy(() => import('./pages/admin/TrustQueue.jsx'));
const AccountReview = lazy(() => import('./pages/admin/AccountReview.jsx'));
const Disputes = lazy(() => import('./pages/admin/Disputes.jsx'));
const AuditLog = lazy(() => import('./pages/admin/AuditLog.jsx'));

/** Pages that need a signed-in user; admin-only pages also need the ADMIN role. */
function Protected({ admin, children }) {
  const { me, ready } = useAuth();
  if (!ready) return <Loading />;
  if (!me) return <Navigate to="/login" replace />;
  if (admin && me.role !== 'ADMIN') return <Navigate to="/" replace />;
  return children;
}

/** Students land on their dashboard, admins on the admin overview. */
function Home() {
  const { me } = useAuth();
  return me.role === 'ADMIN' ? <Navigate to="/admin" replace /> : <Dashboard />;
}

function App() {
  const { me, ready } = useAuth();
  if (!ready) return <Loading />;
  return (
    <Routes>
      <Route path="/login" element={me ? <Navigate to="/" replace /> : <Login />} />
      <Route path="/register" element={me ? <Navigate to="/" replace /> : <Register />} />
      <Route path="/verify" element={<Protected><Verify /></Protected>} />
      <Route element={<Protected><Layout /></Protected>}>
        <Route index element={<Home />} />
        <Route path="explore" element={<Explore />} />
        <Route path="listings/new" element={<ListingForm />} />
        <Route path="listings/:id" element={<ListingDetail />} />
        <Route path="listings/:id/edit" element={<ListingForm />} />
        <Route path="my-listings" element={<MyListings />} />
        <Route path="messages" element={<Messages />} />
        <Route path="messages/:id" element={<Messages />} />
        <Route path="deals" element={<Deals />} />
        <Route path="deals/:kind/:id" element={<DealDetail />} />
        <Route path="handoff" element={<Handoff />} />
        <Route path="saved" element={<Saved />} />
        <Route path="notifications" element={<Notifications />} />
        <Route path="profile" element={<Profile />} />
        <Route path="users/:id" element={<PublicProfile />} />
        <Route path="cases" element={<Cases />} />
        <Route path="cases/:id" element={<CaseDetail />} />
        <Route path="admin" element={<Protected admin><AdminOverview /></Protected>} />
        <Route path="admin/users" element={<Protected admin><AdminUsers /></Protected>} />
        <Route path="admin/listings" element={<Protected admin><AdminListings /></Protected>} />
        <Route path="admin/deals" element={<Protected admin><AdminDeals /></Protected>} />
        <Route path="admin/trust" element={<Protected admin><TrustQueue /></Protected>} />
        <Route path="admin/trust/:userId" element={<Protected admin><AccountReview /></Protected>} />
        <Route path="admin/disputes" element={<Protected admin><Disputes /></Protected>} />
        <Route path="admin/disputes/:id" element={<Protected admin><CaseDetail admin /></Protected>} />
        <Route path="admin/audit" element={<Protected admin><AuditLog /></Protected>} />
      </Route>
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  );
}

createRoot(document.getElementById('root')).render(
  <StrictMode>
    <BrowserRouter>
      <AuthProvider>
        <ToastProvider>
          <App />
        </ToastProvider>
      </AuthProvider>
    </BrowserRouter>
  </StrictMode>,
);
