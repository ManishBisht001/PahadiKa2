import { Link } from 'react-router';
import Card from '../components/ui/Card';

export default function NotFoundPage() {
  return (
    <div className="page page--not-found">
      <Card className="not-found-card" tone="tinted">
        <span className="not-found-card__code">404 · PATH NOT FOUND</span>
        <h1>This trail ends here.</h1>
        <p>The page you’re looking for hasn’t been mapped yet, or the address may have changed.</p>
        <Link to="/" className="button button--primary">
          <span>Return to Pahadi Dwar</span><span className="button__arrow" aria-hidden="true">↗</span>
        </Link>
      </Card>
    </div>
  );
}

