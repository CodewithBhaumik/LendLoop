import { Heart } from 'lucide-react';
import { Link } from 'react-router-dom';
import { get } from '../api.js';
import ListingCard from '../components/ListingCard.jsx';
import { Empty, Loading, useLoad } from '../components/ui.jsx';

/** The student's wishlist. Saving a listing also turns on price-drop alerts. */
export default function Saved() {
  const { data, loading } = useLoad(() => get('/api/listings/saved'));
  return (
    <>
      <div className="page-head">
        <div>
          <h1>Saved</h1>
          <p>Listings you are keeping an eye on. We will tell you when a price drops.</p>
        </div>
      </div>
      {loading ? <Loading /> : data.length === 0 ? (
        <div className="card"><Empty icon={Heart} title="Nothing saved yet">Tap the heart on any listing. <Link to="/explore">Explore listings</Link></Empty></div>
      ) : (
        <div className="grid cards">{data.map((i) => <ListingCard key={i.id} item={i} showStatus />)}</div>
      )}
    </>
  );
}
