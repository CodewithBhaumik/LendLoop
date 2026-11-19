import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Info, Radar, ShieldCheck } from 'lucide-react';
import { get, post } from '../../api.js';
import { ago, label } from '../../format.js';
import { Avatar, Empty, Loading, Status, useAction, useLoad, useToast } from '../../components/ui.jsx';

/**
 * Accounts with risk signals, highest priority first. Signals only decide the order in which
 * admins look; every decision is taken by a person and logged.
 */
export default function TrustQueue() {
  const navigate = useNavigate();
  const toast = useToast();
  const [attentionOnly, setAttentionOnly] = useState(true);
  const { data, loading, reload } = useLoad(() => get(`/api/admin/trust/accounts?attentionOnly=${attentionOnly}`), [attentionOnly]);
  const [run, busy] = useAction();

  const scan = async () => {
    const r = await run(() => post('/api/admin/trust/scan'));
    if (r) {
      toast(`Scan finished: ${r.raised} new signals, ${r.updated} updated, ${r.cleared} cleared. ${r.accountsWithSignals} accounts have signals.`);
      reload();
    }
  };

  return (
    <>
      <div className="page-head">
        <div><h1>Trust &amp; Safety</h1><p>Accounts whose activity needs a human look.</p></div>
        <div className="row">
          <label className="check"><input type="checkbox" checked={attentionOnly} onChange={(e) => setAttentionOnly(e.target.checked)} /> Only accounts needing attention</label>
          <button className="btn primary" disabled={busy} onClick={scan}><Radar size={16} /> Scan now</button>
        </div>
      </div>
      <div className="banner">
        <Info size={18} />
        <span>Risk signals prioritise review; they are not a verdict. Read the evidence and record a reason before acting. Nobody is labelled automatically.</span>
      </div>
      {loading ? <Loading /> : data.length === 0 ? (
        <div className="card"><Empty icon={ShieldCheck} title="Nothing needs review">Run a scan to refresh the signals.</Empty></div>
      ) : (
        <div className="card table-wrap">
          <table className="table">
            <thead><tr><th>Student</th><th>Priority</th><th>Why it is in the queue</th><th>Standing</th><th>Last decision</th></tr></thead>
            <tbody>
              {data.map((a) => (
                <tr key={a.userId} className="clickable" onClick={() => navigate(`/admin/trust/${a.userId}`)}>
                  <td>
                    <div className="row" style={{ flexWrap: 'nowrap' }}>
                      <Avatar name={a.name} url={a.avatarUrl} size={30} />
                      <div><div className="strong">{a.name}</div><div className="faint">{a.rollNumber} &middot; {a.department}</div></div>
                    </div>
                  </td>
                  <td><Status value={a.priority} /><div className="faint">score {a.score}</div></td>
                  <td className="small">{a.reasons.length ? a.reasons.join(' · ') : <span className="faint">no open signals</span>}</td>
                  <td>{a.status === 'SUSPENDED' ? <Status value="SUSPENDED" /> : <Status value={a.trustCategory} />}</td>
                  <td className="small">{a.lastAction ? <>{label(a.lastAction.action)}<div className="faint">{ago(a.lastAction.createdAt)}</div></> : <span className="faint">none</span>}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </>
  );
}
