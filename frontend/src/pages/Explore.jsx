import { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { Bike, Gift, Repeat, Search, SlidersHorizontal, Tag } from 'lucide-react';
import { get, query } from '../api.js';
import { useAuth } from '../auth.jsx';
import ListingCard from '../components/ListingCard.jsx';
import { Empty, ErrorBox, Loading } from '../components/ui.jsx';

const TYPES = [
  { value: '', text: 'All', icon: Search },
  { value: 'RENT', text: 'For rent', icon: Repeat },
  { value: 'SALE', text: 'For sale', icon: Tag },
  { value: 'FREE', text: 'Free to borrow', icon: Gift },
];

/** Search and filter every live listing on campus. */
export default function Explore() {
  const { meta } = useAuth();
  const [params, setParams] = useSearchParams();
  const [items, setItems] = useState([]);
  const [page, setPage] = useState(0);
  const [total, setTotal] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [showFilters, setShowFilters] = useState(false);

  const f = {
    q: params.get('q') || '', type: params.get('type') || '', categoryId: params.get('categoryId') || '',
    locationId: params.get('locationId') || '', maxPrice: params.get('maxPrice') || '', condition: params.get('condition') || '',
    availableNow: params.get('availableNow') === 'true', verifiedOnly: params.get('verifiedOnly') === 'true',
    negotiableOnly: params.get('negotiableOnly') === 'true', sort: params.get('sort') || 'NEWEST',
  };
  const update = (changes) => {
    const next = { ...f, ...changes };
    const clean = {};
    Object.entries(next).forEach(([k, v]) => { if (v && v !== 'NEWEST') clean[k] = String(v); });
    setParams(clean);
  };

  const key = params.toString();
  useEffect(() => {
    setLoading(true);
    setError(null);
    get(`/api/listings${query({ ...f, page: 0, size: 24 })}`)
      .then((res) => { setItems(res.items); setTotal(res.total); setPage(0); })
      .catch(setError)
      .finally(() => setLoading(false));
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [key]);

  const loadMore = async () => {
    const res = await get(`/api/listings${query({ ...f, page: page + 1, size: 24 })}`);
    setItems([...items, ...res.items]);
    setPage(page + 1);
  };

  return (
    <>
      <div className="page-head">
        <div>
          <h1>Explore</h1>
          <p>{total} listing{total === 1 ? '' : 's'} from students on campus</p>
        </div>
        <div className="row">
          <select className="input" style={{ width: 200 }} value={f.sort} onChange={(e) => update({ sort: e.target.value })}>
            <option value="NEWEST">Newest first</option>
            <option value="PRICE_LOW">Price: low to high</option>
            <option value="PRICE_HIGH">Price: high to low</option>
          </select>
          <button className={`btn ${showFilters ? 'soft' : 'secondary'}`} onClick={() => setShowFilters(!showFilters)}>
            <SlidersHorizontal size={16} /> Filters
          </button>
        </div>
      </div>

      <div className="row" style={{ marginBottom: 16 }}>
        <div className="segmented">
          {TYPES.map((t) => (
            <button key={t.value} className={f.type === t.value ? 'on' : ''} onClick={() => update({ type: t.value })}>
              <t.icon size={15} /> {t.text}
            </button>
          ))}
        </div>
        {f.q && <span className="badge primary">Search: {f.q} <button className="btn ghost sm" style={{ padding: 0 }} onClick={() => update({ q: '' })}>&times;</button></span>}
      </div>

      {showFilters && (
        <div className="card pad" style={{ marginBottom: 18 }}>
          <div className="grid" style={{ gridTemplateColumns: 'repeat(auto-fill, minmax(190px, 1fr))' }}>
            <select className="input" value={f.categoryId} onChange={(e) => update({ categoryId: e.target.value })}>
              <option value="">All categories</option>
              {meta?.categories.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
            </select>
            <select className="input" value={f.locationId} onChange={(e) => update({ locationId: e.target.value })}>
              <option value="">Anywhere on campus</option>
              {meta?.locations.map((l) => <option key={l.id} value={l.id}>{l.name}</option>)}
            </select>
            <select className="input" value={f.condition} onChange={(e) => update({ condition: e.target.value })}>
              <option value="">Any condition</option>
              <option value="NEW">New</option>
              <option value="LIKE_NEW">Like new</option>
              <option value="GOOD">Good</option>
              <option value="FAIR">Fair</option>
            </select>
            <input className="input" type="number" min="0" placeholder={f.type === 'RENT' ? 'Max rent per day (₹)' : 'Max price (₹)'}
                   value={f.maxPrice} onChange={(e) => update({ maxPrice: e.target.value })} />
          </div>
          <div className="row" style={{ marginTop: 14, gap: 18 }}>
            <label className="check"><input type="checkbox" checked={f.availableNow} onChange={(e) => update({ availableNow: e.target.checked })} /> Available today</label>
            <label className="check"><input type="checkbox" checked={f.verifiedOnly} onChange={(e) => update({ verifiedOnly: e.target.checked })} /> Verified students only</label>
            <label className="check"><input type="checkbox" checked={f.negotiableOnly} onChange={(e) => update({ negotiableOnly: e.target.checked })} /> Open to offers</label>
            <button className="btn ghost sm" onClick={() => setParams({})}>Clear all</button>
          </div>
        </div>
      )}

      <ErrorBox error={error} />
      {loading ? <Loading /> : items.length === 0 ? (
        <div className="card"><Empty icon={Bike} title="Nothing matches yet">Try fewer filters, or check back soon.</Empty></div>
      ) : (
        <>
          <div className="grid cards">{items.map((i) => <ListingCard key={i.id} item={i} />)}</div>
          {items.length < total && (
            <div className="row" style={{ justifyContent: 'center', marginTop: 22 }}>
              <button className="btn secondary" onClick={loadMore}>Load more</button>
            </div>
          )}
        </>
      )}
    </>
  );
}
