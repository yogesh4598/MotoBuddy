import { useMemo } from 'react';
import {
  AlertTriangle,
  Bell,
  Bot,
  CheckCircle2,
  FileWarning,
  Fuel,
  ShieldAlert,
  Wrench,
} from 'lucide-react';
import { Link } from 'react-router-dom';
import { Badge, Button, Card, EmptyState, PageHeader } from '../../components';
import { ROUTE_PATHS } from '../../routes/paths';
import { useRiderData } from '../../store';
import {
  analyzeFuelEconomy,
  computeDocumentExpiry,
  forecastComponentHealth,
  formatDistanceUnit,
} from '../../utilities/smartGarage';

interface AlertItem {
  id: string;
  severity: 'danger' | 'warning' | 'info' | 'success';
  category: string;
  title: string;
  description: string;
  ctaLabel: string;
  ctaTo: string;
}

export function NotificationsPage() {
  const { activeBike, maintenance, fuelEntries, documents, contacts, preferences } =
    useRiderData();

  const alerts = useMemo<AlertItem[]>(() => {
    const items: AlertItem[] = [];

    if (!activeBike) {
      items.push({
        id: 'missing-bike',
        severity: 'warning',
        category: 'Garage Setup',
        title: 'Add your active motorcycle',
        description:
          'Add your bike make, model, and odometer so MotoBuddy loads factory oil grades, tyre PSI, torque values, and wear forecasts.',
        ctaLabel: 'Set Up Bike',
        ctaTo: ROUTE_PATHS.garage,
      });
    }

    const forecasts = forecastComponentHealth(activeBike, maintenance);
    forecasts
      .filter((f) => f.isWarning)
      .forEach((f) => {
        items.push({
          id: `part-${f.componentName}`,
          severity: (f.healthPercent ?? 0) <= 15 ? 'danger' : 'warning',
          category: 'Predictive Maintenance',
          title: `${f.componentName}: ${f.statusLabel}`,
          description: `${f.healthPercent ?? 0}% estimated life remaining (${
            f.remainingKm !== null ? formatDistanceUnit(f.remainingKm, preferences, 0) : ''
          }). ${f.basisDescription}.`,
          ctaLabel: 'Log / View Service',
          ctaTo: ROUTE_PATHS.serviceHistory,
        });
      });

    maintenance
      .filter((m) => !m.isCompleted)
      .forEach((rec) => {
        items.push({
          id: `upcoming-${rec.id || rec.title}`,
          severity: 'info',
          category: 'Scheduled Reminder',
          title: rec.title,
          description: `Due at ${rec.odometerKm} km · Target date ${rec.date || 'Flexible'}.`,
          ctaLabel: 'View Schedule',
          ctaTo: ROUTE_PATHS.serviceHistory,
        });
      });

    const fuelReport = analyzeFuelEconomy(fuelEntries, activeBike);
    if (fuelReport.hasAnomaly) {
      items.push({
        id: 'fuel-anomaly',
        severity: 'warning',
        category: 'Fuel Anomaly',
        title: `Mileage dropped ${fuelReport.dropPercent}% vs baseline`,
        description: fuelReport.summary,
        ctaLabel: 'Ask AI Mechanic',
        ctaTo: `${ROUTE_PATHS.mechanic}?prompt=${encodeURIComponent(
          fuelReport.suggestedSymptomPrompt
        )}`,
      });
    }

    documents.forEach((doc) => {
      const expiry = computeDocumentExpiry(doc.expiryDate);
      if (expiry.status === 'EXPIRED' || expiry.status === 'EXPIRING_SOON') {
        items.push({
          id: `doc-${doc.id}`,
          severity: expiry.status === 'EXPIRED' ? 'danger' : 'warning',
          category: 'Document Expiry',
          title: `${doc.docType} ${
            expiry.status === 'EXPIRED' ? 'has expired' : `expires in ${expiry.daysLeft} days`
          }`,
          description: `Document ${doc.docNumber} · Expiry ${doc.expiryDate}. Renew before your next highway ride.`,
          ctaLabel: 'Open Vault',
          ctaTo: ROUTE_PATHS.documents,
        });
      }
    });

    if (contacts.length === 0) {
      items.push({
        id: 'missing-ice',
        severity: 'info',
        category: 'Safety Preparedness',
        title: 'No ICE Emergency Contact set',
        description: 'Add at least one trusted emergency contact to unlock one-tap SOS sharing.',
        ctaLabel: 'Add ICE Contact',
        ctaTo: ROUTE_PATHS.contacts,
      });
    }

    return items;
  }, [activeBike, maintenance, fuelEntries, documents, contacts, preferences]);

  return (
    <div className="space-y-6">
      <PageHeader
        kicker="Smart Alerts Engine"
        title="Notifications & Health Reminders"
        description="Real-time alerts generated directly from your motorcycle odometer, logged service bills, document expiry dates, and fuel refills."
      />

      {alerts.length === 0 ? (
        <EmptyState
          icon={<CheckCircle2 className="w-5 h-5 text-status-success" />}
          title="All bike & rider systems nominal"
          description="No overdue maintenance bills, expired documents, or fuel anomalies were detected across your synced records."
        />
      ) : (
        <div className="space-y-3">
          {alerts.map((alert) => {
            const Icon =
              alert.category === 'Fuel Anomaly'
                ? Fuel
                : alert.category === 'Document Expiry'
                  ? FileWarning
                  : alert.category === 'Safety Preparedness'
                    ? ShieldAlert
                    : alert.severity === 'danger'
                      ? AlertTriangle
                      : alert.category === 'Predictive Maintenance'
                        ? Wrench
                        : Bell;

            return (
              <Card
                key={alert.id}
                accent={
                  alert.severity === 'danger'
                    ? 'danger'
                    : alert.severity === 'warning'
                      ? 'warning'
                      : 'cyan'
                }
                className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4"
              >
                <div className="flex items-start gap-3.5">
                  <div className="h-10 w-10 rounded-xl bg-graphite border border-divider flex items-center justify-center shrink-0 mt-0.5">
                    <Icon
                      className={[
                        'w-5 h-5',
                        alert.severity === 'danger'
                          ? 'text-status-danger'
                          : alert.severity === 'warning'
                            ? 'text-status-warning'
                            : 'text-cyan',
                      ].join(' ')}
                    />
                  </div>
                  <div className="space-y-1">
                    <div className="flex items-center gap-2">
                      <Badge
                        tone={
                          alert.severity === 'danger'
                            ? 'danger'
                            : alert.severity === 'warning'
                              ? 'warning'
                              : 'cyan'
                        }
                      >
                        {alert.category}
                      </Badge>
                    </div>
                    <h3 className="text-sm font-extrabold text-ink-primary">{alert.title}</h3>
                    <p className="text-xs text-ink-secondary leading-relaxed">{alert.description}</p>
                  </div>
                </div>
                <Link to={alert.ctaTo} className="shrink-0">
                  <Button
                    variant={alert.severity === 'danger' ? 'danger' : 'primary'}
                    size="sm"
                    leftIcon={alert.category === 'Fuel Anomaly' ? <Bot className="w-3.5 h-3.5" /> : undefined}
                  >
                    {alert.ctaLabel}
                  </Button>
                </Link>
              </Card>
            );
          })}
        </div>
      )}
    </div>
  );
}
