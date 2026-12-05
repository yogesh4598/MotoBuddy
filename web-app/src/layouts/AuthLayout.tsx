import { Bike, Bot, Map, ShieldCheck } from 'lucide-react';
import { Outlet } from 'react-router-dom';
import { ToastViewport } from '../components';

const AUTH_HIGHLIGHTS = [
  {
    icon: Map,
    title: 'OpenStreetMap & Live Telemetry',
    desc: 'Interactive MapLibre routing, weather forecasts, fuel efficiency and ride logs.',
  },
  {
    icon: Bot,
    title: '16-Domain AI Mechanic & Diagnostics',
    desc: 'Fault triage, 40-bike factory torque specs, bill scanning and acoustic FFT.',
  },
  {
    icon: ShieldCheck,
    title: 'Unified Rider Account Sync',
    desc: 'Sign in with the same MotoBuddy credentials shared with your Android app.',
  },
];

export function AuthLayout() {
  return (
    <div className="min-h-screen bg-midnight text-ink-primary grid grid-cols-1 lg:grid-cols-12">
      {/* Left Brand Showcase Panel */}
      <aside className="hidden lg:flex lg:col-span-5 bg-graphite border-r border-divider flex-col justify-between p-10">
        <div>
          <div className="flex items-center gap-3 mb-10">
            <div className="h-11 w-11 rounded-xl bg-brand text-midnight flex items-center justify-center">
              <Bike className="w-6 h-6" />
            </div>
            <div>
              <p className="text-base font-extrabold tracking-tight">MotoBuddy 2</p>
              <p className="text-[11px] font-bold uppercase tracking-[0.14em] text-brand">
                Rider Companion Web
              </p>
            </div>
          </div>

          <h1 className="text-3xl font-extrabold tracking-tight leading-tight text-ink-primary">
            Garage intelligence, route planning &amp; AI diagnostics on every screen.
          </h1>
          <p className="mt-4 text-sm text-ink-secondary leading-relaxed">
            Connected directly to your existing MotoBuddy PHP REST API and MySQL database.
          </p>

          <ul className="mt-10 space-y-5">
            {AUTH_HIGHLIGHTS.map((item) => {
              const Icon = item.icon;
              return (
                <li key={item.title} className="flex items-start gap-3.5">
                  <div className="h-9 w-9 rounded-xl border border-divider bg-surface text-cyan flex items-center justify-center shrink-0">
                    <Icon className="w-4 h-4" />
                  </div>
                  <div>
                    <p className="text-sm font-bold text-ink-primary">{item.title}</p>
                    <p className="text-xs text-ink-secondary mt-0.5 leading-relaxed">{item.desc}</p>
                  </div>
                </li>
              );
            })}
          </ul>
        </div>

        <p className="text-xs text-ink-muted">
          Shared platform architecture · Android + React Web -&gt; PHP + MySQL
        </p>
      </aside>

      {/* Right Authentication Form Container */}
      <main className="lg:col-span-7 flex flex-col items-center justify-center px-4 py-10 sm:px-8">
        <div className="w-full max-w-md">
          <div className="flex lg:hidden items-center justify-center gap-2.5 mb-8">
            <div className="h-9 w-9 rounded-xl bg-brand text-midnight flex items-center justify-center">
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
