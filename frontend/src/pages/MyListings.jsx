import { useState } from 'react';
import { Link } from 'react-router-dom';
import { Package, Plus } from 'lucide-react';
import { get } from '../api.js';
import ListingCard from '../components/ListingCard.jsx';
import { Empty, Loading, useLoad } from '../components/ui.jsx';

const TABS = [
  ['ALL', 'All'],
  ['AVAILABLE', 'Live'],
  ['RESERVED', 'Reserved'],
  ['PAUSED', 'Paused'],
  ['EXPIRED', 'Expired'],
  ['SOLD', 'Sold'],
  ['REMOVED', 'Removed'],
];

/** The student's own listings grouped by status. Open a listing to edit, pause, renew or delete it. */
export default function MyListings() {
  const { data, loading } = useLoad(() => get('/api/listings/mine'));
  const [tab, setTab] = useState('ALL');
  if (loading) return <Loading />;
  const shown = tab === 'ALL' ? data : data.filter((l) => l.status === tab);
  return (
    <>
      <div className="page-head">
        <div><h1>My listings</h1><p>Open a listing to edit it, pause it, renew it or block dates.</p></div>
        <Link to="/listings/new" className="btn primary"><Plus size={17} /> New listing</Link>
      </div>
      <div className="tabs">
        {TABS.map(([value, text]) => {
          const count = value === 'ALL' ? data.length : data.filter((l) => l.status === value).length;
          if (value !== 'ALL' && count === 0) return null;
          return <button key={value} className={tab === value ? 'on' : ''} onClick={() => setTab(value)}>{text} ({count})</button>;
        })}
      </div>
      {shown.length === 0 ? (
        <div className="card"><Empty icon={Package} title="No listings here">Everything you list appears on this page.</Empty></div>
      ) : (
        <div className="grid cards">{shown.map((l) => <ListingCard key={l.id} item={{ ...l, saved: undefined }} showStatus />)}</div>
      )}
    </>
  );
}
