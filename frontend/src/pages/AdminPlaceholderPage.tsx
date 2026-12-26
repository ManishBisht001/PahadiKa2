import Card from '../components/ui/Card';
import Icon from '../components/ui/Icon';
import StatePanel from '../components/ui/StatePanel';

export default function AdminPlaceholderPage() {
  return (
    <div className="page page--placeholder">
      <div className="page-heading">
        <p className="eyebrow">Private workspace foundation</p>
        <h1>Admin dashboard</h1>
        <p>A planned workspace for maintaining PahadiKa content and reviewing community contributions.</p>
      </div>
      <Card className="placeholder-card placeholder-card--admin" tone="paper">
        <div className="placeholder-card__icon"><Icon name="shield" size={24} /></div>
        <span className="eyebrow">Placeholder route · Phase 1 foundation</span>
        <h2>The admin shell is not active yet.</h2>
        <p>Authentication, permissions, CRUD screens, and moderation workflows belong to later implementation phases.</p>
        <StatePanel
          kind="empty"
          title="No admin tools are available"
          detail="This route is a visual placeholder only. It does not authenticate users or change data."
        />
      </Card>
    </div>
  );
}

