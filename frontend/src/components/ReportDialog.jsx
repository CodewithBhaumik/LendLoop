import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { api, multipart } from '../api.js';
import { ErrorBox, Field, Modal, useToast } from './ui.jsx';

const CATEGORIES = [
  ['FAKE_LISTING', 'Fake listing'],
  ['MISLEADING_DESCRIPTION', 'Misleading description'],
  ['NON_RETURN', 'Rented item not returned'],
  ['DAMAGED_ITEM', 'Item returned damaged'],
  ['PAYMENT_DISPUTE', 'Payment or deposit dispute'],
  ['FRAUDULENT_ACCOUNT', 'Fraudulent account'],
  ['HARASSMENT', 'Harassment or inappropriate messages'],
  ['OTHER', 'Something else'],
];

/** These need a link to the rental or sale, so they are offered only on deal pages. */
const DEAL_PROBLEMS = ['NON_RETURN', 'DAMAGED_ITEM', 'PAYMENT_DISPUTE'];

/**
 * Report a problem. `target` links the case to a listing, deal, conversation or student, e.g.
 * { listingId } or { rentalId }. Deal problems (non-return, damage, payment) need a deal link.
 */
export default function ReportDialog({ target, onClose, dealCategories }) {
  const navigate = useNavigate();
  const toast = useToast();
  const isDealProblem = ([c]) => DEAL_PROBLEMS.includes(c);
  const options = dealCategories
    ? [...CATEGORIES.filter(isDealProblem), ...CATEGORIES.filter((c) => !isDealProblem(c))]
    : CATEGORIES.filter((c) => !isDealProblem(c));
  const [category, setCategory] = useState(options[0][0]);
  const [description, setDescription] = useState('');
  const [images, setImages] = useState([]);
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);

  const submit = async () => {
    setBusy(true);
    setError(null);
    try {
      const res = await api('/api/complaints', {
        method: 'POST',
        form: multipart('complaint', { category, description, ...target }, { images }),
      });
      toast('Report sent. An admin will review it.');
      onClose();
      navigate(`/cases/${res.id}`);
    } catch (e) {
      setError(e);
    } finally {
      setBusy(false);
    }
  };

  return (
    <Modal title="Report a problem" onClose={onClose} footer={<>
      <button className="btn ghost" onClick={onClose}>Cancel</button>
      <button className="btn danger" disabled={busy || description.trim().length < 20} onClick={submit}>Send report</button>
    </>}>
      <div className="stack">
        <p className="muted">An admin reviews every report. Nothing happens to the other student automatically.</p>
        <ErrorBox error={error} />
        <Field label="What happened?">
          <select className="input" value={category} onChange={(e) => setCategory(e.target.value)}>
            {options.map(([value, text]) => <option key={value} value={value}>{text}</option>)}
          </select>
        </Field>
        <Field label="Details" hint="At least 20 characters. Dates, amounts and what was said help the most.">
          <textarea className="input" rows={5} value={description} onChange={(e) => setDescription(e.target.value)} />
        </Field>
        <Field label="Evidence (optional)" hint="Up to 5 photos or screenshots, 10 MB each.">
          <input className="input" type="file" accept="image/*" multiple onChange={(e) => setImages([...e.target.files].slice(0, 5))} />
        </Field>
      </div>
    </Modal>
  );
}
