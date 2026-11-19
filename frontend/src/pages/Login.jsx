import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { KeyRound, LogIn, Mail } from 'lucide-react';
import { post } from '../api.js';
import { useAuth } from '../auth.jsx';
import { ErrorBox, Field } from '../components/ui.jsx';
import AuthShell from './AuthShell.jsx';

export default function Login() {
  const { meta, signIn } = useAuth();
  const navigate = useNavigate();
  const [login, setLogin] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);

  const submit = async (credentials) => {
    setBusy(true);
    setError(null);
    try {
      signIn(await post('/api/auth/login', credentials));
      navigate('/');
    } catch (e) {
      setError(e);
    } finally {
      setBusy(false);
    }
  };

  return (
    <AuthShell>
      <h1>Welcome back</h1>
      <p className="muted" style={{ margin: '6px 0 24px' }}>Sign in with your college e-mail or roll number.</p>
      <form className="stack" onSubmit={(e) => { e.preventDefault(); submit({ login, password }); }}>
        <ErrorBox error={error} />
        <Field label="College e-mail or roll number">
          <div className="input-icon"><Mail size={17} />
            <input className="input" value={login} onChange={(e) => setLogin(e.target.value)} autoComplete="username" autoFocus required />
          </div>
        </Field>
        <Field label="Password">
          <div className="input-icon"><KeyRound size={17} />
            <input className="input" type="password" value={password} onChange={(e) => setPassword(e.target.value)}
                   autoComplete="current-password" required />
          </div>
        </Field>
        <button className="btn primary lg block" disabled={busy}><LogIn size={18} /> Sign in</button>
      </form>
      <p className="muted" style={{ marginTop: 18, textAlign: 'center' }}>
        New to LendLoop? <Link to="/register">Create a student account</Link>
      </p>

      {meta?.demoAccounts?.length > 0 && (
        <div className="card pad" style={{ marginTop: 26 }}>
          <div className="strong">Try the demo</div>
          <p className="faint" style={{ marginBottom: 10 }}>
            All demo students and records are synthetic sample data, not real {meta.college.shortName} students.
          </p>
          <div className="grid" style={{ gridTemplateColumns: '1fr 1fr 1fr', gap: 8 }}>
            {meta.demoAccounts.map((a) => (
              <button key={a.login} className="demo-chip" disabled={busy} onClick={() => submit({ login: a.login, password: a.password })}>
                <div className="strong small">{a.label}</div>
                <div className="faint" style={{ overflow: 'hidden', textOverflow: 'ellipsis' }}>{a.login.split('@')[0]}</div>
              </button>
            ))}
          </div>
        </div>
      )}
    </AuthShell>
  );
}
