import { Link } from 'react-router-dom';
import {
  CircleAlert, Gavel, Handshake, HandCoins, IndianRupee, Package, RefreshCw, ShieldCheck, Star, Users,
} from 'lucide-react';
import { get, post } from '../../api.js';
import { inr, plural, shortDate } from '../../format.js';
import { BarList, ColumnChart } from '../../components/Charts.jsx';
import { Loading, StatTile, useAction, useLoad, useToast } from '../../components/ui.jsx';

/** Admin landing page: campus-wide numbers, activity and what needs attention. */
export default function AdminOverview() {
  const { data, loading, reload } = useLoad(() => get('/api/admin/overview'));
  const [run, busy] = useAction();
  const toast = useToast();
  if (loading) return <Loading />;
  const o = data;

  const maintenance = async () => {
    const s = await run(() => post('/api/admin/maintenance/run'));
    if (!s) return;
    toast(`Maintenance done: ${s.expiredOffers} offers and ${s.expiredListings} listings expired, ${s.missedPickups} missed pickups closed, `
      + `${s.reminders} reminders sent, ${s.autoRefunds} deposits auto-refunded.`);
    reload();
  };

  const byType = o.listingsByType || {};
  return (
    <>
      <div className="page-head">
        <div><h1>Overview</h1><p>LendLoop activity across campus.</p></div>
        <button className="btn secondary" disabled={busy} onClick={maintenance}><RefreshCw size={16} /> Run maintenance now</button>
      </div>

      {(o.overdueRentals > 0 || o.accountsNeedingReview > 0 || o.openComplaints > 0) && (
        <div className="card pad stack" style={{ marginBottom: 18 }}>
          {o.accountsNeedingReview > 0 && <Link to="/admin/trust" className="row"><ShieldCheck size={17} /> {o.accountsNeedingReview} account(s) have risk signals to review</Link>}
          {o.openComplaints > 0 && <Link to="/admin/disputes" className="row"><Gavel size={17} /> {o.openComplaints} open complaint(s) and dispute(s)</Link>}
          {o.overdueRentals > 0 && <Link to="/admin/deals" className="row" style={{ color: 'var(--danger-text)' }}><CircleAlert size={17} /> {o.overdueRentals} rental(s) overdue</Link>}
        </div>
      )}

      <div className="grid wide-stats">
        <StatTile icon={Users} color="#4F46E5" label="Students" value={o.students} note={`${o.verifiedStudents} verified · ${o.newThisMonth} new this month`} to="/admin/users" />
        <StatTile icon={Package} color="#0284C7" label="Live listings" value={o.activeListings}
              note={`${byType.RENT || 0} rent · ${byType.SALE || 0} sale · ${byType.FREE || 0} free`} to="/admin/listings" />
        <StatTile icon={Handshake} color="#059669" label="Completed deals" value={o.completedDeals} note={`${o.pendingOffers} offers pending`} to="/admin/deals" />
        <StatTile icon={IndianRupee} color="#8B5CF6" label="Deal value (simulated)" value={inr(Number(o.salesValue) + Number(o.rentalValue))}
              note={`sales ${inr(o.salesValue)} · rent ${inr(o.rentalValue)}`} />
        <StatTile icon={HandCoins} color="#D97706" label="Deposits held" value={inr(o.depositsHeld)} note={`${o.activeRentals} active rentals · ${o.awaitingHandoff} awaiting handoff`} />
        <StatTile icon={Star} color="#F59E0B" label="Average rating" value={o.averageRating ? o.averageRating.toFixed(2) : '-'}
              note={`bargaining saves ${o.averageDiscountPercent}% on average`} />
      </div>

      <div className="grid two section">
        <div className="card">
          <div className="card-head"><h3>Completed deals per day</h3><span className="faint">last {o.dealsPerDay.length} days</span></div>
          <div className="card-body">
            <ColumnChart unit="deals" data={o.dealsPerDay.map((d) => ({ key: d.day, label: shortDate(d.day), value: d.deals }))} />
          </div>
        </div>
        <div className="card">
          <div className="card-head"><h3>Live listings by category</h3><span className="faint">with completed deals</span></div>
          <div className="card-body">
            <BarList unit="live listings"
                     items={[...o.categories].sort((a, b) => b.liveListings - a.liveListings)
                       .map((c) => ({ key: c.name, label: c.name, value: c.liveListings, note: plural(c.completedDeals, 'deal') }))} />
          </div>
        </div>
      </div>

      <div className="card section">
        <div className="card-head"><h3>Most active lenders and sellers</h3></div>
        <div className="table-wrap">
          <table className="table">
            <thead><tr><th>Student</th><th className="right">Completed deals</th><th className="right">Rating</th></tr></thead>
            <tbody>
              {o.topOwners.map((t) => (
                <tr key={t.id}>
                  <td><Link to={`/users/${t.id}`}>{t.name}</Link></td>
                  <td className="right num">{t.deals}</td>
                  <td className="right num">{t.rating ? t.rating.toFixed(1) : '-'}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </>
  );
}
