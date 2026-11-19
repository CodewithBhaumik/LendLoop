import { Suspense, useEffect, useState } from 'react';
import { Link, NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom';
import {
  Bell, ChartColumn, ClipboardList, Flag, Gavel, Handshake, Heart, History, House, LayoutDashboard, LogOut, Menu,
  MessagesSquare, Package, Plus, QrCode, Search, ShieldCheck, Store, UserRound, Users,
} from 'lucide-react';
import { get } from '../api.js';
import { useAuth } from '../auth.jsx';
import { Avatar, Loading } from './ui.jsx';

/** App shell: sidebar navigation (student or admin), top bar and the verification banner. */
export default function Layout() {
  const { me, signOut } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [badges, setBadges] = useState({ notifications: 0, messages: 0, offersToAnswer: 0 });
  const [open, setOpen] = useState(false);
  const [search, setSearch] = useState('');

  useEffect(() => {
    let alive = true;
    const load = () => get('/api/notifications/badges').then((b) => alive && setBadges(b)).catch(() => {});
    load();
    const timer = setInterval(load, 20000);
    return () => { alive = false; clearInterval(timer); };
  }, [location.pathname]);

  useEffect(() => setOpen(false), [location.pathname]);

  const admin = me.role === 'ADMIN';
  const link = (to, Icon, text, count, end) => (
    <NavLink to={to} end={end} className={({ isActive }) => (isActive ? 'active' : '')}>
      <Icon size={18} /> {text}
      {count > 0 && <span className="count">{count}</span>}
    </NavLink>
  );

  const submitSearch = (e) => {
    e.preventDefault();
    navigate(`/explore?q=${encodeURIComponent(search.trim())}`);
  };

  return (
    <div className="app">
      <aside className={`sidebar ${open ? 'open' : ''}`}>
        <Link to="/" className="brand" style={{ textDecoration: 'none', color: 'inherit' }}>
          <img src="/logo.svg" alt="" />
          <div><strong>LendLoop</strong><small>Borrow. Return. Repeat.</small></div>
        </Link>
        <nav className="nav">
          {admin ? (
            <>
              <div className="nav-section">Admin</div>
              {link('/admin', LayoutDashboard, 'Overview', 0, true)}
              {link('/admin/users', Users, 'Students')}
              {link('/admin/listings', Store, 'Listings')}
              {link('/admin/deals', ChartColumn, 'Deals & payments')}
              <div className="nav-section">Trust &amp; Safety</div>
              {link('/admin/trust', ShieldCheck, 'Review queue')}
              {link('/admin/disputes', Gavel, 'Disputes')}
              {link('/admin/audit', History, 'Audit log')}
              <div className="nav-section">Marketplace</div>
              {link('/explore', Search, 'Browse listings')}
              {link('/notifications', Bell, 'Notifications', badges.notifications)}
            </>
          ) : (
            <>
              {link('/', House, 'Home', 0, true)}
              {link('/explore', Search, 'Explore')}
              {link('/messages', MessagesSquare, 'Messages', badges.messages + badges.offersToAnswer)}
              {link('/deals', Handshake, 'My deals')}
              {link('/my-listings', Package, 'My listings')}
              {link('/saved', Heart, 'Saved')}
              {link('/handoff', QrCode, 'QR handoff')}
              {link('/notifications', Bell, 'Notifications', badges.notifications)}
              {link('/cases', Flag, 'My reports')}
              {link('/profile', UserRound, 'Profile')}
            </>
          )}
        </nav>
        <div className="sidebar-foot">
          <div className="row" style={{ padding: '4px 6px' }}>
            <Avatar name={me.fullName} url={me.avatarUrl} size={34} />
            <div style={{ minWidth: 0, flex: 1 }}>
              <div className="strong" style={{ whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>{me.fullName}</div>
              <div className="faint">{admin ? 'Administrator' : me.rollNumber}</div>
            </div>
            <button className="icon-btn" title="Sign out" onClick={() => { signOut(); navigate('/login'); }}>
              <LogOut size={17} />
            </button>
          </div>
        </div>
      </aside>

      <div className="main">
        <header className="topbar">
          <button className="icon-btn menu-button" onClick={() => setOpen(!open)} aria-label="Menu"><Menu size={18} /></button>
          <form className="search input-icon" onSubmit={submitSearch}>
            <Search size={17} />
            <input className="input" placeholder="Search calculators, cycles, books..." value={search}
                   onChange={(e) => setSearch(e.target.value)} />
          </form>
          <div className="row" style={{ marginLeft: 'auto' }}>
            {!admin && (
              <Link to="/listings/new" className="btn primary" title="List an item"><Plus size={17} /><span className="hide-sm">List an item</span></Link>
            )}
            <Link to="/notifications" className="icon-btn" aria-label="Notifications">
              <Bell size={18} />{badges.notifications > 0 && <span className="dot" />}
            </Link>
          </div>
        </header>
        <main className="content">
          {!admin && me.verificationStatus !== 'VERIFIED' && (
            <div className="banner warning">
              <ClipboardList size={18} />
              <span>
                {me.verificationStatus === 'REJECTED'
                  ? 'Your student verification was not approved. Contact the LendLoop team at the Student Affairs desk.'
                  : 'Verify your college e-mail to list items, make offers and chat. Browsing is open to everyone.'}
              </span>
              {me.verificationStatus === 'PENDING' && <Link to="/verify" className="btn sm" style={{ marginLeft: 'auto' }}>Verify now</Link>}
            </div>
          )}
          {/* Some pages are loaded on demand; the sidebar stays while they load. */}
          <Suspense fallback={<Loading />}>
            <Outlet />
          </Suspense>
        </main>
      </div>
    </div>
  );
}
