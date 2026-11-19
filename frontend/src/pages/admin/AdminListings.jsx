import { useState } from 'react';
import { Link } from 'react-router-dom';
import { Ban, RotateCcw, Search } from 'lucide-react';
import { get, post } from '../../api.js';
import { date, priceText, typeLabel } from '../../format.js';
import { Loading, ReasonDialog, Status, useLoad } from '../../components/ui.jsx';

/** Every listing with moderation: remove (with a reason the owner sees) or restore. */
export default function AdminListings() {
  const { data, loading, reload } = useLoad(() => get('/api/admin/listings'));
  const [q, setQ] = useState('');
  const [status, setStatus] = useState('');
  const [dialog, setDialog] = useState(null);
  if (loading) return <Loading />;

  const term = q.trim().toLowerCase();
  const rows = data.filter((l) => (!status || l.status === status)
    && (!term || l.title.toLowerCase().includes(term) || l.owner.name.toLowerCase().includes(term)));
  const statuses = [...new Set(data.map((l) => l.status))];

  return (
    <>
      <div className="page-head">
        <div><h1>Listings</h1><p>{data.length} listings in total</p></div>
        <div className="row">
          <select className="input" style={{ width: 170 }} value={status} onChange={(e) => setStatus(e.target.value)}>
            <option value="">Any status</option>
            {statuses.map((s) => <option key={s} value={s}>{s.toLowerCase()}</option>)}
          </select>
          <div className="input-icon" style={{ width: 260 }}>
            <Search size={16} />
            <input className="input" placeholder="Title or owner" value={q} onChange={(e) => setQ(e.target.value)} />
          </div>
        </div>
      </div>
      <div className="card table-wrap">
        <table className="table">
          <thead><tr><th>Listing</th><th>Owner</th><th>Type</th><th>Price</th><th>Status</th><th className="right">Views</th><th>Listed</th><th /></tr></thead>
          <tbody>
            {rows.map((l) => (
              <tr key={l.id}>
                <td><Link to={`/listings/${l.id}`} className="strong">{l.title}</Link><div className="faint">{l.category.name}</div></td>
                <td className="small">{l.owner.name}</td>
                <td className="small">{typeLabel[l.type]}</td>
                <td className="small">{priceText(l)}</td>
                <td><Status value={l.status} /></td>
                <td className="right num">{l.views}</td>
                <td className="faint">{date(l.createdAt)}</td>
                <td>
                  {l.status === 'REMOVED' ? (
                    <button className="btn ghost sm" onClick={() => setDialog({ type: 'restore', l })}><RotateCcw size={14} /> Restore</button>
                  ) : !['SOLD', 'DELETED'].includes(l.status) && (
                    <button className="btn danger-soft sm" onClick={() => setDialog({ type: 'remove', l })}><Ban size={14} /> Remove</button>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      {dialog?.type === 'remove' && (
        <ReasonDialog title="Remove listing" confirm="Remove listing" danger
                      description={`"${dialog.l.title}" disappears from Explore, pending offers are cancelled and ${dialog.l.owner.name} sees your reason.`}
                      onSubmit={(reason) => post(`/api/admin/listings/${dialog.l.id}/remove`, { reason }).then(reload)} onClose={() => setDialog(null)} />
      )}
      {dialog?.type === 'restore' && (
        <ReasonDialog title="Restore listing" confirm="Restore"
                      onSubmit={(reason) => post(`/api/admin/listings/${dialog.l.id}/restore`, { reason }).then(reload)} onClose={() => setDialog(null)} />
      )}
    </>
  );
}
