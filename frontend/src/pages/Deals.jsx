import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Handshake, Receipt } from 'lucide-react';
import { get } from '../api.js';
import { date, dateTime, dueText, inr, label, methodLabel, range } from '../format.js';
import { Avatar, Empty, ListingImage, Loading, Status, useLoad } from '../components/ui.jsx';

/** Rentals and loans as one table row. */
function RentalRow({ r }) {
  const navigate = useNavigate();
  const other = r.iAmOwner ? r.renter : r.owner;
  return (
    <tr className="clickable" onClick={() => navigate(`/deals/rental/${r.id}`)}>
      <td>
        <div className="row" style={{ flexWrap: 'nowrap' }}>
          <div className="thumb" style={{ width: 52, height: 40, borderRadius: 8, flexShrink: 0 }}><ListingImage url={r.listing.imageUrl} category={r.listing.category} size={16} /></div>
          <div><div className="strong">{r.listing.title}</div><div className="faint">{r.kind === 'FREE' ? 'Free loan' : 'Rental'} &middot; {range(r.startDate, r.endDate)}</div></div>
        </div>
      </td>
      <td><div className="row" style={{ flexWrap: 'nowrap' }}><Avatar name={other.name} url={other.avatarUrl} size={24} /> {other.name}</div></td>
      <td>
        <Status value={r.state} />
        {r.state === 'ACTIVE' && <div className="faint">{dueText(r.endDate)}</div>}
      </td>
      <td className="right">
        {r.kind === 'RENT' ? inr(r.rentalCharge) : 'Free'}
        {Number(r.deposit) > 0 && <div className="faint">deposit {inr(r.deposit)} &middot; {label(r.depositStatus).toLowerCase()}</div>}
        {!r.iAmOwner && Number(r.amountDue) > 0 && <div className="small" style={{ color: 'var(--warning-text)' }}>{inr(r.amountDue)} due</div>}
      </td>
    </tr>
  );
}

function SaleRow({ s }) {
  const navigate = useNavigate();
  const other = s.iAmSeller ? s.buyer : s.seller;
  return (
    <tr className="clickable" onClick={() => navigate(`/deals/sale/${s.id}`)}>
      <td>
        <div className="row" style={{ flexWrap: 'nowrap' }}>
          <div className="thumb" style={{ width: 52, height: 40, borderRadius: 8, flexShrink: 0 }}><ListingImage url={s.listing.imageUrl} category={s.listing.category} size={16} /></div>
          <div><div className="strong">{s.listing.title}</div><div className="faint">Sale &middot; agreed {date(s.createdAt)}</div></div>
        </div>
      </td>
      <td><div className="row" style={{ flexWrap: 'nowrap' }}><Avatar name={other.name} url={other.avatarUrl} size={24} /> {other.name}</div></td>
      <td><Status value={s.status} /></td>
      <td className="right">
        {inr(s.agreedPrice)}
        {Number(s.listedPrice) > Number(s.agreedPrice) && <div className="faint">listed {inr(s.listedPrice)}</div>}
      </td>
    </tr>
  );
}

function DealTable({ children, empty }) {
  if (!children.length) return <div className="card"><Empty icon={Handshake} title={empty} /></div>;
  return (
    <div className="card table-wrap">
      <table className="table">
        <thead><tr><th>Item</th><th>With</th><th>Status</th><th className="right">Amount</th></tr></thead>
        <tbody>{children}</tbody>
      </table>
    </div>
  );
}

export function PaymentsTable({ payments, showParties }) {
  if (!payments.length) return <div className="card"><Empty icon={Receipt} title="No payments yet" /></div>;
  return (
    <div className="card table-wrap">
      <table className="table">
        <thead><tr><th>Receipt</th><th>For</th>{showParties && <th>From / to</th>}<th>Method</th><th>Status</th><th className="right">Amount</th></tr></thead>
        <tbody>
          {payments.map((p) => (
            <tr key={p.id}>
              <td><div className="strong">{p.receiptNo || '-'}</div><div className="faint">{p.paidAt ? dateTime(p.paidAt) : `created ${date(p.createdAt)}`}</div></td>
              <td><div>{label(p.purpose)}</div><div className="faint">{p.itemTitle}</div></td>
              {showParties && <td className="small">{p.payer?.name} &rarr; {p.payee?.name}</td>}
              <td className="small">{p.method ? methodLabel[p.method] : '-'}{p.reference && <div className="faint">{p.reference}</div>}</td>
              <td><Status value={p.status} /></td>
              <td className="right strong">{inr(p.amount)}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

const TABS = [
  ['borrowing', 'Renting & borrowing'],
  ['lending', 'Lending out'],
  ['buying', 'Buying'],
  ['selling', 'Selling'],
  ['payments', 'Payments'],
];

/** Every rental, loan and sale the student takes part in, plus their (simulated) payments. */
export default function Deals() {
  const deals = useLoad(() => get('/api/deals'));
  const payments = useLoad(() => get('/api/payments'));
  const [tab, setTab] = useState('borrowing');
  if (deals.loading || payments.loading) return <Loading />;
  const { rentals, sales } = deals.data;
  const lists = {
    borrowing: rentals.filter((r) => !r.iAmOwner),
    lending: rentals.filter((r) => r.iAmOwner),
    buying: sales.filter((s) => !s.iAmSeller),
    selling: sales.filter((s) => s.iAmSeller),
  };

  return (
    <>
      <div className="page-head">
        <div><h1>My deals</h1><p>Bookings, loans and sales agreed through offers. Open one for its QR code, payments and review.</p></div>
      </div>
      <div className="tabs">
        {TABS.map(([key, text]) => (
          <button key={key} className={tab === key ? 'on' : ''} onClick={() => setTab(key)}>
            {text} ({key === 'payments' ? payments.data.length : lists[key].length})
          </button>
        ))}
      </div>
      {tab === 'borrowing' && <DealTable empty="You have not rented or borrowed anything yet.">{lists.borrowing.map((r) => <RentalRow key={r.id} r={r} />)}</DealTable>}
      {tab === 'lending' && <DealTable empty="Nothing lent out yet.">{lists.lending.map((r) => <RentalRow key={r.id} r={r} />)}</DealTable>}
      {tab === 'buying' && <DealTable empty="No purchases yet.">{lists.buying.map((s) => <SaleRow key={s.id} s={s} />)}</DealTable>}
      {tab === 'selling' && <DealTable empty="No sales yet.">{lists.selling.map((s) => <SaleRow key={s.id} s={s} />)}</DealTable>}
      {tab === 'payments' && (
        <>
          <p className="faint" style={{ marginBottom: 10 }}>
            Payments are simulated records that keep both sides in sync. No money moves through LendLoop.
          </p>
          <PaymentsTable payments={payments.data} showParties />
        </>
      )}
    </>
  );
}
