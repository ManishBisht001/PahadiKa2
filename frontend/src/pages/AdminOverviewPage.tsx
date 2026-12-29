import { Link } from 'react-router';
import Card from '../components/ui/Card';

const sections = [
  { title: 'Places', detail: 'Add a district place and its photos.', path: '/admin/locations?tab=places&new=1', action: 'Add a place' },
  { title: 'Photos and videos', detail: 'Upload a photo or video to the gallery.', path: '/admin/gallery?new=1', action: 'Add media' },
  { title: 'Pahadi Rang', detail: 'Publish photos and videos or open community moderation.', path: '/admin/gallery?new=1', action: 'Add a gallery item' },
  { title: 'Boli Sikho', detail: 'Add a regional language lesson.', path: '/admin/content?section=lessons&new=1', action: 'Add a lesson' },
  { title: 'Stories', detail: 'Write a story or upload a recording.', path: '/admin/content?section=stories&new=1', action: 'Add a story' },
  { title: 'Sanskriti Gyan', detail: 'Add a topic with its main content.', path: '/admin/content?section=topics&new=1', action: 'Add a topic' },
  { title: 'Quiz', detail: 'Build questions with answer choices.', path: '/admin/quizzes?new=1', action: 'Add questions' },
  { title: 'Festivals', detail: 'Add a festival and its known date details.', path: '/admin/festivals?new=1', action: 'Add a festival' },
  { title: 'News', detail: 'Write a short update for the public site.', path: '/admin/news?new=1', action: 'Add news' },
  { title: 'Community moderation', detail: 'Review user submissions and requests.', path: '/admin/community', action: 'Review submissions' },
];

export default function AdminOverviewPage() {
  return <div className="admin-page admin-home"><p className="eyebrow">PahadiKa · Admin desk</p><h1>What would you like to add?</h1><p className="admin-page__intro">Choose a section to add something or manage existing content.</p>
    <div className="admin-section-grid">{sections.map((section) => <Card className="admin-section-card" key={section.title}><div><h2>{section.title}</h2><p>{section.detail}</p></div><Link className="button button--secondary" to={section.path}>{section.action}</Link></Card>)}</div>
  </div>;
}
