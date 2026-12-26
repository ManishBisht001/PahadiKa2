import type { NavigationItem } from '../data/navigation';
import Card from '../components/ui/Card';
import Icon from '../components/ui/Icon';
import StatePanel from '../components/ui/StatePanel';

interface PlaceholderPageProps {
  item: NavigationItem;
}

export default function PlaceholderPage({ item }: PlaceholderPageProps) {
  return (
    <div className="page page--placeholder">
      <div className="page-heading">
        <p className="eyebrow">{item.eyebrow}</p>
        <h1>{item.label}</h1>
        <p>{item.description}</p>
      </div>
      <Card className="placeholder-card" tone="paper">
        <div className="placeholder-card__icon"><Icon name={item.icon} size={24} /></div>
        <span className="eyebrow">Planned section · Phase 1 foundation</span>
        <h2>This space is taking shape.</h2>
        <p>The shared layout and route are ready. This feature module will be implemented in a later approved phase.</p>
        <StatePanel
          kind="empty"
          title="No feature content yet"
          detail="This is a clearly marked placeholder. No sample records or feature behavior have been added."
        />
      </Card>
    </div>
  );
}

