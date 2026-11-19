import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Heart, MapPin, Star } from 'lucide-react';
import { post } from '../api.js';
import { useAuth } from '../auth.jsx';
import { inr, shortDate, typeBadge, typeKind } from '../format.js';
import { Avatar, Badge, ListingImage, Verified, useToast } from './ui.jsx';

/** A listing as a card: photo, FREE / FOR RENT / FOR SALE tag, price, owner and the save heart. */
export default function ListingCard({ item, showStatus }) {
  const navigate = useNavigate();
  const toast = useToast();
  const { me } = useAuth();
  const [saved, setSaved] = useState(item.saved);

  const toggleSave = async (e) => {
    e.stopPropagation();
    try {
      const res = await post(`/api/listings/${item.id}/save`);
      setSaved(res.saved);
      toast(res.saved ? 'Saved to your list' : 'Removed from saved');
    } catch (err) {
      toast(err.message, 'error');
    }
  };

  return (
    <article className="card listing-card" onClick={() => navigate(`/listings/${item.id}`)}>
      <div className="thumb">
        <ListingImage url={item.imageUrl} category={item.category} />
        <span className="type-tag"><Badge kind={typeKind[item.type]}>{typeBadge[item.type]}</Badge></span>
        {item.saved !== undefined && me.role !== 'ADMIN' && item.owner.id !== me.id && (
          <button className={`heart ${saved ? 'on' : ''}`} onClick={toggleSave} aria-label="Save">
            <Heart size={17} fill={saved ? 'currentColor' : 'none'} />
          </button>
        )}
      </div>
      <div className="listing-body">
        <div className="row between">
          <span className="faint">{item.category.name}</span>
          {showStatus && item.status !== 'AVAILABLE' && <Badge kind="warning">{item.status.toLowerCase()}</Badge>}
          {!showStatus && item.busyUntil && <Badge kind="warning">Out until {shortDate(item.busyUntil)}</Badge>}
        </div>
        <div className="listing-title">{item.title}</div>
        <div className="price">
          {item.type === 'SALE' && inr(item.salePrice)}
          {item.type === 'RENT' && <>{inr(item.rentDaily)}<small> /day</small></>}
          {item.type === 'FREE' && <span style={{ color: 'var(--success-text)' }}>Free to borrow</span>}
          {item.type !== 'FREE' && item.negotiable && <small> &middot; negotiable</small>}
        </div>
        <div className="faint row" style={{ gap: 4 }}><MapPin size={13} /> {item.pickupLocation}</div>
        <div className="owner-line">
          <Avatar name={item.owner.name} url={item.owner.avatarUrl} size={22} />
          <span>{item.owner.name.split(' ')[0]}</span>
          {item.owner.verified && <Verified size={14} />}
          {item.owner.rating && (
            <span className="rating"><Star size={13} fill="var(--star)" color="var(--star)" /> {item.owner.rating.toFixed(1)}</span>
          )}
        </div>
      </div>
    </article>
  );
}
