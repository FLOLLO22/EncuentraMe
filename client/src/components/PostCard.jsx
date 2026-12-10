import { Link } from 'react-router';
import AuthImage from './AuthImage';
import { PostStatusBadge, TypeBadge } from './Badges';
import { formatDate } from '../utils/format';

export default function PostCard({ post }) {
  return (
    <div className="card h-100">
      {post.coverImageId
        ? <AuthImage imageId={post.coverImageId} alt={post.title} className="post-cover card-img-top" />
        : <div className="post-cover-empty card-img-top" aria-hidden="true"><i className={`bi bi-${post.type === 'LOST' ? 'question-circle' : 'box2-heart'}`} /></div>}
      <div className="card-body d-flex flex-column">
        <div className="d-flex flex-wrap gap-1 mb-2"><TypeBadge type={post.type} />{post.status !== 'PUBLISHED' && <PostStatusBadge status={post.status} />}</div>
        <h2 className="h6 card-title"><Link to={`/publicaciones/${post.id}`} className="stretched-link text-decoration-none text-reset">{post.title}</Link></h2>
        <p className="card-text small text-secondary flex-grow-1">{post.excerpt}</p>
        <div className="small text-secondary">
          <i className="bi bi-geo-alt me-1" aria-hidden="true" />{post.zone.name} · <i className="bi bi-calendar-event mx-1" aria-hidden="true" />{formatDate(post.incidentDate)}
        </div>
      </div>
    </div>
  );
}
