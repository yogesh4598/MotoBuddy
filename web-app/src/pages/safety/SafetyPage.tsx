import { useState } from 'react';
import {
  AlertTriangle,
  Copy,
  FileCheck2,
  HeartPulse,
  LocateFixed,
  PhoneCall,
  ShieldAlert,
  Users,
} from 'lucide-react';
import { Link } from 'react-router-dom';
import {
  Badge,
  Button,
  Card,
  EmptyState,
  PageHeader,
  SectionHeader,
  SlideDeckCarousel,
} from '../../components';
import { ROUTE_PATHS } from '../../routes/paths';
import { publicGeoWeatherService } from '../../services';
import { useAuth, useRiderData, useToast } from '../../store';
import { computeDocumentExpiry, displayBikeTitle } from '../../utilities/smartGarage';

export function SafetyPage() {
  const { user } = useAuth();
  const { activeBike, contacts, documents } = useRiderData();
  const { showToast } = useToast();

  const [locLoading, setLocLoading] = useState(false);
  const [sosCoords, setSosCoords] = useState<{ lat: number; lon: number; label: string } | null>(
    null
  );

  async function handleCaptureSosLocation() {
    if (!('geolocation' in navigator)) {
      showToast({
        type: 'warning',
        title: 'Geolocation unsupported',
        message: 'Your browser does not provide live GPS coordinates.',
      });
      return;
    }
    setLocLoading(true);
    try {
      const pos = await new Promise<GeolocationPosition>((resolve, reject) => {
        navigator.geolocation.getCurrentPosition(resolve, reject, {
          enableHighAccuracy: true,
          timeout: 9000,
        });
      });
      const label = await publicGeoWeatherService.reverseGeocode(
        pos.coords.latitude,
        pos.coords.longitude
      );
      setSosCoords({ lat: pos.coords.latitude, lon: pos.coords.longitude, label });
      showToast({ type: 'success', title: 'GPS location ready', message: label });
    } catch {
      showToast({
        type: 'error',
        title: 'Location permission denied',
        message: 'Enable location permission to attach GPS coordinates to SOS messages.',
      });
    } finally {
      setLocLoading(false);
    }
  }

  const riderName = user?.name || 'MotoBuddy Rider';
  const bikeName = displayBikeTitle(activeBike);
  const mapsPin = sosCoords
    ? `https://www.openstreetmap.org/?mlat=${sosCoords.lat.toFixed(6)}&mlon=${sosCoords.lon.toFixed(
        6
      )}#map=16/${sosCoords.lat.toFixed(6)}/${sosCoords.lon.toFixed(6)}`
    : 'Location pending';

  const sosMessage = `EMERGENCY SOS from ${riderName} (${bikeName}). I need assistance.${
    sosCoords ? ` Approximate area: ${sosCoords.label}. Map pin: ${mapsPin}` : ''
  }`;

  async function handleCopySos() {
    try {
      await navigator.clipboard.writeText(sosMessage);
      showToast({
        type: 'success',
        title: 'SOS message copied',
        message: 'Paste into WhatsApp, SMS, or Messenger.',
      });
    } catch {
      showToast({ type: 'error', title: 'Clipboard blocked', message: 'Select and copy the message manually.' });
    }
  }

  const validDocs = documents.filter((d) => computeDocumentExpiry(d.expiryDate).status === 'VALID').length;

  return (
    <div className="space-y-6">
      <PageHeader
        kicker="Emergency Response & Preparedness"
        title="Rider Safety & SOS Console"
        description="Quick-dial national helplines, capture live GPS SOS coordinates for ICE contacts, and verify critical bike documents before heading out."
        actions={
          <div className="flex items-center gap-2">
            <Link to={ROUTE_PATHS.contacts}>
              <Button variant="secondary" size="sm" leftIcon={<Users className="w-3.5 h-3.5" />}>
                ICE Contacts ({contacts.length})
              </Button>
            </Link>
            <Link to={ROUTE_PATHS.documents}>
              <Button variant="cyan" size="sm" leftIcon={<FileCheck2 className="w-3.5 h-3.5" />}>
                Document Vault ({documents.length})
              </Button>
            </Link>
          </div>
        }
      />

      {/* Safety Protocol & SOS Slides */}
      <SlideDeckCarousel
        slides={[
          {
            id: 'safety-sos',
            badge: 'Live GPS SOS',
            title: 'Capture & Share SOS Location Pin',
            subtitle: 'Lock current GPS coordinates and generate a 1-tap emergency broadcast message for contacts.',
            metric: sosCoords ? 'GPS Locked' : '112 / 108',
            tone: 'danger',
            icon: <LocateFixed className="w-3.5 h-3.5" />,
            actionLabel: locLoading ? 'Locating...' : 'Capture GPS Pin',
            onAction: () => void handleCaptureSosLocation(),
          },
          {
            id: 'safety-ice',
            badge: 'ICE Network',
            title: `${contacts.length} Emergency Contact(s) Synced`,
            subtitle: 'Keep trusted family & riding buddies ready with one-tap calling and SOS SMS templates.',
            metric: `${contacts.length} Contacts`,
            tone: 'warning',
            icon: <Users className="w-3.5 h-3.5" />,
            actionLabel: 'Manage ICE Contacts',
            to: ROUTE_PATHS.contacts,
          },
          {
            id: 'safety-docs',
            badge: 'Paperwork Vault',
            title: `${validDocs} of ${documents.length} Vehicle Documents Valid`,
            subtitle: 'Verify RC, Insurance & PUC expiry dates before long highway runs.',
            metric: `${validDocs}/${documents.length} Valid`,
            tone: 'cyan',
            icon: <FileCheck2 className="w-3.5 h-3.5" />,
            actionLabel: 'Inspect Docs Vault',
            to: ROUTE_PATHS.documents,
          },
        ]}
      />

      {/* Emergency Helplines */}
      <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
        <Card accent="danger" className="flex items-center justify-between gap-3">
          <div>
            <Badge tone="danger">National ERSS</Badge>
            <p className="text-2xl font-extrabold text-ink-primary mt-2">112</p>
            <p className="text-xs text-ink-secondary">Unified Police &amp; Fire Dispatch</p>
          </div>
          <a href="tel:112">
            <Button variant="danger" leftIcon={<PhoneCall className="w-4 h-4" />}>
              Call 112
            </Button>
          </a>
        </Card>

        <Card accent="warning" className="flex items-center justify-between gap-3">
          <div>
            <Badge tone="warning">Medical Ambulance</Badge>
            <p className="text-2xl font-extrabold text-ink-primary mt-2">108</p>
            <p className="text-xs text-ink-secondary">Emergency Trauma Ambulance</p>
          </div>
          <a href="tel:108">
            <Button variant="primary" leftIcon={<HeartPulse className="w-4 h-4" />}>
              Call 108
            </Button>
          </a>
        </Card>

        <Card accent="cyan" className="flex items-center justify-between gap-3">
          <div>
            <Badge tone="cyan">Highway Helpline</Badge>
            <p className="text-2xl font-extrabold text-ink-primary mt-2">1033</p>
            <p className="text-xs text-ink-secondary">NHAI Breakdown &amp; Tow Support</p>
          </div>
          <a href="tel:1033">
            <Button variant="cyan" leftIcon={<ShieldAlert className="w-4 h-4" />}>
              Call 1033
            </Button>
          </a>
        </Card>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        {/* Live GPS SOS Composer */}
        <Card className="lg:col-span-6 space-y-4">
          <SectionHeader
            title="Live GPS SOS Broadcast"
            subtitle="Desktop & mobile browser clipboard / SMS share"
            action={
              <Button
                variant="cyan"
                size="sm"
                leftIcon={<LocateFixed className="w-3.5 h-3.5" />}
                onClick={() => void handleCaptureSosLocation()}
                isLoading={locLoading}
              >
                Lock GPS Pin
              </Button>
            }
          />

          <div className="rounded-xl border border-divider bg-graphite p-4 text-xs text-ink-secondary space-y-2">
            <p className="font-bold uppercase tracking-wider text-ink-muted">Composed SOS Alert</p>
            <p className="text-sm text-ink-primary leading-relaxed select-all">{sosMessage}</p>
          </div>

          <div className="flex flex-wrap items-center gap-2.5">
            <Button variant="primary" leftIcon={<Copy className="w-4 h-4" />} onClick={() => void handleCopySos()}>
              Copy SOS Text &amp; Pin
            </Button>
            {contacts[0]?.phone && (
              <a
                href={`sms:${encodeURIComponent(contacts[0].phone)}?body=${encodeURIComponent(
                  sosMessage
                )}`}
              >
                <Button variant="danger" leftIcon={<AlertTriangle className="w-4 h-4" />}>
                  SMS {contacts[0].name}
                </Button>
              </a>
            )}
          </div>
        </Card>

        {/* Quick ICE Contacts */}
        <Card className="lg:col-span-6 space-y-4">
          <SectionHeader
            title="In Case of Emergency (ICE)"
            subtitle={`${validDocs}/${documents.length} bike documents valid`}
            action={
              <Link to={ROUTE_PATHS.contacts}>
                <Button variant="secondary" size="sm">
                  Manage
                </Button>
              </Link>
            }
          />

          {contacts.length === 0 ? (
            <EmptyState
              icon={<Users className="w-5 h-5" />}
              title="No emergency contacts configured"
              description="Add at least one family member or riding buddy so their number is one tap away during emergencies."
              action={
                <Link to={ROUTE_PATHS.contacts}>
                  <Button variant="primary" size="sm">
                    Add ICE Contact
                  </Button>
                </Link>
              }
            />
          ) : (
            <div className="space-y-2.5">
              {contacts.map((contact) => (
                <div
                  key={contact.id}
                  className="rounded-xl border border-subtle bg-graphite p-3.5 flex items-center justify-between gap-3"
                >
                  <div>
                    <p className="text-sm font-bold text-ink-primary">{contact.name}</p>
                    <p className="text-xs text-ink-muted">
                      {contact.relationship} · {contact.phone}
                    </p>
                  </div>
                  <div className="flex items-center gap-2">
                    <a href={`sms:${encodeURIComponent(contact.phone)}?body=${encodeURIComponent(sosMessage)}`}>
                      <Button variant="secondary" size="sm">
                        SMS
                      </Button>
                    </a>
                    <a href={`tel:${encodeURIComponent(contact.phone)}`}>
                      <Button variant="danger" size="sm" leftIcon={<PhoneCall className="w-3.5 h-3.5" />}>
                        Call
                      </Button>
                    </a>
                  </div>
                </div>
              ))}
            </div>
          )}
        </Card>
      </div>

      {/* Accident Assistance Checklist */}
      <Card>
        <SectionHeader title="Roadside Incident Protocol" />
        <div className="mt-4 grid grid-cols-1 md:grid-cols-3 gap-3 text-xs text-ink-secondary">
          <div className="rounded-xl border border-subtle bg-graphite p-3.5 space-y-1">
            <p className="font-bold text-brand">1. Secure Scene First</p>
            <p className="leading-relaxed">
              Move away from live traffic lanes, switch on hazard lights, and keep your helmet on until traffic settles unless breathing is obstructed.
            </p>
          </div>
          <div className="rounded-xl border border-subtle bg-graphite p-3.5 space-y-1">
            <p className="font-bold text-cyan">2. Share Pin Before Moving</p>
            <p className="leading-relaxed">
              Lock your OpenStreetMap GPS coordinates above and send it to your primary ICE contact or call 112 / 108 immediately.
            </p>
          </div>
          <div className="rounded-xl border border-subtle bg-graphite p-3.5 space-y-1">
            <p className="font-bold text-status-success">3. Insurance &amp; Inspection</p>
            <p className="leading-relaxed">
              Keep photos of RC, Insurance, PUC, and DL handy in the Documents Vault and photograph vehicle positions before recovery towing.
            </p>
          </div>
        </div>
      </Card>
    </div>
  );
}
