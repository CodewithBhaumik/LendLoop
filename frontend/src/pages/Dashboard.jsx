import { Link } from 'react-router-dom';
import {
  ArrowRight, CircleAlert, Clock, HandCoins, Handshake, MessagesSquare, Package, QrCode, Sparkles, Star, TrendingUp, Wallet,
} from 'lucide-react';
import { get } from '../api.js';
import { useAuth } from '../auth.jsx';
import { inr, plural } from '../format.js';
import ListingCard from '../components/ListingCard.jsx';
import { Empty, Loading, StatTile, useLoad } from '../components/ui.jsx';

function greeting() {
  const h = new Date().getHours();
  return h < 12 ? 'Good morning' : h < 17 ? 'Good afternoon' : 'Good evening';
}

function Shelf({ title, icon: Icon, items, empty }) {
  return (
    <section className="section">
      <div className="section-title">
        <h2 className="row"><Icon size={18} color="var(--primary)" /> {title}</h2>
        <Link to="/explore" className="small">Browse all <ArrowRight size={13} /></Link>
      </div>
      {items.length ? (
        <div className="grid cards">{items.slice(0, 4).map((i) => <ListingCard key={i.id} item={i} />)}</div>
      ) : <div className="card"><Empty icon={Icon} title={empty} /></div>}
    </section>
  );
}

/** Student home: what needs attention now, personal numbers and listings picked for them. */
export default function Dashboard() {
  const { me } = useAuth();
  const stats = useLoad(() => get('/api/users/me/stats'));
  const discover = useLoad(() => get('/api/listings/discover'));
  if (stats.loading || discover.loading) return <Loading />;
  const s = stats.data;
  const d = discover.data;

  const actions = [
    s.offersToAnswer > 0 && { icon: MessagesSquare, text: `${s.offersToAnswer} offer${s.offersToAnswer > 1 ? 's' : ''} waiting for your answer`, to: '/messages' },
    s.awaitingHandoff > 0 && { icon: QrCode, text: `${s.awaitingHandoff} handoff${s.awaitingHandoff > 1 ? 's' : ''} to complete with a QR code`, to: '/deals' },
    s.depositsToSettle > 0 && { icon: HandCoins, text: `${s.depositsToSettle} deposit${s.depositsToSettle > 1 ? 's' : ''} to settle after a return`, to: '/deals' },
    Number(s.amountDue) > 0 && { icon: Wallet, text: `${inr(s.amountDue)} to pay (simulated) before or at pickup`, to: '/deals' },
    s.overdueWithMe > 0 && { icon: CircleAlert, text: `${s.overdueWithMe} item${s.overdueWithMe > 1 ? 's' : ''} overdue - please return ${s.overdueWithMe > 1 ? 'them' : 'it'}`, to: '/deals', danger: true },
  ].filter(Boolean);

  return (
    <>
      <div className="page-head">
        <div>
          <h1>{greeting()}, {me.fullName.split(' ')[0]}</h1>
          <p>Find what you need on campus, or earn from what you rarely use.</p>
        </div>
      </div>

      {actions.length > 0 && (
        <div className="card" style={{ marginBottom: 18 }}>
          <div className="card-head"><h3>Needs your attention</h3></div>
          <div className="card-body stack">
            {actions.map((a) => (
              <Link key={a.text} to={a.to} className="row" style={{ flexWrap: 'nowrap', color: a.danger ? 'var(--danger-text)' : 'var(--text)' }}>
                <a.icon size={18} color={a.danger ? 'var(--danger)' : 'var(--primary)'} /> {a.text}
                <ArrowRight size={15} style={{ marginLeft: 'auto' }} />
              </Link>
            ))}
          </div>
        </div>
      )}

      <div className="grid stats">
        <StatTile icon={Package} color="#4F46E5" label="Live listings" value={s.activeListings} to="/my-listings" />
        <StatTile icon={Handshake} color="#059669" label="Completed deals" value={s.completedDeals} to="/deals" />
        <StatTile icon={Star} color="#F59E0B" label="Rating" value={s.reviewCount ? s.avgRating.toFixed(1) : '-'} note={plural(s.reviewCount, 'review')} to={`/users/${me.id}`} />
        <StatTile icon={Clock} color="#0284C7" label="On-time returns" value={s.returnsCompleted ? `${s.reliabilityPercent}%` : '-'}
                  note={s.returnsCompleted ? plural(s.returnsCompleted, 'return') : 'no returns yet'} />
        <StatTile icon={Wallet} color="#8B5CF6" label="Earned" value={inr(s.earned)} note={`spent ${inr(s.spent)}`} to="/deals" />
      </div>

      <Shelf title="Picked for you" icon={Sparkles} items={d.recommended} empty="Browse a few listings and we will learn what you like." />
      <Shelf title="Trending on campus" icon={TrendingUp} items={d.trending} empty="Nothing is trending yet." />
      {d.recentlyViewed.length > 0 && <Shelf title="Recently viewed" icon={Clock} items={d.recentlyViewed} />}
      <Shelf title="Just listed" icon={Package} items={d.newest} empty="No listings yet. Be the first!" />
    </>
  );
}
