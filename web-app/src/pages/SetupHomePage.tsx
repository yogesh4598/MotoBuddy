import { Bike, CheckCircle2, Server } from 'lucide-react';
import { ENV_CONFIG } from '../utilities/env';

export function SetupHomePage() {
  return (
    <main className="min-h-screen bg-[#0A0D12] text-[#F6F8FB] flex items-center justify-center p-6">
      <section className="w-full max-w-xl rounded-2xl border border-[#2C3545] bg-[#1A202B] p-8 shadow-xl">
        <div className="flex items-center gap-3 mb-4">
          <div className="h-11 w-11 rounded-xl bg-[#FF6B00] text-[#0A0D12] flex items-center justify-center">
            <Bike className="w-6 h-6" />
          </div>
          <div>
            <p className="text-xs font-bold tracking-widest uppercase text-[#FF6B00]">
              MotoBuddy 2 Web
            </p>
            <h1 className="text-xl font-bold">React + Vite + TypeScript Initialized</h1>
          </div>
        </div>

        <p className="text-sm text-[#A9B3C1] leading-relaxed mb-6">
          Project scaffold is running cleanly alongside the existing Android app and PHP/MySQL backend.
        </p>

        <div className="space-y-3 rounded-xl border border-[#222A37] bg-[#131720] p-4 text-sm">
          <div className="flex items-center justify-between gap-4">
            <span className="flex items-center gap-2 text-[#A9B3C1]">
              <Server className="w-4 h-4 text-[#00D4FF]" />
              Configured PHP Base URL
            </span>
            <code className="text-[#00D4FF] font-mono text-xs">{ENV_CONFIG.apiBaseUrl}</code>
          </div>
          <div className="flex items-center justify-between gap-4">
            <span className="flex items-center gap-2 text-[#A9B3C1]">
              <CheckCircle2 className="w-4 h-4 text-[#2ED573]" />
              Stack
            </span>
            <span className="text-xs font-semibold text-[#2ED573]">
              React · Vite · TS · Tailwind · Router · Axios · Lucide
            </span>
          </div>
        </div>
      </section>
    </main>
  );
}
