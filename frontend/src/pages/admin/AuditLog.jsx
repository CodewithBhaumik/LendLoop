import { useState } from 'react';
import { Link } from 'react-router-dom';
import { Lock, Search } from 'lucide-react';
import { get } from '../../api.js';
import { dateTime, label } from '../../format.js';
import { Loading, useLoad } from '../../components/ui.jsx';

/** Append-only record of every admin decision (the database rejects edits and deletes). */
export default function AuditLog() {
  const { data, loading } = useLoad(() => get('/api/admin/audit'));
  const [q, setQ] = useState('');
  if (loading) return <Loading />;
  const term = q.trim().toLowerCase();
  const rows = data.filter((a) => !term || [a.action, a.reason, a.details, a.admin?.name, a.target?.name, a.listingTitle]
    .some((v) => v && v.toLowerCase().includes(term)));

  return (
    <>
      <div className="page-head">
        <div><h1 className="row"><Lock size={20} /> Audit log</h1><p>Every admin decision with its reason. Entries cannot be edited or deleted.</p></div>
        <div className="input-icon" style={{ width: 280 }}>
          <Search size={16} />
          <input className="input" placeholder="Search decisions" value={q} onChange={(e) => setQ(e.target.value)} />
        </div>
      </div>
      <div className="card table-wrap">
        <table className="table">
          <thead><tr><th>When</th><th>Admin</th><th>Decision</th><th>About</th><th>Reason</th></tr></thead>
          <tbody>
            {rows.map((a) => (
              <tr key={a.id}>
                <td className="faint" style={{ whiteSpace: 'nowrap' }}>{dateTime(a.createdAt)}</td>
                <td className="small">{a.admin?.name}</td>
                <td className="strong small">{label(a.action)}</td>
                <td className="small">
                  {a.target && <Link to={`/admin/trust/${a.target.id}`}>{a.target.name}</Link>}
                  {a.listingId && <div><Link to={`/listings/${a.listingId}`} className="faint">{a.listingTitle}</Link></div>}
                  {a.complaintId && <div><Link to={`/admin/disputes/${a.complaintId}`} className="faint">case #{a.complaintId}</Link></div>}
                </td>
                <td className="small">{a.reason}{a.details && <div className="faint">{a.details}</div>}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </>
  );
}
