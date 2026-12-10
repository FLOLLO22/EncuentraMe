import { CLAIM_STATUS, POST_STATUS, TYPE_LABELS, TYPE_TONES } from '../utils/format';

export function TypeBadge({ type }) {
  return <span className={`badge text-bg-${TYPE_TONES[type]}`}>{TYPE_LABELS[type]}</span>;
}

export function PostStatusBadge({ status }) {
  const s = POST_STATUS[status];
  return <span className={`badge text-bg-${s.tone}`}>{s.label}</span>;
}

export function ClaimStatusBadge({ status }) {
  const s = CLAIM_STATUS[status];
  return <span className={`badge text-bg-${s.tone}`}>{s.label}</span>;
}
