import { Link } from 'react-router';
import Card from '../components/ui/Card';
import Icon from '../components/ui/Icon';
import StatePanel from '../components/ui/StatePanel';

export default function WishlistPage() {
  return <section className="page page--placeholder">
    <div className="page-heading"><p className="eyebrow">Your saved places and stories</p><h1>My wishlist.</h1><p>A personal place to gather the corners of Uttarakhand you hope to return to.</p></div>
    <Card className="placeholder-card wishlist-card">
      <div className="placeholder-card__icon"><Icon name="heart" size={24} /></div><span className="eyebrow">Wishlist foundation</span><h2>Your list is waiting for its first story.</h2>
      <p>Saving places and stories will be added in a later phase. This page is a placeholder for now; there are no saved items or wishlist actions yet.</p>
      <StatePanel kind="empty" title="No saved items yet" detail="Wishlist functionality has not been enabled." />
      <Link className="inline-link" to="/explore">Explore Uttarakhand <span aria-hidden="true">→</span></Link>
    </Card>
  </section>;
}
