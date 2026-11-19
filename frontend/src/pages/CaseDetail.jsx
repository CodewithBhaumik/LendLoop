import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { FileText, Gavel, ImagePlus, Lock, MessageSquare, Search } from 'lucide-react';
import { api, get, post, protectedImage } from '../api.js';
import { dateTime, label } from '../format.js';
import {
  Avatar, ErrorBox, Field, Loading, Modal, ReasonDialog, Status, useLoad, useToast,
} from '../components/ui.jsx';

/** Evidence photo; uploaded files need the sign-in token, demo files are public. */
function EvidenceImage({ url, privateImage }) {
  const [src, setSrc] = useState(privateImage ? null : url);
  useEffect(() => {
    if (!privateImage) return undefined;
    let objectUrl;
    protectedImage(url).then((u) => { objectUrl = u; setSrc(u); }).catch(() => setSrc(null));
    return () => objectUrl && URL.revokeObjectURL(objectUrl);
  }, [url, privateImage]);
  if (!src) return <div className="spinner" />;
  return <a href={src} target="_blank" rel="noreferrer"><img src={src} alt="Evidence" style={{ maxHeight: 220, borderRadius: 10, border: '1px solid var(--border)' }} /></a>;
}

function AddEvidence({ id, onDone }) {
  const [statement, setStatement] = useState('');
  const [image, setImage] = useState(null);
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);
  const toast = useToast();
  const submit = async (e) => {
    e.preventDefault();
    setBusy(true);
    setError(null);
    const form = new FormData();
    if (statement.trim()) form.append('statement', statement.trim());
    if (image) form.append('image', image);
    try {
      await api(`/api/complaints/${id}/evidence`, { method: 'POST', form });
      setStatement('');
      setImage(null);
      e.target.reset();
      toast('Added to the case');
      onDone();
    } catch (err) {
      setError(err);
    } finally {
      setBusy(false);
    }
  };
  return (
    <form className="card pad stack" onSubmit={submit}>
      <h3 className="row"><ImagePlus size={17} /> Add information</h3>
      <ErrorBox error={error} />
      <textarea className="input" rows={3} maxLength={1000} placeholder="Your statement..." value={statement} onChange={(e) => setStatement(e.target.value)} />
      <input className="input" type="file" accept="image/*" onChange={(e) => setImage(e.target.files[0])} />
      <button className="btn primary" style={{ width: 'fit-content' }} disabled={busy || (!statement.trim() && !image)}>Add to case</button>
    </form>
  );
}

function ResolveDialog({ c, onClose, onDone }) {
  const [outcome, setOutcome] = useState('UPHELD');
  const [notes, setNotes] = useState('');
  const [refund, setRefund] = useState(false);
  const [error, setError] = useState(null);
  const submit = async () => {
    setError(null);
    try {
      await post(`/api/admin/complaints/${c.id}/resolve`, { outcome, notes, refundDeduction: outcome === 'UPHELD' && refund });
      onDone();
      onClose();
    } catch (e) {
      setError(e);
    }
  };
  return (
    <Modal title={`Resolve ${c.caseNumber}`} onClose={onClose} footer={<>
      <button className="btn ghost" onClick={onClose}>Back</button>
      <button className="btn primary" disabled={notes.trim().length < 10} onClick={submit}>Record decision</button>
    </>}>
      <div className="stack">
        <ErrorBox error={error} />
        <div className="segmented">
          <button className={outcome === 'UPHELD' ? 'on' : ''} onClick={() => setOutcome('UPHELD')}>Upheld</button>
          <button className={outcome === 'NOT_UPHELD' ? 'on' : ''} onClick={() => setOutcome('NOT_UPHELD')}>Not upheld</button>
        </div>
        {c.rentalId && outcome === 'UPHELD' && (
          <label className="check"><input type="checkbox" checked={refund} onChange={(e) => setRefund(e.target.checked)} /> Refund the disputed deposit deduction to the renter</label>
        )}
        <Field label="Decision notes" hint="At least 10 characters. Both students see this, and it is recorded in the audit log.">
          <textarea className="input" rows={4} value={notes} onChange={(e) => setNotes(e.target.value)} />
        </Field>
      </div>
    </Modal>
  );
}

/** One case: details, evidence and decision history. Admins also get the case actions. */
export default function CaseDetail({ admin }) {
  const { id } = useParams();
  const base = admin ? `/api/admin/complaints/${id}` : `/api/complaints/${id}`;
  const { data, loading, error, reload } = useLoad(() => get(base), [base]);
  const [dialog, setDialog] = useState(null);
  const toast = useToast();
  if (loading) return <Loading />;
  if (error) return <ErrorBox error={error} />;
  const c = data.complaint;
  const open = ['OPEN', 'UNDER_REVIEW', 'AWAITING_INFO'].includes(c.status);

  return (
    <>
      <div className="page-head">
        <div>
          <div className="faint">{label(c.category)}</div>
          <h1>{c.caseNumber}</h1>
        </div>
        <div className="row"><Status value={c.priority} text={`${c.priority.toLowerCase()} priority`} /><Status value={c.status} /></div>
      </div>
      {admin && open && (
        <div className="card pad row" style={{ marginBottom: 18 }}>
          <Gavel size={18} color="var(--primary)" />
          <span className="muted">Review the evidence, then record a decision. Every step is logged.</span>
          <div className="row" style={{ marginLeft: 'auto' }}>
            {c.status === 'OPEN' && <button className="btn secondary sm" onClick={() => post(`/api/admin/complaints/${c.id}/review`).then(() => { toast('Case under review'); reload(); }).catch((e) => toast(e.message, 'error'))}><Search size={14} /> Start review</button>}
            <button className="btn secondary sm" onClick={() => setDialog('info')}><MessageSquare size={14} /> Ask for information</button>
            <button className="btn primary sm" onClick={() => setDialog('resolve')}>Resolve</button>
            <button className="btn ghost sm" onClick={() => setDialog('dismiss')}>Dismiss</button>
          </div>
        </div>
      )}

      <div className="split">
        <div className="stack lg">
          <div className="card pad stack">
            <h3 className="row"><FileText size={17} /> What was reported</h3>
            <p style={{ whiteSpace: 'pre-wrap' }}>{c.description}</p>
            <dl className="kv">
              <dt>Reported by</dt><dd>{c.complainant?.name}</dd>
              {c.reportedUser && <><dt>About</dt><dd>{admin ? <Link to={`/admin/trust/${c.reportedUser.id}`}>{c.reportedUser.name}</Link> : c.reportedUser.name}</dd></>}
              {c.listingId && <><dt>Listing</dt><dd><Link to={`/listings/${c.listingId}`}>{c.listingTitle}</Link></dd></>}
              {c.rentalId && <><dt>Deal</dt><dd><Link to={`/deals/rental/${c.rentalId}`}>{c.dealReference}</Link></dd></>}
              {c.saleId && <><dt>Deal</dt><dd><Link to={`/deals/sale/${c.saleId}`}>{c.dealReference}</Link></dd></>}
              <dt>Opened</dt><dd>{dateTime(c.createdAt)}</dd>
              {c.assignedAdmin && <><dt>Handled by</dt><dd>{c.assignedAdmin}</dd></>}
            </dl>
          </div>

          {c.outcome && (
            <div className={`banner ${c.outcome === 'UPHELD' ? 'success' : ''}`}>
              <Gavel size={18} />
              <span><strong>{c.outcome === 'UPHELD' ? 'Upheld' : 'Not upheld'}</strong>{c.resolutionNotes && `: ${c.resolutionNotes}`}</span>
            </div>
          )}
          {c.status === 'DISMISSED' && <div className="banner"><Gavel size={18} /> Dismissed{c.resolutionNotes && `: ${c.resolutionNotes}`}</div>}

          <div className="card">
            <div className="card-head"><h3>Evidence and statements</h3></div>
            <div className="card-body stack">
              {data.evidence.length === 0 && <p className="faint">Nothing added yet.</p>}
              {data.evidence.map((e) => (
                <div key={e.id} className="row" style={{ alignItems: 'flex-start', flexWrap: 'nowrap' }}>
                  <Avatar name={e.uploadedBy.name} url={e.uploadedBy.avatarUrl} size={30} />
                  <div className="stack" style={{ gap: 6 }}>
                    <div><strong>{e.uploadedBy.name}</strong> <span className="faint">{dateTime(e.createdAt)}</span></div>
                    {e.statement && <p>{e.statement}</p>}
                    {e.imageUrl && <EvidenceImage url={e.imageUrl} privateImage={e.privateImage} />}
                  </div>
                </div>
              ))}
            </div>
          </div>
          {!admin && data.canAddEvidence && <AddEvidence id={c.id} onDone={reload} />}
        </div>

        <div className="card">
          <div className="card-head"><h3 className="row"><Lock size={16} /> Case history</h3></div>
          <div className="card-body stack">
            {data.history.length === 0 && <p className="faint">No admin actions yet.</p>}
            {data.history.map((h) => (
              <div key={h.id}>
                <div className="strong small">{label(h.action)}</div>
                <div className="faint">{h.admin?.name} &middot; {dateTime(h.createdAt)}</div>
                {h.reason && <p className="small" style={{ marginTop: 2 }}>{h.reason}</p>}
              </div>
            ))}
          </div>
        </div>
      </div>

      {dialog === 'info' && (
        <ReasonDialog title="Ask for more information" confirm="Send request" description="Both students are notified and can add statements or photos."
                      onSubmit={(text) => post(`/api/admin/complaints/${c.id}/request-info`, { text }).then(reload)} onClose={() => setDialog(null)} />
      )}
      {dialog === 'dismiss' && (
        <ReasonDialog title="Dismiss this case" confirm="Dismiss case" danger description="Use this for duplicates or reports without a real problem."
                      onSubmit={(text) => post(`/api/admin/complaints/${c.id}/dismiss`, { text }).then(reload)} onClose={() => setDialog(null)} />
      )}
      {dialog === 'resolve' && <ResolveDialog c={c} onClose={() => setDialog(null)} onDone={reload} />}
    </>
  );
}
