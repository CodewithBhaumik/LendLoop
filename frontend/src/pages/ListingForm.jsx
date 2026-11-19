import { useEffect, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { Gift, ImagePlus, Repeat, Tag } from 'lucide-react';
import { api, get, multipart } from '../api.js';
import { useAuth } from '../auth.jsx';
import { inr } from '../format.js';
import { ErrorBox, Field, Loading, useToast } from '../components/ui.jsx';

const TYPES = [
  { value: 'RENT', icon: Repeat, title: 'Rent it out', text: 'Earn per day or week, with a refundable deposit.' },
  { value: 'SALE', icon: Tag, title: 'Sell it', text: 'Fixed price or open to offers.' },
  { value: 'FREE', icon: Gift, title: 'Lend for free', text: 'Help a fellow student; it comes back to you.' },
];

const EMPTY = {
  type: 'RENT', title: '', description: '', categoryId: '', condition: 'GOOD', salePrice: '', rentDaily: '', rentWeekly: '',
  securityDeposit: '', lateFeeDaily: '', minDays: 1, maxDays: 7, negotiable: true, pickupLocationId: '', pickupNote: '', terms: '',
};

/** Create or edit a listing. The same rules are checked again by the server. */
export default function ListingForm() {
  const { id } = useParams();
  const { meta, me } = useAuth();
  const navigate = useNavigate();
  const toast = useToast();
  const [form, setForm] = useState({ ...EMPTY, pickupLocationId: me.hostelId || '' });
  const [image, setImage] = useState(null);
  const [preview, setPreview] = useState(null);
  const [removeImage, setRemoveImage] = useState(false);
  const [loading, setLoading] = useState(Boolean(id));
  const [error, setError] = useState(null);
  const [fields, setFields] = useState({});
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    if (!id) return;
    get(`/api/listings/${id}`).then((l) => {
      const c = l.card;
      setForm({
        type: c.type, title: c.title, description: l.description, categoryId: l.categoryId, condition: c.condition,
        salePrice: c.salePrice ?? '', rentDaily: c.rentDaily ?? '', rentWeekly: c.rentWeekly ?? '',
        securityDeposit: Number(c.deposit) || '', lateFeeDaily: Number(l.lateFeeDaily) || '', minDays: l.minDays, maxDays: l.maxDays,
        negotiable: c.negotiable, pickupLocationId: l.pickupLocationId || '', pickupNote: l.pickupNote || '', terms: l.terms || '',
      });
      setPreview(c.imageUrl);
    }).catch(setError).finally(() => setLoading(false));
  }, [id]);

  const set = (k) => (e) => setForm({ ...form, [k]: e.target.type === 'checkbox' ? e.target.checked : e.target.value });
  const num = (v) => (v === '' || v === null ? null : Number(v));

  const pickImage = (e) => {
    const file = e.target.files[0];
    if (!file) return;
    setImage(file);
    setRemoveImage(false);
    setPreview(URL.createObjectURL(file));
  };

  const submit = async (e) => {
    e.preventDefault();
    setBusy(true);
    setError(null);
    setFields({});
    const body = {
      ...form, categoryId: num(form.categoryId), pickupLocationId: num(form.pickupLocationId), salePrice: num(form.salePrice),
      rentDaily: num(form.rentDaily), rentWeekly: num(form.rentWeekly), securityDeposit: num(form.securityDeposit),
      lateFeeDaily: num(form.lateFeeDaily), minDays: num(form.minDays), maxDays: num(form.maxDays),
    };
    try {
      if (id) {
        await api(`/api/listings/${id}?removeImage=${removeImage}`, { method: 'PUT', form: multipart('listing', body, { image }) });
        toast('Listing updated');
        navigate(`/listings/${id}`);
      } else {
        const res = await api('/api/listings', { method: 'POST', form: multipart('listing', body, { image }) });
        toast('Your listing is live!');
        navigate(`/listings/${res.id}`);
      }
    } catch (err) {
      setError(err);
      setFields(err.fields || {});
      window.scrollTo({ top: 0, behavior: 'smooth' });
    } finally {
      setBusy(false);
    }
  };

  if (loading) return <Loading />;
  const weeklyHint = form.rentDaily ? `Should be less than 7 days at the daily rate (${inr(Number(form.rentDaily) * 7)}).` : 'Optional discount for a full week.';

  return (
    <form onSubmit={submit} style={{ maxWidth: 860 }}>
      <div className="page-head">
        <div><h1>{id ? 'Edit listing' : 'List an item'}</h1><p>Students on campus will see it in Explore.</p></div>
      </div>
      <ErrorBox error={error} />
      <div className="stack lg">
        <div className="card pad stack">
          <h3>How do you want to share it?</h3>
          <div className="choice-cards">
            {TYPES.map((t) => (
              <button type="button" key={t.value} className={`choice-card ${form.type === t.value ? 'on' : ''}`}
                      onClick={() => setForm({ ...form, type: t.value })}>
                <t.icon size={20} color="var(--primary)" />
                <strong>{t.title}</strong>
                <span className="faint">{t.text}</span>
              </button>
            ))}
          </div>
        </div>

        <div className="card pad form-grid">
          <div className="full"><Field label="Title" error={fields.title}>
            <input className="input" value={form.title} onChange={set('title')} maxLength={120} required placeholder="e.g. Casio FX-991EX scientific calculator" />
          </Field></div>
          <div className="full"><Field label="Description" hint="Condition, what is included, any defects." error={fields.description}>
            <textarea className="input" rows={5} value={form.description} onChange={set('description')} maxLength={2000} required />
          </Field></div>
          <Field label="Category" error={fields.categoryId}>
            <select className="input" value={form.categoryId} onChange={set('categoryId')} required>
              <option value="">Select...</option>
              {meta?.categories.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
            </select>
          </Field>
          <Field label="Condition">
            <select className="input" value={form.condition} onChange={set('condition')}>
              <option value="NEW">New</option><option value="LIKE_NEW">Like new</option><option value="GOOD">Good</option><option value="FAIR">Fair</option>
            </select>
          </Field>
        </div>

        <div className="card pad form-grid">
          <h3 className="full">Price and terms</h3>
          {form.type === 'SALE' && (
            <>
              <Field label="Selling price (₹)"><input className="input" type="number" min="1" value={form.salePrice} onChange={set('salePrice')} required /></Field>
              <Field label="Bargaining"><label className="check" style={{ paddingTop: 10 }}><input type="checkbox" checked={form.negotiable} onChange={set('negotiable')} /> Open to offers</label></Field>
            </>
          )}
          {form.type === 'RENT' && (
            <>
              <Field label="Rent per day (₹)"><input className="input" type="number" min="1" value={form.rentDaily} onChange={set('rentDaily')} required /></Field>
              <Field label="Rent per week (₹)" hint={weeklyHint}><input className="input" type="number" min="1" value={form.rentWeekly} onChange={set('rentWeekly')} /></Field>
            </>
          )}
          {form.type !== 'SALE' && (
            <>
              <Field label="Refundable deposit (₹)" hint="Collected at pickup and refunded after the return.">
                <input className="input" type="number" min="0" value={form.securityDeposit} onChange={set('securityDeposit')} />
              </Field>
              <Field label="Late fee per day (₹)" hint="Taken from the deposit if the item comes back late.">
                <input className="input" type="number" min="0" value={form.lateFeeDaily} onChange={set('lateFeeDaily')} />
              </Field>
              <Field label="Minimum days"><input className="input" type="number" min="1" max="60" value={form.minDays} onChange={set('minDays')} /></Field>
              <Field label="Maximum days"><input className="input" type="number" min="1" max="60" value={form.maxDays} onChange={set('maxDays')} /></Field>
            </>
          )}
          {form.type === 'RENT' && (
            <div className="full"><label className="check"><input type="checkbox" checked={form.negotiable} onChange={set('negotiable')} /> Renters can offer a lower total</label></div>
          )}
          <div className="full"><Field label="Terms (optional)" hint="Anything borrowers should know, e.g. 'Handle the lens with care'.">
            <input className="input" value={form.terms} onChange={set('terms')} maxLength={500} />
          </Field></div>
        </div>

        <div className="card pad form-grid">
          <h3 className="full">Handoff and photo</h3>
          <Field label="Pickup place" error={fields.pickupLocationId}>
            <select className="input" value={form.pickupLocationId} onChange={set('pickupLocationId')} required>
              <option value="">Select...</option>
              {meta?.locations.map((l) => <option key={l.id} value={l.id}>{l.name}</option>)}
            </select>
          </Field>
          <Field label="Pickup note (optional)"><input className="input" value={form.pickupNote} onChange={set('pickupNote')} maxLength={120} placeholder="e.g. Room 214" /></Field>
          <div className="full row" style={{ alignItems: 'flex-start' }}>
            <div className="thumb card" style={{ width: 200 }}>
              {preview && !removeImage ? <img src={preview} alt="" /> : <div className="icon-tile"><span><ImagePlus size={30} color="var(--primary)" /></span></div>}
            </div>
            <div className="stack">
              <label className="btn secondary" style={{ width: 'fit-content' }}>
                <ImagePlus size={16} /> {preview ? 'Change photo' : 'Add a photo'}
                <input type="file" accept="image/*" hidden onChange={pickImage} />
              </label>
              {preview && !removeImage && id && (
                <button type="button" className="btn ghost sm" onClick={() => { setRemoveImage(true); setImage(null); }}>Remove photo</button>
              )}
              <span className="faint">JPG or PNG, up to 10 MB. Location data is removed from photos.</span>
            </div>
          </div>
        </div>

        <div className="row end">
          <button type="button" className="btn ghost" onClick={() => navigate(-1)}>Cancel</button>
          <button className="btn primary lg" disabled={busy}>{id ? 'Save changes' : 'Publish listing'}</button>
        </div>
      </div>
    </form>
  );
}
