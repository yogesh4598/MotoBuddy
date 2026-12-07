import { useMemo } from 'react';
import { Award, CheckCircle2, Lock } from 'lucide-react';
import { AnimatedMetric, Badge, Card, PageHeader, StatTile } from '../../components';
import { useRiderData } from '../../store';
import { computeRiderBadges } from '../../utilities/smartGarage';

export function AchievementsPage() {
  const { activeBike, maintenance, trips, fuelEntries, contacts, documents, preferences } =
    useRiderData();

  const badges = useMemo(
    () =>
      computeRiderBadges({
        motorcycle: activeBike,
        maintenance,
        trips,
        fuelLogs: fuelEntries,
        contacts,
        documents,
        prefs: preferences,
      }),
    [activeBike, maintenance, trips, fuelEntries, contacts, documents, preferences]
  );

  const unlockedCount = badges.filter((b) => b.isUnlocked).length;

  return (
    <div className="space-y-6">
      <PageHeader
        kicker="Milestones & Progression"
        title="Rider Achievements"
        description="Earned dynamically from your real logged maintenance bills, fuel refills, synced trips, odometer mileage, and safety vault."
      />

      <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
        <StatTile
          label="Unlocked Badges"
          value={
            <>
              <AnimatedMetric value={unlockedCount} zeroFallback="0" /> / {badges.length}
            </>
          }
          tone="orange"
          icon={<Award className="w-4 h-4" />}
        />
        <StatTile
          label="Completion Rate"
          value={
            <AnimatedMetric
              value={Math.round((unlockedCount / Math.max(1, badges.length)) * 100)}
              suffix="%"
              zeroFallback="0%"
            />
          }
          tone="cyan"
        />
        <StatTile
          label="Remaining Goals"
          value={<AnimatedMetric value={badges.length - unlockedCount} zeroFallback="0" />}
          tone="success"
        />
      </div>

      <div className="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-4">
        {badges.map((badge) => (
          <Card
            key={badge.title}
            accent={
              badge.isUnlocked
                ? badge.tone === 'cyan'
                  ? 'cyan'
                  : badge.tone === 'success'
                    ? 'success'
                    : 'orange'
                : 'none'
            }
            className={[
              'flex flex-col justify-between gap-4 hover:-translate-y-1 transition-transform duration-300',
              badge.isUnlocked ? 'shadow-[0_12px_28px_-14px_rgba(255,107,0,0.45)]' : '',
            ].join(' ')}
          >
            <div className="space-y-2.5">
              <div className="flex items-center justify-between gap-2">
                <Badge
                  tone={
                    badge.isUnlocked
                      ? badge.tone === 'cyan'
                        ? 'cyan'
                        : badge.tone === 'success'
                          ? 'success'
                          : 'orange'
                      : 'neutral'
                  }
                >
                  {badge.isUnlocked ? 'Unlocked' : 'Locked'}
                </Badge>
                {badge.isUnlocked ? (
                  <span className="animate-float-3d inline-flex">
                    <CheckCircle2 className="w-5 h-5 text-status-success" />
                  </span>
                ) : (
                  <Lock className="w-4 h-4 text-ink-muted" />
                )}
              </div>
              <h3 className="text-base font-extrabold tracking-wide text-ink-primary">
                {badge.title}
              </h3>
              <p className="text-xs text-ink-secondary leading-relaxed">{badge.description}</p>
            </div>
            <div className="pt-3 border-t border-subtle flex items-center justify-between text-xs">
              <span className="text-ink-muted">Progress</span>
              <span className="font-bold tabular-nums text-cyan">{badge.progressText}</span>
            </div>
          </Card>
        ))}
      </div>
    </div>
  );
}
