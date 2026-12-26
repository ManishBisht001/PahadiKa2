import { useEffect, useState } from 'react';
import Card from '../components/ui/Card';
import StatePanel from '../components/ui/StatePanel';
import { useAuth } from '../auth/AuthContext';

interface Overview { activeUsers: number; privateMediaAssets: number }
export default function AdminOverviewPage() {
  const { request } = useAuth(); const [data, setData] = useState<Overview | null>(null); const [error, setError] = useState('');
  useEffect(() => {
    let active = true;
    void request('/admin/overview').then(async (response) => {
      const payload = await response.json(); if (!response.ok) throw new Error(payload.message ?? 'The overview could not be loaded.'); if (active) setData(payload as Overview);
    }).catch((reason) => { if (active) setError(reason instanceof Error ? reason.message : 'The overview could not be loaded.'); });
    return () => { active = false; };
  }, [request]);
  return <div className="admin-page"><p className="eyebrow">Admin foundation</p><h1>Dashboard overview.</h1><p className="admin-page__intro">A quiet starting point for the people looking after PahadiKa.</p>{error && <StatePanel kind="error" title="Overview unavailable" detail={error} />}{!data && !error && <StatePanel kind="loading" title="Loading overview" detail="Checking permitted dashboard data." />}{data && <div className="admin-metrics"><Card><span className="eyebrow">Active accounts</span><strong>{data.activeUsers}</strong><p>Registered user accounts</p></Card><Card><span className="eyebrow">Private media</span><strong>{data.privateMediaAssets}</strong><p>Not publicly visible</p></Card></div>}<div className="admin-note"><span className="eyebrow">Prepared sections</span><p>User, content, quiz, moderation, feedback, and points workspaces are placeholders at this stage.</p></div></div>;
}
