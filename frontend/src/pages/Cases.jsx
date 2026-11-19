import { useNavigate } from 'react-router-dom';
import { Flag } from 'lucide-react';
import { get } from '../api.js';
import { date, label } from '../format.js';
import { Empty, Loading, Status, useLoad } from '../components/ui.jsx';

/** Table of complaint cases; used by students (their reports) and admins (all disputes). */
export function CaseTable({ cases, linkTo, showComplainant }) {
  const navigate = useNavigate();
  return (
    <div className="card table-wrap">
      <table className="table">
        <thead>
          <tr><th>Case</th><th>Problem</th>{showComplainant && <th>Reported by</th>}<th>About</th><th>Priority</th><th>Status</th><th>Opened</th></tr>
        </thead>
        <tbody>
          {cases.map((c) => (
            <tr key={c.id} className="clickable" onClick={() => navigate(linkTo(c))}>
              <td className="strong nowrap">{c.caseNumber}</td>
              <td>{label(c.category)}</td>
              {showComplainant && <td>{c.complainant?.name}</td>}
              <td className="small">{c.reportedUser?.name || '-'}{(c.listingTitle || c.dealReference) && <div className="faint">{c.dealReference || c.listingTitle}</div>}</td>
              <td><Status value={c.priority} /></td>
              <td><Status value={c.status} /></td>
              <td className="faint">{date(c.createdAt)}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

export default function Cases() {
  const { data, loading } = useLoad(() => get('/api/complaints/mine'));
  if (loading) return <Loading />;
  return (
    <>
      <div className="page-head">
        <div><h1>My reports</h1><p>Problems you reported. An admin reviews each one and records the decision.</p></div>
      </div>
      {data.length === 0 ? (
        <div className="card"><Empty icon={Flag} title="No reports">Use &ldquo;Report&rdquo; on a listing, deal, chat or profile if something goes wrong.</Empty></div>
      ) : <CaseTable cases={data} linkTo={(c) => `/cases/${c.id}`} />}
    </>
  );
}
