import { Bike, Bot, Map, ShieldCheck } from 'lucide-react';
import { Outlet } from 'react-router-dom';
import { ToastViewport, SlideDeckCarousel } from '../components';
import { BIKE_SPECS_CATALOG } from '../utilities/bikeSpecsCatalog';

const AUTH_HIGHLIGHTS = [
  {
    icon: Map,
    title: 'OpenStreetMap & Live Telemetry',
    desc: 'Interactive MapLibre routing, weather forecasts, fuel efficiency and ride logs.',
  },
  {
    icon: Bot,
    title: '16-Domain AI Mechanic & Diagnostics',
    desc: `Fault triage, ${BIKE_SPECS_CATALOG.length}-bike factory torque specs, bill scanning and acoustic FFT.`,
  },
  {
    icon: ShieldCheck,
    title: 'Unified Rider Account Sync',
    desc: 'Sign in with the same MotoBuddy credentials shared with your Android app.',
  },
];

export function AuthLayout() {
  return (
    <div className="min-h-screen bg-carbon text-ink-primary grid grid-cols-1 lg:grid-cols-12">
      {/* Left Brand Showcase Panel */}
      <aside className="hidden lg:flex lg:col-span-5 relative overflow-hidden bg-graphite border-r border-divider cockpit-grid-bg flex-col justify-between p-10">
        <div
          aria-hidden="true"
          className="pointer-events-none absolute -top-24 -left-24 h-80 w-80 rounded-full bg-brand/15 blur-3xl"
        />
        <div
          aria-hidden="true"
          className="pointer-events-none absolute bottom-10 -right-24 h-72 w-72 rounded-full bg-cyan/10 blur-3xl"
        />

        <div className="relative z-10">
          <div className="flex items-center justify-between gap-3 mb-10">
            <div className="flex items-center gap-3">
              <div className="h-11 w-11 rounded-xl bg-gradient-to-br from-brand-light via-brand to-brand-deep text-midnight flex items-center justify-center shadow-[0_8px_22px_-4px_rgba(255,107,0,0.75)]">
                <Bike className="w-6 h-6" />
              </div>
              <div>
                <p className="text-base font-extrabold tracking-tight">MotoBuddy 2</p>
                <p className="text-[11px] font-bold uppercase tracking-[0.14em] text-brand">
                  Telemetry OS · Web
                </p>
              </div>
            </div>
            <span className="inline-flex items-center gap-1.5 rounded-full border border-status-success/40 bg-status-success/10 px-2.5 py-1 text-[10px] font-bold uppercase tracking-wider text-status-success">
              <span className="h-1.5 w-1.5 rounded-full bg-status-success animate-pulse" />
              Live Sync
            </span>
          </div>

          <h1 className="text-3xl xl:text-[34px] font-extrabold tracking-tight leading-[1.15] text-ink-primary">
            Precision garage intelligence, live routing &amp; AI diagnostics.
          </h1>
          <p className="mt-4 text-sm text-ink-secondary leading-relaxed">
            Connected directly to your MotoBuddy PHP API, MySQL cloud garage, and local FastAPI diagnostic engine.
          </p>

          <div className="mt-6 flex flex-wrap gap-2">
            <span className="rounded-lg border border-divider bg-surface/80 px-2.5 py-1 text-[11px] font-mono font-semibold text-ink-primary">
              {BIKE_SPECS_CATALOG.length}+ Bike Specs
            </span>
            <span className="rounded-lg border border-divider bg-surface/80 px-2.5 py-1 text-[11px] font-mono font-semibold text-cyan">
              16 AI Fault Domains
            </span>
            <span className="rounded-lg border border-divider bg-surface/80 px-2.5 py-1 text-[11px] font-mono font-semibold text-brand">
              OSRM + MapLibre
            </span>
          </div>

          <div className="mt-7">
            <SlideDeckCarousel
              slides={AUTH_HIGHLIGHTS.map((item, idx) => ({
                id: `auth-slide-${idx}`,
                badge: idx === 0 ? 'Maps & Telemetry' : idx === 1 ? 'AI Diagnostics' : 'Cloud Sync',
                title: item.title,
                subtitle: item.desc,
                metric: idx === 0 ? 'Live GPS' : idx === 1 ? `${BIKE_SPECS_CATALOG.length}+ Bikes` : 'MySQL',
                tone: idx === 0 ? 'orange' : idx === 1 ? 'cyan' : 'success',
              }))}
            />
          </div>
        </div>

        <p className="relative z-10 text-xs font-mono text-ink-muted">
          Unified Rider Platform · Android + Web -&gt; PHP + FastAPI
        </p>
      </aside>

      {/* Right Authentication Form Container */}
      <main className="lg:col-span-7 flex flex-col items-center justify-center px-4 py-10 sm:px-8">
        <div className="w-full max-w-md">
          <div className="flex lg:hidden items-center justify-center gap-2.5 mb-8">
            <div className="h-9 w-9 rounded-xl bg-gradient-to-br from-brand-light to-brand-deep text-midnight flex items-center justify-center shadow-[0_6px_18px_-4px_rgba(255,107,0,0.7)]">
              <Bike className="w-5 h-5" />
            </div>
            <span className="text-lg font-extrabold tracking-tight">MotoBuddy 2</span>
          </div>
          <Outlet />
        </div>
      </main>

      <ToastViewport />
    </div>
  );
}
