import { useState } from 'react';
import { Link } from 'react-router-dom';
import { BadgeCheck, Camera, CircleAlert, Clock, ExternalLink, KeyRound, ShieldCheck, Star, Trash2 } from 'lucide-react';
import { api, del, get, post, put } from '../api.js';
import { useAuth } from '../auth.jsx';
import { date, dateTime, inr } from '../format.js';
import { Avatar, Badge, ErrorBox, Field, Loading, useLoad, useToast } from '../components/ui.jsx';

function PasswordForm() {
  const toast = useToast();
  const [form, setForm] = useState({ currentPassword: '', newPassword: '', confirm: '' });
  const [error, setError] = useState(null);
  const submit = async (e) => {
    e.preventDefault();
    setError(null);
    if (form.newPassword !== form.confirm) {
      setError(new Error('The new passwords do not match.'));
      return;
    }
    try {
      await post('/api/auth/password', { currentPassword: form.currentPassword, newPassword: form.newPassword });
      setForm({ currentPassword: '', newPassword: '', confirm: '' });
      toast('Password changed');
    } catch (err) {
      setError(err);
    }
  };
  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value });
  return (
    <form className="card pad stack" onSubmit={submit}>
      <h3 className="row"><KeyRound size={17} /> Change password</h3>
      <ErrorBox error={error} />
      <Field label="Current password"><input className="input" type="password" value={form.currentPassword} onChange={set('currentPassword')} required autoComplete="current-password" /></Field>
      <div className="form-grid">
        <Field label="New password"><input className="input" type="password" value={form.newPassword} onChange={set('newPassword')} required autoComplete="new-password" /></Field>
        <Field label="Repeat new password"><input className="input" type="password" value={form.confirm} onChange={set('confirm')} required autoComplete="new-password" /></Field>
      </div>
      <button className="btn secondary" style={{ width: 'fit-content' }}>Update password</button>
    </form>
  );
}

/** The student's own account: details, photo, numbers and password. */
export default function Profile() {
  const { me, setMe, meta } = useAuth();
  const toast = useToast();
  const stats = useLoad(() => get('/api/users/me/stats'));
  const [form, setForm] = useState({
    fullName: me.fullName, departmentId: me.departmentId || '', yearOfStudy: me.yearOfStudy || '', phone: me.phone || '',
    hostelId: me.hostelId || '', bio: me.bio || '',
  });
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);
  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value });
  const num = (v) => (v === '' ? null : Number(v));

  const save = async (e) => {
    e.preventDefault();
    setBusy(true);
    setError(null);
    try {
      setMe(await put('/api/users/me', {
        ...form, departmentId: num(form.departmentId), yearOfStudy: num(form.yearOfStudy), hostelId: num(form.hostelId),
      }));
      toast('Profile saved');
    } catch (err) {
      setError(err);
    } finally {
      setBusy(false);
    }
  };

  const uploadAvatar = async (e) => {
    const file = e.target.files[0];
    if (!file) return;
    const body = new FormData();
    body.append('image', file);
    try {
      setMe(await api('/api/users/me/avatar', { method: 'POST', form: body }));
      toast('Photo updated');
    } catch (err) {
      toast(err.message, 'error');
    }
  };

  const s = stats.data;
  const student = me.role === 'STUDENT';
  return (
    <>
      <div className="page-head">
        <div><h1>Profile</h1><p>How other students see you, and your account settings.</p></div>
        {student && <Link className="btn secondary" to={`/users/${me.id}`}><ExternalLink size={16} /> View public profile</Link>}
      </div>

      {me.tradingRestrictedUntil && <div className="banner danger"><CircleAlert size={18} /> Trading is restricted until {dateTime(me.tradingRestrictedUntil)}. You can still finish deals already agreed.</div>}
      {me.listingRestrictedUntil && <div className="banner warning"><CircleAlert size={18} /> New listings are restricted until {dateTime(me.listingRestrictedUntil)}.</div>}

      <div className="split">
        <div className="stack lg">
          <form className="card pad stack" onSubmit={save}>
            <div className="row">
              <Avatar name={me.fullName} url={me.avatarUrl} size={72} />
              <div className="stack" style={{ gap: 6 }}>
                <div className="row" style={{ gap: 6 }}><h2>{me.fullName}</h2>{me.verificationStatus === 'VERIFIED' && <BadgeCheck size={18} color="var(--primary)" />}</div>
                <div className="row">
                  <label className="btn secondary sm"><Camera size={14} /> Change photo<input type="file" accept="image/*" hidden onChange={uploadAvatar} /></label>
                  {me.avatarUrl && <button type="button" className="btn ghost sm" onClick={() => del('/api/users/me/avatar').then(setMe)}><Trash2 size={14} /> Remove</button>}
                </div>
              </div>
            </div>
            <ErrorBox error={error} />
            <div className="form-grid">
              <Field label="Full name"><input className="input" value={form.fullName} onChange={set('fullName')} required /></Field>
              <Field label="Contact number"><input className="input" value={form.phone} onChange={set('phone')} /></Field>
              {student && (
                <>
                  <Field label="Department">
                    <select className="input" value={form.departmentId} onChange={set('departmentId')}>
                      {meta?.departments.map((d) => <option key={d.id} value={d.id}>{d.name}</option>)}
                    </select>
                  </Field>
                  <Field label="Academic year">
                    <select className="input" value={form.yearOfStudy} onChange={set('yearOfStudy')}>
                      {[1, 2, 3, 4, 5, 6].map((y) => <option key={y} value={y}>Year {y}</option>)}
                    </select>
                  </Field>
                  <Field label="Hostel">
                    <select className="input" value={form.hostelId} onChange={set('hostelId')}>
                      <option value="">Not in a hostel</option>
                      {meta?.locations.filter((l) => l.zone === 'HOSTEL').map((l) => <option key={l.id} value={l.id}>{l.name}</option>)}
                    </select>
                  </Field>
                </>
              )}
              <div className="full"><Field label="About you (optional)" hint="Shown on your public profile.">
                <textarea className="input" rows={3} maxLength={300} value={form.bio} onChange={set('bio')} />
              </Field></div>
            </div>
            <button className="btn primary" style={{ width: 'fit-content' }} disabled={busy}>Save profile</button>
          </form>
          <PasswordForm />
        </div>

        <div className="stack lg">
          <div className="card pad stack">
            <h3>Account</h3>
            <dl className="kv">
              <dt>E-mail</dt><dd>{me.email}</dd>
              {me.rollNumber && <><dt>Roll number</dt><dd>{me.rollNumber}</dd></>}
              <dt>Verification</dt>
              <dd>{me.verificationStatus === 'VERIFIED' ? <Badge kind="success">Verified student</Badge> : <Badge kind="warning">{me.verificationStatus.toLowerCase()}</Badge>}</dd>
              {me.trustCategory === 'TRUSTED' && <><dt>Standing</dt><dd><Badge kind="primary"><ShieldCheck size={12} /> Trusted member</Badge></dd></>}
              <dt>Member since</dt><dd>{date(me.createdAt)}</dd>
            </dl>
            {me.verificationStatus === 'PENDING' && <Link className="btn soft" to="/verify">Verify college e-mail</Link>}
          </div>
          {student && (stats.loading ? <Loading /> : (
            <div className="card pad stack">
              <h3>Your numbers</h3>
              <div className="row"><Star size={16} color="var(--star)" fill="var(--star)" /> {s.reviewCount ? `${s.avgRating.toFixed(1)} from ${s.reviewCount} reviews` : 'No reviews yet'}</div>
              <div className="row"><Clock size={16} color="var(--info)" /> {s.returnsCompleted ? `${s.reliabilityPercent}% of returns on time` : 'No returns yet'}</div>
              <dl className="kv">
                <dt>Completed deals</dt><dd>{s.completedDeals}</dd>
                <dt>Items with you</dt><dd>{s.itemsWithMe}</dd>
                <dt>Items lent out</dt><dd>{s.itemsLentOut}</dd>
                <dt>Earned</dt><dd>{inr(s.earned)}</dd>
                <dt>Spent</dt><dd>{inr(s.spent)}</dd>
              </dl>
            </div>
          ))}
        </div>
      </div>
    </>
  );
}
