import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { get } from '../../api.js';
import { date, inr, range } from '../../format.js';
import { Loading, Status, useLoad } from '../../components/ui.jsx';
import { PaymentsTable } from '../Deals.jsx';

/** All rentals, loans, sales and (simulated) payments, read-only. */
export default function AdminDeals() {
  const navigate = useNavigate();
  const deals = useLoad(() => get('/api/admin/deals'));
  const payments = useLoad(() => get('/api/admin/payments'));
  const [tab, setTab] = useState('rentals');
  if (deals.loading || payments.loading) return <Loading />;
  const { rentals, sales } = deals.data;
  const overdue = rentals.filter((r) => r.state === 'OVERDUE').length;

  return (
    <>
      <div className="page-head">
        <div><h1>Deals &amp; payments</h1><p>{rentals.length} rentals and loans, {sales.length} sales{overdue ? `, ${overdue} overdue` : ''}.</p></div>
      </div>
      <div className="tabs">
        <button className={tab === 'rentals' ? 'on' : ''} onClick={() => setTab('rentals')}>Rentals &amp; loans ({rentals.length})</button>
        <button className={tab === 'sales' ? 'on' : ''} onClick={() => setTab('sales')}>Sales ({sales.length})</button>
        <button className={tab === 'payments' ? 'on' : ''} onClick={() => setTab('payments')}>Payments ({payments.data.length})</button>
      </div>
      {tab === 'rentals' && (
        <div className="card table-wrap">
          <table className="table">
            <thead><tr><th>Item</th><th>Owner</th><th>Renter</th><th>Dates</th><th>Status</th><th>Deposit</th><th className="right">Rent</th></tr></thead>
            <tbody>
              {rentals.map((r) => (
                <tr key={r.id} className="clickable" onClick={() => navigate(`/deals/rental/${r.id}`)}>
                  <td className="strong">{r.listing.title}<div className="faint">{r.kind === 'FREE' ? 'Free loan' : 'Rental'} #{r.id}</div></td>
                  <td className="small">{r.owner.name}</td>
                  <td className="small">{r.renter.name}</td>
                  <td className="small">{range(r.startDate, r.endDate)}</td>
                  <td><Status value={r.state} /></td>
                  <td className="small">{Number(r.deposit) > 0 ? <>{inr(r.deposit)} <Status value={r.depositStatus} /></> : '-'}</td>
                  <td className="right num">{r.kind === 'RENT' ? inr(r.rentalCharge) : 'Free'}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {tab === 'sales' && (
        <div className="card table-wrap">
          <table className="table">
            <thead><tr><th>Item</th><th>Seller</th><th>Buyer</th><th>Agreed</th><th>Status</th><th className="right">Price</th></tr></thead>
            <tbody>
              {sales.map((s) => (
                <tr key={s.id} className="clickable" onClick={() => navigate(`/deals/sale/${s.id}`)}>
                  <td className="strong">{s.listing.title}<div className="faint">Sale #{s.id}</div></td>
                  <td className="small">{s.seller.name}</td>
                  <td className="small">{s.buyer.name}</td>
                  <td className="faint">{date(s.createdAt)}</td>
                  <td><Status value={s.status} /></td>
                  <td className="right num">{inr(s.agreedPrice)}{Number(s.listedPrice) !== Number(s.agreedPrice) && <div className="faint">listed {inr(s.listedPrice)}</div>}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {tab === 'payments' && <PaymentsTable payments={payments.data} showParties />}
    </>
  );
}
