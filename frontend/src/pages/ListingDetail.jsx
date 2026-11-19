import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import {
  CalendarDays, Eye, Flag, Heart, Info, MapPin, MessagesSquare, Pause, Pencil, Play, RefreshCw, Scale, Send, ShieldCheck,
  Star, Trash2, TrendingUp,
} from 'lucide-react';
import { del, get, post } from '../api.js';
import { useAuth } from '../auth.jsx';
import { conditionLabel, date, inr, isoToday, plural, range, typeBadge, typeKind } from '../format.js';
import Calendar from '../components/Calendar.jsx';
import ReportDialog from '../components/ReportDialog.jsx';
import {
  Avatar, Badge, ErrorBox, Field, ListingImage, Loading, Status, Verified, useAction, useLoad, useToast,
} from '../components/ui.jsx';

/** The deal panel: make an offer (sale), request dates and rent (rental) or ask to borrow (free). */
function DealPanel({ listing }) {
  const { me } = useAuth();
  const navigate = useNavigate();
  const toast = useToast();
  const card = listing.card;
  const [amount, setAmount] = useState(card.type === 'SALE' ? Number(card.salePrice) : '');
  const [start, setStart] = useState(isoToday(1));
  const [end, setEnd] = useState(isoToday(listing.minDays));
  const [message, setMessage] = useState('');
  const [question, setQuestion] = useState('');
  const [quote, setQuote] = useState(null);
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);
  const booking = card.type !== 'SALE';

  useEffect(() => {
    if (!booking || !start || !end || end < start) { setQuote(null); return; }
    get(`/api/listings/${card.id}/quote?start=${start}&end=${end}`).then((q) => {
      setQuote(q);
      if (card.type === 'RENT') setAmount(Number(q.amount));
    }).catch(() => setQuote(null));
  }, [start, end, booking, card.id, card.type]);

  if (me.role === 'ADMIN') return null;
  if (card.status !== 'AVAILABLE') {
    return <div className="card pad"><Status value={card.status} /> <span className="muted">This listing is not taking offers right now.</span></div>;
  }
  const sendOffer = async () => {
    setBusy(true);
    setError(null);
    try {
      const res = await post(`/api/listings/${card.id}/offers`, {
        amount: card.type === 'FREE' ? null : amount, startDate: booking ? start : null, endDate: booking ? end : null,
        message: message || null,
      });
      toast(card.type === 'FREE' ? 'Request sent to the owner.' : 'Offer sent. You will be notified when they reply.');
      navigate(`/messages/${res.conversationId}`);
    } catch (e) {
      setError(e);
    } finally {
      setBusy(false);
    }
  };

  const ask = async () => {
    try {
      const res = await post(`/api/listings/${card.id}/conversation`, { body: question });
      navigate(`/messages/${res.conversationId}`);
    } catch (e) {
      setError(e);
    }
  };

  const verified = me.verificationStatus === 'VERIFIED';
  return (
    <div className="card pad stack">
      <div>
        <div className="price" style={{ fontSize: 26 }}>
          {card.type === 'SALE' && inr(card.salePrice)}
          {card.type === 'RENT' && <>{inr(card.rentDaily)}<small> /day</small></>}
          {card.type === 'FREE' && <span style={{ color: 'var(--success-text)' }}>Free to borrow</span>}
        </div>
        <div className="faint">
          {card.type === 'RENT' && card.rentWeekly && <>{inr(card.rentWeekly)} per week &middot; </>}
          {card.type !== 'SALE' && Number(card.deposit) > 0 && <>{inr(card.deposit)} refundable deposit &middot; </>}
          {card.type !== 'FREE' && (card.negotiable ? 'Open to offers' : 'Fixed price')}
        </div>
      </div>
      <ErrorBox error={error} />
      {!verified && <div className="banner warning small">Verify your college e-mail to make offers. <Link to="/verify">Verify</Link></div>}

      {booking && (
        <div className="form-grid">
          <Field label="From"><input className="input" type="date" value={start} min={isoToday()} onChange={(e) => setStart(e.target.value)} /></Field>
          <Field label="Until"><input className="input" type="date" value={end} min={start} onChange={(e) => setEnd(e.target.value)} /></Field>
        </div>
      )}
      {booking && quote && (
        <div className="faint">
          {card.type === 'RENT' ? <>{quote.breakdown} = <strong>{inr(quote.amount)}</strong></> : plural(quote.days, 'day')}
          {Number(quote.deposit) > 0 && <> &middot; deposit {inr(quote.deposit)} (refunded after return)</>}
        </div>
      )}
      {card.type !== 'FREE' && (
        <Field label={card.type === 'SALE' ? 'Your offer' : 'Total rent you offer'}
               hint={card.negotiable ? `Offer between 25% and 100% of the ${card.type === 'SALE' ? 'listed price' : 'suggested rent'}.` : 'This price is fixed.'}>
          <input className="input" type="number" min="1" value={amount} disabled={!card.negotiable}
                 onChange={(e) => setAmount(e.target.value)} />
        </Field>
      )}
      <Field label="Note (optional)">
        <input className="input" value={message} maxLength={300} onChange={(e) => setMessage(e.target.value)}
               placeholder={booking ? 'What do you need it for?' : 'When can you meet?'} />
      </Field>
      <button className="btn primary lg block" disabled={busy || !verified} onClick={sendOffer}>
        <Send size={17} /> {card.type === 'SALE' ? (card.negotiable ? 'Send offer' : 'Request to buy') : card.type === 'RENT' ? 'Request booking' : 'Request to borrow'}
      </button>
      <div className="divider" />
      {listing.conversationId ? (
        <Link className="btn secondary block" to={`/messages/${listing.conversationId}`}><MessagesSquare size={17} /> Open conversation</Link>
      ) : (
        <div className="row">
          <input className="input" style={{ flex: 1 }} placeholder="Ask the owner a question..." value={question} onChange={(e) => setQuestion(e.target.value)} />
          <button className="btn secondary" disabled={!question.trim() || !verified} onClick={ask}><MessagesSquare size={16} /></button>
        </div>
      )}
    </div>
  );
}

/** Owner tools: edit, pause/resume, renew, delete and blocked dates. */
function OwnerPanel({ listing, reload }) {
  const navigate = useNavigate();
  const [run, busy] = useAction();
  const [block, setBlock] = useState({ start: isoToday(1), end: isoToday(3), reason: '' });
  const card = listing.card;
  return (
    <div className="card pad stack">
      <h3>Your listing</h3>
      <div className="row"><Status value={card.status} /><span className="faint">expires {date(card.expiresAt)}</span></div>
      <div className="row faint"><Eye size={14} /> {card.views} views &middot; <Heart size={14} /> {card.saves} saves &middot; {card.openOffers} open offers</div>
      {card.status === 'REMOVED' && <div className="banner danger small">Removed by an admin: {listing.removedReason}</div>}
      <div className="row">
        {card.status !== 'SOLD' && card.status !== 'REMOVED' && <Link className="btn secondary sm" to={`/listings/${card.id}/edit`}><Pencil size={14} /> Edit</Link>}
        {card.status === 'AVAILABLE' && <button className="btn secondary sm" disabled={busy} onClick={() => run(() => post(`/api/listings/${card.id}/pause`), 'Listing paused').then(reload)}><Pause size={14} /> Pause</button>}
        {card.status === 'PAUSED' && <button className="btn secondary sm" disabled={busy} onClick={() => run(() => post(`/api/listings/${card.id}/resume`), 'Listing is live again').then(reload)}><Play size={14} /> Resume</button>}
        {(card.status === 'EXPIRED' || card.status === 'AVAILABLE') && <button className="btn secondary sm" disabled={busy} onClick={() => run(() => post(`/api/listings/${card.id}/renew`), 'Listing renewed').then(reload)}><RefreshCw size={14} /> Renew</button>}
        {card.status !== 'SOLD' && <button className="btn danger-soft sm" disabled={busy} onClick={() => window.confirm('Delete this listing?') && run(() => del(`/api/listings/${card.id}`), 'Listing deleted').then(() => navigate('/my-listings'))}><Trash2 size={14} /> Delete</button>}
      </div>
      {card.type !== 'SALE' && (
        <>
          <div className="divider" />
          <h3>Block dates</h3>
          <p className="faint">Need it yourself? Blocked days can't be booked.</p>
          <div className="form-grid">
            <input className="input" type="date" value={block.start} min={isoToday()} onChange={(e) => setBlock({ ...block, start: e.target.value })} />
            <input className="input" type="date" value={block.end} min={block.start} onChange={(e) => setBlock({ ...block, end: e.target.value })} />
          </div>
          <input className="input" placeholder="Reason (optional)" value={block.reason} onChange={(e) => setBlock({ ...block, reason: e.target.value })} />
          <button className="btn soft sm" disabled={busy} onClick={() => run(() => post(`/api/listings/${card.id}/blocks`, block), 'Dates blocked').then(reload)}>
            <CalendarDays size={14} /> Block these dates
          </button>
          {listing.blocks.map((b) => (
            <div key={b.id} className="row between small">
              <span>{range(b.start, b.end)} {b.reason && <span className="faint">&middot; {b.reason}</span>}</span>
              <button className="btn ghost sm" onClick={() => run(() => del(`/api/listings/${card.id}/blocks/${b.id}`), 'Unblocked').then(reload)}>Remove</button>
            </div>
          ))}
        </>
      )}
    </div>
  );
}

export default function ListingDetail() {
  const { id } = useParams();
  const { me } = useAuth();
  const { data, loading, error, reload } = useLoad(() => get(`/api/listings/${id}`), [id]);
  const [reporting, setReporting] = useState(false);
  const [saved, setSaved] = useState(null);
  const toast = useToast();
  if (loading) return <Loading />;
  if (error) return <ErrorBox error={error} />;
  const l = data;
  const card = l.card;
  const isSaved = saved ?? card.saved;

  const toggleSave = async () => {
    try {
      const res = await post(`/api/listings/${card.id}/save`);
      setSaved(res.saved);
      toast(res.saved ? 'Saved. We will tell you if the price drops.' : 'Removed from saved');
    } catch (e) {
      toast(e.message, 'error');
    }
  };

  return (
    <>
      <div className="page-head">
        <div>
          <div className="row" style={{ marginBottom: 6 }}>
            <Badge kind={typeKind[card.type]}>{typeBadge[card.type]}</Badge>
            <span className="faint">{card.category.name}</span>
            {card.busyUntil && <Badge kind="warning">Out until {date(card.busyUntil)}</Badge>}
          </div>
          <h1>{card.title}</h1>
          <p className="row" style={{ gap: 6 }}><MapPin size={15} /> {card.pickupLocation}</p>
        </div>
        <div className="row">
          {!l.mine && me.role !== 'ADMIN' && (
            <button className={`btn ${isSaved ? 'soft' : 'secondary'}`} onClick={toggleSave}>
              <Heart size={16} fill={isSaved ? 'currentColor' : 'none'} /> {isSaved ? 'Saved' : 'Save'}
            </button>
          )}
          {!l.mine && me.role !== 'ADMIN' && <button className="btn ghost" onClick={() => setReporting(true)}><Flag size={16} /> Report</button>}
        </div>
      </div>

      <div className="split">
        <div className="stack lg">
          <div className="card" style={{ overflow: 'hidden' }}>
            <div className="thumb" style={{ aspectRatio: card.imageUrl ? '16 / 9' : '3 / 1' }}><ListingImage url={card.imageUrl} category={card.category} size={48} /></div>
            <div className="card-body stack">
              <p style={{ whiteSpace: 'pre-wrap' }}>{l.description}</p>
              <dl className="kv">
                <dt>Condition</dt><dd>{conditionLabel[card.condition]}</dd>
                <dt>Pickup</dt><dd>{card.pickupLocation}</dd>
                {card.type !== 'SALE' && <><dt>Booking length</dt><dd>{l.minDays} to {l.maxDays} days</dd></>}
                {card.type !== 'SALE' && Number(card.deposit) > 0 && <><dt>Deposit</dt><dd>{inr(card.deposit)}, refunded after the return</dd></>}
                {card.type !== 'SALE' && Number(l.lateFeeDaily) > 0 && <><dt>Late fee</dt><dd>{inr(l.lateFeeDaily)} per day late</dd></>}
                {l.terms && <><dt>Terms</dt><dd>{l.terms}</dd></>}
                <dt>Listed</dt><dd>{date(card.createdAt)} &middot; {card.views} views &middot; {card.deals} completed deals</dd>
              </dl>
            </div>
          </div>

          {l.insight && (
            <div className="card pad">
              <h3 className="row"><TrendingUp size={17} color="var(--primary)" /> Price check</h3>
              {l.insight.verdict ? (
                <p style={{ marginTop: 8 }}>
                  <Badge kind={l.insight.verdict === 'GREAT_DEAL' ? 'success' : l.insight.verdict === 'FAIR' ? 'info' : 'warning'}>
                    {l.insight.verdict === 'GREAT_DEAL' ? 'Great deal' : l.insight.verdict === 'FAIR' ? 'Fair price' : 'Above typical price'}
                  </Badge>{' '}
                  <span className="muted">
                    Similar {card.type === 'RENT' ? 'rentals' : 'items'} on LendLoop go for {inr(l.insight.low)} - {inr(l.insight.high)}
                    {card.type === 'RENT' && ' per day'} (median {inr(l.insight.median)}, {l.insight.sampleSize} listings).
                  </span>
                </p>
              ) : <p className="faint" style={{ marginTop: 6 }}>Not enough similar listings yet to compare prices.</p>}
            </div>
          )}

          {l.rentVsBuy && (
            <div className="card pad row">
              <Scale size={20} color="var(--primary)" />
              <span>
                Renting for a week costs <strong>{inr(l.rentVsBuy.weekRent)}</strong>. A similar item is for sale at{' '}
                <strong>{inr(l.rentVsBuy.salePrice)}</strong>: <Link to={`/listings/${l.rentVsBuy.saleListingId}`}>{l.rentVsBuy.saleTitle}</Link>
              </span>
            </div>
          )}

          {card.type !== 'SALE' && (
            <div className="card pad">
              <h3 className="row" style={{ marginBottom: 10 }}><CalendarDays size={17} color="var(--primary)" /> Availability</h3>
              <Calendar booked={l.booked} blocked={l.blocks} />
            </div>
          )}
        </div>

        <div className="stack lg">
          {l.mine ? <OwnerPanel listing={l} reload={reload} /> : <DealPanel listing={l} />}
          <div className="card pad stack">
            <div className="row">
              <Avatar name={card.owner.name} url={card.owner.avatarUrl} size={44} />
              <div>
                <div className="strong row" style={{ gap: 5 }}>
                  <Link to={`/users/${card.owner.id}`}>{card.owner.name}</Link> {card.owner.verified && <Verified />}
                </div>
                <div className="faint">{card.owner.department} student</div>
              </div>
            </div>
            <div className="row faint">
              {card.owner.rating ? <><Star size={14} fill="var(--star)" color="var(--star)" /> {card.owner.rating.toFixed(1)} ({card.owner.reviewCount} reviews)</> : 'No reviews yet'}
            </div>
            {card.owner.verified && <div className="row small muted" style={{ flexWrap: 'nowrap' }}><ShieldCheck size={15} color="var(--success)" /> Verified college student</div>}
            <div className="row small faint" style={{ flexWrap: 'nowrap', alignItems: 'flex-start' }}><Info size={14} style={{ flexShrink: 0, marginTop: 2 }} /> Meet on campus and confirm the handoff with the QR code.</div>
          </div>
        </div>
      </div>
      {reporting && <ReportDialog target={{ listingId: card.id }} onClose={() => setReporting(false)} />}
    </>
  );
}
