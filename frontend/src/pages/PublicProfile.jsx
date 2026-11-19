import { useState } from 'react';
import { useParams } from 'react-router-dom';
import { CalendarDays, Clock, Flag, Handshake, Package, ShieldCheck, Star } from 'lucide-react';
import { get } from '../api.js';
import { useAuth } from '../auth.jsx';
import { ago, date } from '../format.js';
import ListingCard from '../components/ListingCard.jsx';
import ReportDialog from '../components/ReportDialog.jsx';
import { Avatar, Badge, Empty, ErrorBox, Loading, Stars, Verified, useLoad } from '../components/ui.jsx';

/** What any student can see about another: reputation, live listings and reviews. */
export default function PublicProfile() {
  const { id } = useParams();
  const { me } = useAuth();
  const { data, loading, error } = useLoad(() => get(`/api/users/${id}`), [id]);
  const [reporting, setReporting] = useState(false);
  if (loading) return <Loading />;
  if (error) return <ErrorBox error={error} />;
  const p = data;
  const isMe = p.person.id === me.id;

  return (
    <>
      <div className="card pad" style={{ marginTop: 12 }}>
        <div className="row" style={{ gap: 18 }}>
          <Avatar name={p.person.name} url={p.person.avatarUrl} size={84} />
          <div style={{ flex: 1 }}>
            <div className="row" style={{ gap: 8 }}>
              <h1>{p.person.name}</h1>
              {p.person.verified && <Verified size={20} />}
              {p.trusted && <Badge kind="primary"><ShieldCheck size={12} /> Trusted member</Badge>}
            </div>
            <p className="muted">{[p.department, p.yearOfStudy && `Year ${p.yearOfStudy}`, p.hostel].filter(Boolean).join(' · ')}</p>
            {p.bio && <p style={{ marginTop: 6 }}>{p.bio}</p>}
          </div>
          {!isMe && me.role !== 'ADMIN' && <button className="btn ghost" onClick={() => setReporting(true)}><Flag size={16} /> Report</button>}
        </div>
        <div className="grid stats" style={{ marginTop: 18 }}>
          <div className="row"><Star size={18} color="var(--star)" fill="var(--star)" /><span><strong>{p.reviewCount ? p.rating.toFixed(1) : '-'}</strong> <span className="faint">({p.reviewCount} reviews)</span></span></div>
          <div className="row"><Handshake size={18} color="var(--success)" /><span><strong>{p.completedDeals}</strong> <span className="faint">completed deals</span></span></div>
          <div className="row"><Clock size={18} color="var(--info)" /><span><strong>{p.onTimeReturnPercent}%</strong> <span className="faint">returns on time</span></span></div>
          <div className="row"><CalendarDays size={18} color="var(--primary)" /><span className="faint">Member since {date(p.memberSince)}</span></div>
        </div>
      </div>

      <section className="section">
        <div className="section-title"><h2>Live listings</h2></div>
        {p.listings.length ? <div className="grid cards">{p.listings.map((l) => <ListingCard key={l.id} item={l} />)}</div>
          : <div className="card"><Empty icon={Package} title="No live listings" /></div>}
      </section>

      <section className="section">
        <div className="section-title"><h2>Reviews</h2></div>
        {p.reviews.length ? (
          <div className="card">
            {p.reviews.map((r) => (
              <div key={r.id} className="inbox-item" style={{ cursor: 'default' }}>
                <Avatar name={r.reviewer.name} url={r.reviewer.avatarUrl} size={36} />
                <div style={{ flex: 1 }}>
                  <div className="row between"><span className="strong">{r.reviewer.name}</span><span className="faint">{ago(r.createdAt)}</span></div>
                  <div className="row" style={{ gap: 8 }}><Stars value={r.rating} size={13} /><span className="faint">as {r.role.toLowerCase()} &middot; {r.itemTitle}</span></div>
                  {r.comment && <p style={{ marginTop: 4 }}>{r.comment}</p>}
                </div>
              </div>
            ))}
          </div>
        ) : <div className="card"><Empty icon={Star} title="No reviews yet" /></div>}
      </section>
      {reporting && <ReportDialog target={{ reportedUserId: p.person.id }} onClose={() => setReporting(false)} />}
    </>
  );
}
