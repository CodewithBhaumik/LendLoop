import { useEffect, useRef, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { ArrowLeft, Check, Flag, Handshake, MessagesSquare, Send, Undo2, X } from 'lucide-react';
import { get, post } from '../api.js';
import { useAuth } from '../auth.jsx';
import { ago, dateTime, inr, isoToday, range, typeBadge } from '../format.js';
import ReportDialog from '../components/ReportDialog.jsx';
import { Badge, Empty, ErrorBox, Field, ListingImage, Loading, Modal, Status, Verified, useAction } from '../components/ui.jsx';

/** Counter-offer form: a new price and, for bookings, new dates. */
function CounterDialog({ offer, terms, onClose, onDone }) {
  const [amount, setAmount] = useState(offer.amount ?? '');
  const [start, setStart] = useState(offer.startDate || isoToday(1));
  const [end, setEnd] = useState(offer.endDate || isoToday(2));
  const [message, setMessage] = useState('');
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);
  const booking = terms.type !== 'SALE';

  const submit = async () => {
    setBusy(true);
    setError(null);
    try {
      await post(`/api/offers/${offer.id}/counter`, {
        amount: terms.type === 'FREE' ? null : amount, startDate: booking ? start : null, endDate: booking ? end : null,
        message: message || null,
      });
      onDone();
      onClose();
    } catch (e) {
      setError(e);
    } finally {
      setBusy(false);
    }
  };

  return (
    <Modal title="Make a counter-offer" onClose={onClose} footer={<>
      <button className="btn ghost" onClick={onClose}>Cancel</button>
      <button className="btn primary" disabled={busy} onClick={submit}>Send counter-offer</button>
    </>}>
      <div className="stack">
        <ErrorBox error={error} />
        {booking && (
          <div className="form-grid">
            <Field label="From"><input className="input" type="date" value={start} min={isoToday()} onChange={(e) => setStart(e.target.value)} /></Field>
            <Field label="Until"><input className="input" type="date" value={end} min={start} onChange={(e) => setEnd(e.target.value)} /></Field>
          </div>
        )}
        {terms.type !== 'FREE' && (
          <Field label={terms.type === 'SALE' ? 'Your price' : 'Total rent'} hint={`Their offer: ${inr(offer.amount)}`}>
            <input className="input" type="number" min="1" value={amount} onChange={(e) => setAmount(e.target.value)} />
          </Field>
        )}
        <Field label="Note (optional)"><input className="input" value={message} maxLength={300} onChange={(e) => setMessage(e.target.value)} /></Field>
      </div>
    </Modal>
  );
}

/** One offer in the thread, with the actions the viewer may take. */
function OfferCard({ offer, terms, meId, onChanged }) {
  const navigate = useNavigate();
  const [run, busy] = useAction();
  const [countering, setCountering] = useState(false);
  const mine = offer.madeById === meId;
  const pending = offer.status === 'PENDING';
  const booking = terms.type !== 'SALE';

  const accept = async () => {
    const deal = await run(() => post(`/api/offers/${offer.id}/accept`), 'Offer accepted. The deal is on!');
    if (deal) navigate(deal.saleId ? `/deals/sale/${deal.saleId}` : `/deals/rental/${deal.rentalId}`);
  };

  return (
    <div className={`offer-card ${pending ? 'pending' : ''}`}>
      <div className="row between">
        <span className="faint">{mine ? 'Your offer' : `${offer.madeByName.split(' ')[0]}'s offer`}{offer.parentOfferId && ' (counter)'}</span>
        <Status value={offer.status} />
      </div>
      <div className="amount">{terms.type === 'FREE' ? 'Free loan' : inr(offer.amount)}</div>
      {booking && <div className="muted small">{range(offer.startDate, offer.endDate)}</div>}
      {offer.message && <p style={{ marginTop: 6 }}>&ldquo;{offer.message}&rdquo;</p>}
      <div className="faint" style={{ marginTop: 4 }}>
        {dateTime(offer.createdAt)}{pending && ` · expires ${dateTime(offer.expiresAt)}`}
      </div>
      {pending && (
        <div className="row" style={{ marginTop: 10 }}>
          {mine ? (
            <button className="btn secondary sm" disabled={busy} onClick={() => run(() => post(`/api/offers/${offer.id}/withdraw`), 'Offer withdrawn').then(onChanged)}>
              <Undo2 size={14} /> Withdraw
            </button>
          ) : (
            <>
              <button className="btn success sm" disabled={busy} onClick={accept}><Check size={14} /> Accept</button>
              <button className="btn soft sm" disabled={busy} onClick={() => setCountering(true)}><Handshake size={14} /> Counter</button>
              <button className="btn ghost sm" disabled={busy} onClick={() => run(() => post(`/api/offers/${offer.id}/reject`, {}), 'Offer declined').then(onChanged)}>
                <X size={14} /> Decline
              </button>
            </>
          )}
        </div>
      )}
      {countering && <CounterDialog offer={offer} terms={terms} onClose={() => setCountering(false)} onDone={onChanged} />}
    </div>
  );
}

function Thread({ id, onChanged }) {
  const { me } = useAuth();
  const [data, setData] = useState(null);
  const [error, setError] = useState(null);
  const [text, setText] = useState('');
  const [sending, setSending] = useState(false);
  const [reporting, setReporting] = useState(false);
  const bottom = useRef(null);

  const load = () => get(`/api/conversations/${id}`).then(setData).catch(setError);

  useEffect(() => {
    setData(null);
    load();
    const timer = setInterval(load, 15000);
    return () => clearInterval(timer);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [id]);

  const count = data ? data.messages.length + data.offers.length : 0;
  useEffect(() => bottom.current?.scrollIntoView({ block: 'end' }), [count]);

  const refresh = () => { load(); onChanged(); };

  const send = async (e) => {
    e.preventDefault();
    if (!text.trim()) return;
    setSending(true);
    try {
      await post(`/api/conversations/${id}/messages`, { body: text.trim() });
      setText('');
      refresh();
    } catch (err) {
      setError(err);
    } finally {
      setSending(false);
    }
  };

  if (error && !data) return <div className="card-body"><ErrorBox error={error} /></div>;
  if (!data) return <Loading />;
  const { summary, terms } = data;
  const timeline = [
    ...data.messages.map((m) => ({ kind: 'message', at: m.createdAt, item: m })),
    ...data.offers.map((o) => ({ kind: 'offer', at: o.createdAt, item: o })),
  ].sort((a, b) => (a.at < b.at ? -1 : a.at > b.at ? 1 : 0));

  return (
    <>
      <div className="thread-head">
        <Link to="/messages" className="icon-btn menu-button"><ArrowLeft size={17} /></Link>
        <div className="thumb-sm" style={{ width: 44, height: 44, borderRadius: 10, overflow: 'hidden', flexShrink: 0 }}>
          <ListingImage url={summary.listing.imageUrl} category={summary.listing.category} size={20} />
        </div>
        <div style={{ minWidth: 0, flex: 1 }}>
          <Link to={`/listings/${summary.listing.id}`} className="strong">{summary.listing.title}</Link>
          <div className="faint row" style={{ gap: 6 }}>
            <Badge>{typeBadge[terms.type]}</Badge>
            {terms.type === 'SALE' && `Listed at ${inr(terms.salePrice)}`}
            {terms.type === 'RENT' && `${inr(terms.rentDaily)}/day`}
            {Number(terms.deposit) > 0 && ` · deposit ${inr(terms.deposit)}`}
            <span>&middot; with {summary.other.name}</span>{summary.other.verified && <Verified size={13} />}
          </div>
        </div>
        {data.deals.map((d) => (
          <Link key={d.kind + d.id} to={`/deals/${d.kind.toLowerCase()}/${d.id}`} className="btn soft sm"><Handshake size={14} /> View deal</Link>
        ))}
        <button className="icon-btn" title="Report this conversation" onClick={() => setReporting(true)}><Flag size={16} /></button>
      </div>
      <div className="thread-body">
        {timeline.length === 0 && <p className="faint" style={{ textAlign: 'center' }}>No messages yet. Say hello!</p>}
        {timeline.map((t) => (t.kind === 'message' ? (
          <div key={`m${t.item.id}`} className={`bubble ${t.item.senderId === me.id ? 'mine' : ''}`}>
            {t.item.body}
            <div className="time">{dateTime(t.item.createdAt)}</div>
          </div>
        ) : (
          <OfferCard key={`o${t.item.id}`} offer={t.item} terms={terms} meId={me.id} onChanged={refresh} />
        )))}
        <div ref={bottom} />
      </div>
      {summary.status === 'CLOSED' || terms.status === 'SOLD' || terms.status === 'REMOVED' ? (
        <div className="composer faint">This conversation is closed.</div>
      ) : (
        <form className="composer" onSubmit={send}>
          <textarea className="input" rows={1} style={{ minHeight: 42 }} value={text} maxLength={1000} placeholder="Write a message..."
                    onChange={(e) => setText(e.target.value)}
                    onKeyDown={(e) => { if (e.key === 'Enter' && !e.shiftKey) send(e); }} />
          <button className="btn primary" disabled={sending || !text.trim()}><Send size={16} /></button>
        </form>
      )}
      {reporting && <ReportDialog target={{ negotiationId: summary.id }} onClose={() => setReporting(false)} />}
    </>
  );
}

/** Conversations list on the left, the selected chat with its offers on the right. */
export default function Messages() {
  const { id } = useParams();
  const navigate = useNavigate();
  const [list, setList] = useState(null);
  const load = () => get('/api/conversations').then(setList).catch(() => setList([]));

  useEffect(() => { load(); }, [id]);

  if (!list) return <Loading />;
  return (
    <>
      <div className="page-head"><div><h1>Messages</h1><p>Chats, offers and counter-offers with other students.</p></div></div>
      {list.length === 0 && !id ? (
        <div className="card"><Empty icon={MessagesSquare} title="No conversations yet">Ask an owner a question or make an offer from any listing.</Empty></div>
      ) : (
        <div className={`card inbox ${id ? 'thread-open' : ''}`}>
          <div className="inbox-list">
            {list.map((c) => (
              <div key={c.id} className={`inbox-item ${String(c.id) === id ? 'active' : ''}`} onClick={() => navigate(`/messages/${c.id}`)}>
                <div className="thumb-sm"><ListingImage url={c.listing.imageUrl} category={c.listing.category} size={18} /></div>
                <div style={{ minWidth: 0, flex: 1 }}>
                  <div className="row between" style={{ flexWrap: 'nowrap' }}>
                    <span className="strong" style={{ whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>{c.other.name}</span>
                    <span className="faint" style={{ whiteSpace: 'nowrap' }}>{ago(c.lastActivityAt)}</span>
                  </div>
                  <div className="small muted" style={{ whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>{c.listing.title}</div>
                  <div className="row between" style={{ flexWrap: 'nowrap', marginTop: 2 }}>
                    <span className="faint" style={{ whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>
                      {c.pendingOffer ? `Offer: ${c.pendingOffer.amount ? inr(c.pendingOffer.amount) : 'free loan'}` : c.lastMessage}
                    </span>
                    {c.unread > 0 && <span className="badge primary">{c.unread}</span>}
                    {c.status === 'AGREED' && <Badge kind="success">deal</Badge>}
                  </div>
                </div>
              </div>
            ))}
          </div>
          <div className="thread">
            {id ? <Thread key={id} id={id} onChanged={load} /> : (
              <Empty icon={MessagesSquare} title="Pick a conversation">Offers appear in the chat, so the whole negotiation stays in one place.</Empty>
            )}
          </div>
        </div>
      )}
    </>
  );
}
