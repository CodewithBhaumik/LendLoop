import { useNavigate } from 'react-router-dom';
import {
  Bell, CircleAlert, Clock, Handshake, HandCoins, Heart, QrCode, ShieldCheck, Star, Tag, Trash2, Wallet,
} from 'lucide-react';
import { del, get, post } from '../api.js';
import { useAuth } from '../auth.jsx';
import { ago } from '../format.js';
import { Empty, Loading, useAction, useLoad } from '../components/ui.jsx';

const ICONS = {
  OFFER_RECEIVED: Handshake, OFFER_COUNTERED: Handshake, OFFER_ACCEPTED: Handshake, OFFER_REJECTED: Handshake,
  OFFER_EXPIRED: Clock, OFFER_WITHDRAWN: Handshake, BOOKING_CANCELLED: CircleAlert, PAYMENT_DUE: Wallet,
  PAYMENT_RECEIVED: Wallet, PICKUP_CONFIRMED: QrCode, RETURN_REMINDER: Clock, OVERDUE: CircleAlert, RETURN_CONFIRMED: QrCode,
  DEPOSIT_SETTLED: HandCoins, SALE_COMPLETED: Tag, REVIEW_RECEIVED: Star, PRICE_DROP: Heart, LISTING_EXPIRED: Clock,
  LISTING_REMOVED: CircleAlert, VERIFICATION: ShieldCheck, ACCOUNT: ShieldCheck, COMPLAINT_UPDATE: ShieldCheck,
  SYSTEM: Bell,
};

/** Where a notification leads when clicked. */
function linkOf(n, admin) {
  if (n.complaintId) return admin ? `/admin/disputes/${n.complaintId}` : `/cases/${n.complaintId}`;
  if (n.rentalId) return `/deals/rental/${n.rentalId}`;
  if (n.saleId) return `/deals/sale/${n.saleId}`;
  if (n.negotiationId) return `/messages/${n.negotiationId}`;
  if (n.listingId) return `/listings/${n.listingId}`;
  return null;
}

export default function Notifications() {
  const { me } = useAuth();
  const navigate = useNavigate();
  const { data, loading, reload } = useLoad(() => get('/api/notifications'));
  const [run] = useAction();
  if (loading) return <Loading />;
  const unread = data.filter((n) => !n.read).length;

  const open = async (n) => {
    if (!n.read) await post(`/api/notifications/${n.id}/read`).catch(() => {});
    const to = linkOf(n, me.role === 'ADMIN');
    if (to) navigate(to); else reload();
  };

  return (
    <>
      <div className="page-head">
        <div><h1>Notifications</h1><p>{unread ? `${unread} unread` : 'You are all caught up.'}</p></div>
        {unread > 0 && <button className="btn secondary" onClick={() => run(() => post('/api/notifications/read-all')).then(reload)}>Mark all as read</button>}
      </div>
      {data.length === 0 ? (
        <div className="card"><Empty icon={Bell} title="No notifications yet">Offers, payments, reminders and updates on your reports appear here.</Empty></div>
      ) : (
        <div className="card">
          {data.map((n) => {
            const Icon = ICONS[n.type] || Bell;
            return (
              <div key={n.id} className="inbox-item" style={{ background: n.read ? undefined : 'var(--primary-soft)' }} onClick={() => open(n)}>
                <div className="tile" style={{ width: 38, height: 38, borderRadius: 10, background: 'var(--surface-hover)', display: 'flex', alignItems: 'center', justifyContent: 'center', flexShrink: 0 }}>
                  <Icon size={18} color={n.read ? 'var(--text-3)' : 'var(--primary)'} />
                </div>
                <div style={{ flex: 1, minWidth: 0 }}>
                  <div className="row between"><span className="strong">{n.title}</span><span className="faint">{ago(n.createdAt)}</span></div>
                  <div className="muted small">{n.message}</div>
                </div>
                <button className="icon-btn" title="Delete" onClick={(e) => { e.stopPropagation(); run(() => del(`/api/notifications/${n.id}`)).then(reload); }}>
                  <Trash2 size={15} />
                </button>
              </div>
            );
          })}
        </div>
      )}
    </>
  );
}
