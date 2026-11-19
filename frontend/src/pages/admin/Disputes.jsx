import { useState } from 'react';
import { Gavel } from 'lucide-react';
import { get } from '../../api.js';
import { Empty, Loading, useLoad } from '../../components/ui.jsx';
import { CaseTable } from '../Cases.jsx';

const OPEN = ['OPEN', 'UNDER_REVIEW', 'AWAITING_INFO'];

/** Complaints and deal disputes, open ones first. */
export default function Disputes() {
  const { data, loading } = useLoad(() => get('/api/admin/complaints'));
  const [showClosed, setShowClosed] = useState(false);
  if (loading) return <Loading />;
  const open = data.filter((c) => OPEN.includes(c.status));
  const closed = data.filter((c) => !OPEN.includes(c.status));
  const shown = showClosed ? closed : open;

  return (
    <>
      <div className="page-head">
        <div><h1>Disputes</h1><p>Complaints about listings, deals and accounts.</p></div>
      </div>
      <div className="tabs">
        <button className={!showClosed ? 'on' : ''} onClick={() => setShowClosed(false)}>Open ({open.length})</button>
        <button className={showClosed ? 'on' : ''} onClick={() => setShowClosed(true)}>Closed ({closed.length})</button>
      </div>
      {shown.length === 0 ? <div className="card"><Empty icon={Gavel} title={showClosed ? 'No closed cases' : 'No open cases'} /></div>
        : <CaseTable cases={shown} linkTo={(c) => `/admin/disputes/${c.id}`} showComplainant />}
    </>
  );
}
