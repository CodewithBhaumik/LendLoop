import { useState } from 'react';
import { Link } from 'react-router-dom';
import { BadgeCheck, Search, ShieldCheck, UserCog, UserX } from 'lucide-react';
import { get, post } from '../../api.js';
import { date } from '../../format.js';
import { Badge, Loading, ReasonDialog, Status, useLoad } from '../../components/ui.jsx';

const FILTERS = [
  ['ALL', 'All'],
  ['PENDING', 'Awaiting verification'],
  ['SUSPENDED', 'Suspended'],
  ['ADMIN', 'Admins'],
];

/** Every account: verification decisions and roles. Trust & Safety actions live on the review page. */
export default function AdminUsers() {
  const { data, loading, reload } = useLoad(() => get('/api/admin/users'));
  const [q, setQ] = useState('');
  const [filter, setFilter] = useState('ALL');
  const [dialog, setDialog] = useState(null);
  if (loading) return <Loading />;

  const term = q.trim().toLowerCase();
  const rows = data.filter((u) => {
    if (filter === 'PENDING' && u.verificationStatus !== 'PENDING') return false;
    if (filter === 'SUSPENDED' && u.status !== 'SUSPENDED') return false;
    if (filter === 'ADMIN' && u.role !== 'ADMIN') return false;
    return !term || [u.name, u.email, u.rollNumber, u.department].some((v) => v && v.toLowerCase().includes(term));
  });

  return (
    <>
      <div className="page-head">
        <div><h1>Students</h1><p>{data.filter((u) => u.role === 'STUDENT').length} student accounts</p></div>
        <div className="input-icon" style={{ width: 300 }}>
          <Search size={16} />
          <input className="input" placeholder="Name, e-mail or roll number" value={q} onChange={(e) => setQ(e.target.value)} />
        </div>
      </div>
      <div className="tabs">
        {FILTERS.map(([key, text]) => <button key={key} className={filter === key ? 'on' : ''} onClick={() => setFilter(key)}>{text}</button>)}
      </div>
      <div className="card table-wrap">
        <table className="table">
          <thead><tr><th>Name</th><th>Roll number</th><th>Department</th><th>Verification</th><th>Standing</th><th className="right">Deals</th><th>Joined</th><th /></tr></thead>
          <tbody>
            {rows.map((u) => (
              <tr key={u.id}>
                <td>
                  <div className="strong row" style={{ gap: 5 }}>{u.name}{u.demo && <Badge>demo</Badge>}{u.role === 'ADMIN' && <Badge kind="dark">admin</Badge>}</div>
                  <div className="faint">{u.email}</div>
                </td>
                <td className="small">{u.rollNumber || '-'}</td>
                <td className="small">{u.department || '-'}{u.year && <div className="faint">Year {u.year}</div>}</td>
                <td><Status value={u.verificationStatus} /></td>
                <td>
                  {u.status === 'SUSPENDED' ? <Status value="SUSPENDED" /> : <Status value={u.trustCategory} />}
                  {u.riskScore > 0 && <div className="faint">risk score {u.riskScore}</div>}
                </td>
                <td className="right num">{u.completedDeals}</td>
                <td className="faint">{date(u.createdAt)}</td>
                <td>
                  <div className="row end" style={{ flexWrap: 'nowrap' }}>
                    {u.verificationStatus === 'PENDING' && u.role === 'STUDENT' && (
                      <>
                        <button className="btn soft sm" title="Verify manually" onClick={() => setDialog({ type: 'verify', u })}><BadgeCheck size={14} /></button>
                        <button className="btn ghost sm" title="Reject verification" onClick={() => setDialog({ type: 'reject', u })}><UserX size={14} /></button>
                      </>
                    )}
                    {u.role === 'STUDENT' && <Link className="btn ghost sm" title="Trust & Safety review" to={`/admin/trust/${u.id}`}><ShieldCheck size={14} /></Link>}
                    <button className="btn ghost sm" title="Change role" onClick={() => setDialog({ type: 'role', u })}><UserCog size={14} /></button>
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {dialog?.type === 'verify' && (
        <ReasonDialog title={`Verify ${dialog.u.name}`} confirm="Verify student"
                      description="Use this when the student showed their college ID in person and the e-mail code cannot be used."
                      onSubmit={(reason) => post(`/api/admin/users/${dialog.u.id}/verify`, { reason }).then(reload)} onClose={() => setDialog(null)} />
      )}
      {dialog?.type === 'reject' && (
        <ReasonDialog title={`Reject verification of ${dialog.u.name}`} confirm="Reject" danger
                      description="The student is told the reason and cannot trade until an admin verifies them."
                      onSubmit={(reason) => post(`/api/admin/users/${dialog.u.id}/reject-verification`, { reason }).then(reload)} onClose={() => setDialog(null)} />
      )}
      {dialog?.type === 'role' && (
        <ReasonDialog title={`Change role of ${dialog.u.name}`} confirm={dialog.u.role === 'ADMIN' ? 'Make student' : 'Make admin'} danger={dialog.u.role === 'STUDENT'}
                      description={dialog.u.role === 'ADMIN' ? 'This removes admin access.' : 'Admins can see every account and take moderation decisions.'}
                      onSubmit={(reason) => post(`/api/admin/users/${dialog.u.id}/role`, { role: dialog.u.role === 'ADMIN' ? 'STUDENT' : 'ADMIN', reason }).then(reload)}
                      onClose={() => setDialog(null)} />
      )}
    </>
  );
}
