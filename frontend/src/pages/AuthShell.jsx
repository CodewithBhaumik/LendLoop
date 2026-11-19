import { BadgeCheck, Handshake, QrCode, Repeat } from 'lucide-react';
import { useAuth } from '../auth.jsx';

/** Left brand panel + right form, shared by sign-in and registration. */
export default function AuthShell({ children }) {
  const { meta } = useAuth();
  const college = meta?.college?.shortName || 'your campus';
  return (
    <div className="auth">
      <section className="auth-brand">
        <div className="row" style={{ gap: 12 }}>
          <img src="/logo.svg" alt="" style={{ width: 44, height: 44 }} />
          <div>
            <div style={{ fontSize: 22, fontWeight: 750 }}>LendLoop</div>
            <div style={{ color: '#c7d2fe' }}>Borrow. Return. Repeat.</div>
          </div>
        </div>
        <div>
          <h1>The campus marketplace for {college} students.</h1>
          <p>Buy second-hand, rent for a few days, or borrow for free from students you can actually meet on campus.</p>
          <div className="auth-points">
            <div><Repeat size={20} /><span><strong>Rent, buy or borrow</strong> &mdash; daily and weekly rates, refundable deposits and fair prices.</span></div>
            <div><Handshake size={20} /><span><strong>Bargain like on OLX</strong> &mdash; offers and counter-offers with a full history.</span></div>
            <div><BadgeCheck size={20} /><span><strong>Verified students only</strong> &mdash; college e-mail and roll number, reviewed by admins.</span></div>
            <div><QrCode size={20} /><span><strong>QR handoffs</strong> &mdash; pickups, returns and sales confirmed in person.</span></div>
          </div>
        </div>
        <div style={{ color: '#a5b4fc', fontSize: 12.5 }}>
          Payments in LendLoop are simulated records for coordination; no real UPI or bank transfer happens in the app.
        </div>
      </section>
      <section className="auth-form">
        <div className="auth-card">{children}</div>
      </section>
    </div>
  );
}
