import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { UserPlus } from 'lucide-react';
import { post } from '../api.js';
import { useAuth } from '../auth.jsx';
import { ErrorBox, Field } from '../components/ui.jsx';
import AuthShell from './AuthShell.jsx';

/** Rough password strength for the meter: 0 (weak) to 4 (strong). */
function strength(p) {
  let score = 0;
  if (p.length >= 8) score++;
  if (p.length >= 12) score++;
  if (/[a-z]/.test(p) && /[A-Z]/.test(p)) score++;
  if (/\d/.test(p) && /[^A-Za-z0-9]/.test(p)) score++;
  return score;
}

export default function Register() {
  const { meta, signIn } = useAuth();
  const navigate = useNavigate();
  const [form, setForm] = useState({
    fullName: '', rollNumber: '', email: '', phone: '', departmentId: '', yearOfStudy: '', hostelId: '', password: '', confirm: '',
  });
  const [error, setError] = useState(null);
  const [fields, setFields] = useState({});
  const [busy, setBusy] = useState(false);
  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value });
  const domains = meta?.college?.emailDomains || [];
  const pw = strength(form.password);

  const submit = async (e) => {
    e.preventDefault();
    if (form.password !== form.confirm) {
      setFields({ confirm: 'The passwords do not match.' });
      return;
    }
    setBusy(true);
    setError(null);
    setFields({});
    try {
      const auth = await post('/api/auth/register', {
        fullName: form.fullName, rollNumber: form.rollNumber, email: form.email, phone: form.phone,
        departmentId: form.departmentId ? Number(form.departmentId) : null,
        yearOfStudy: form.yearOfStudy ? Number(form.yearOfStudy) : null,
        hostelId: form.hostelId ? Number(form.hostelId) : null, password: form.password,
      });
      signIn(auth);
      navigate('/verify', { state: { dispatch: auth.verification } });
    } catch (err) {
      setError(err);
      setFields(err.fields || {});
    } finally {
      setBusy(false);
    }
  };

  return (
    <AuthShell>
      <h1>Create your student account</h1>
      <p className="muted" style={{ margin: '6px 0 20px' }}>
        Only {meta?.college?.name || 'college'} students can join. We will e-mail a code to your official address.
      </p>
      <form className="stack" onSubmit={submit}>
        <ErrorBox error={error} />
        <Field label="Full name" error={fields.fullName}>
          <input className="input" value={form.fullName} onChange={set('fullName')} required autoComplete="name" />
        </Field>
        <div className="form-grid">
          <Field label="Roll number" hint={meta?.college?.rollNumberHint} error={fields.rollNumber}>
            <input className="input" value={form.rollNumber} onChange={set('rollNumber')} required />
          </Field>
          <Field label="Contact number" error={fields.phone}>
            <input className="input" value={form.phone} onChange={set('phone')} placeholder="+91 98765 43210" required autoComplete="tel" />
          </Field>
        </div>
        <Field label="Official college e-mail" hint={domains.length ? `Must end with @${domains.join(' or @')}` : ''} error={fields.email}>
          <input className="input" type="email" value={form.email} onChange={set('email')} required autoComplete="email"
                 placeholder={domains.length ? `name@${domains[0]}` : ''} />
        </Field>
        <div className="form-grid">
          <Field label="Department" error={fields.departmentId}>
            <select className="input" value={form.departmentId} onChange={set('departmentId')} required>
              <option value="">Select...</option>
              {meta?.departments?.map((d) => <option key={d.id} value={d.id}>{d.name}</option>)}
            </select>
          </Field>
          <Field label="Academic year" error={fields.yearOfStudy}>
            <select className="input" value={form.yearOfStudy} onChange={set('yearOfStudy')} required>
              <option value="">Select...</option>
              {[1, 2, 3, 4, 5, 6].map((y) => <option key={y} value={y}>Year {y}</option>)}
            </select>
          </Field>
        </div>
        <Field label="Hostel (optional)" hint="Used to show listings near you.">
          <select className="input" value={form.hostelId} onChange={set('hostelId')}>
            <option value="">Not in a hostel</option>
            {meta?.locations?.filter((l) => l.zone === 'HOSTEL').map((l) => <option key={l.id} value={l.id}>{l.name}</option>)}
          </select>
        </Field>
        <div className="form-grid">
          <Field label="Password" hint="At least 8 characters with a letter and a number." error={fields.password}>
            <input className="input" type="password" value={form.password} onChange={set('password')} required autoComplete="new-password" />
          </Field>
          <Field label="Confirm password" error={fields.confirm}>
            <input className="input" type="password" value={form.confirm} onChange={set('confirm')} required autoComplete="new-password" />
          </Field>
        </div>
        {form.password && (
          <div className="bar" title="Password strength">
            <span style={{ width: `${(pw + 1) * 20}%`, background: pw < 2 ? 'var(--danger)' : pw < 3 ? 'var(--warning)' : 'var(--success)' }} />
          </div>
        )}
        <button className="btn primary lg block" disabled={busy}><UserPlus size={18} /> Create account</button>
      </form>
      <p className="muted" style={{ marginTop: 18, textAlign: 'center' }}>Already registered? <Link to="/login">Sign in</Link></p>
    </AuthShell>
  );
}
