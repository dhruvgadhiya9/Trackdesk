import { SiteDetailScreen } from '@/features/sites/SiteDetailScreen';

export default async function SitePage({ params }: { params: Promise<{ siteId: string }> }) {
  const { siteId } = await params;
  return <SiteDetailScreen siteId={siteId} />;
}
