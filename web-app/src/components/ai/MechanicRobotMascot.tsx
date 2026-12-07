import { Wrench } from 'lucide-react';

export type RobotMood = 'idle' | 'thinking' | 'warning' | 'solved';

interface MechanicRobotMascotProps {
  mood: RobotMood;
  size?: 'sm' | 'md' | 'lg';
  statusLabel?: string;
}

/**
 * Lightweight pure-SVG 3D-shaded Mechanic Robot mascot matching the Robo Workshop visual style.
 * Expressions, visor colors, eye animations, and wrench motion reflect real chat/fault state.
 */
export function MechanicRobotMascot({
  mood,
  size = 'md',
  statusLabel,
}: MechanicRobotMascotProps) {
  const px = size === 'sm' ? 48 : size === 'lg' ? 84 : 64;

  const accentHex =
    mood === 'warning'
      ? '#FF4D57'
      : mood === 'solved'
        ? '#2ED573'
        : mood === 'thinking'
          ? '#FF6B00'
          : '#00D4FF';

  const glowClass =
    mood === 'warning'
      ? 'border-status-danger/55 bg-surface-danger/60 shadow-[0_0_24px_-8px_rgba(255,77,87,0.7)]'
      : mood === 'solved'
        ? 'border-status-success/55 bg-status-success/10 shadow-[0_0_24px_-8px_rgba(46,213,115,0.6)]'
        : mood === 'thinking'
          ? 'border-brand/60 bg-brand/15 shadow-[0_0_24px_-8px_rgba(255,107,0,0.75)]'
          : 'border-cyan/50 bg-cyan/10 shadow-[0_0_24px_-8px_rgba(0,212,255,0.55)]';

  return (
    <div className="inline-flex items-center gap-3 shrink-0">
      <div
        className={[
          'relative rounded-2xl border p-2 flex items-center justify-center animate-float-3d',
          glowClass,
        ].join(' ')}
      >
        <svg
          width={px}
          height={px}
          viewBox="0 0 64 64"
          fill="none"
          aria-label={`AI Mechanic Robot (${mood})`}
          className="overflow-visible"
        >
          <defs>
            <radialGradient id="motoRoboDome" cx="35%" cy="28%" r="72%">
              <stop offset="0%" stopColor="#465068" />
              <stop offset="55%" stopColor="#232834" />
              <stop offset="100%" stopColor="#12161E" />
            </radialGradient>
            <linearGradient id="motoRoboOrange" x1="0" y1="0" x2="1" y2="1">
              <stop offset="0%" stopColor="#FF9338" />
              <stop offset="100%" stopColor="#E65A00" />
            </linearGradient>
          </defs>

          {/* Ground glow */}
          <ellipse cx="32" cy="59" rx="18" ry="3.2" fill={accentHex} opacity="0.24" />

          {/* Antenna */}
          <line x1="32" y1="12" x2="32" y2="5" stroke="#FF9338" strokeWidth="2.8" strokeLinecap="round" />
          <circle cx="32" cy="4.5" r="3.2" fill={accentHex} className={mood === 'thinking' ? 'animate-ping' : ''} />
          <circle cx="32" cy="4.5" r="2.6" fill="#FFFFFF" opacity="0.7" />

          {/* Ear caps */}
          <rect x="7.5" y="21" width="5.5" height="11" rx="2.5" fill="url(#motoRoboOrange)" />
          <rect x="51" y="21" width="5.5" height="11" rx="2.5" fill="url(#motoRoboOrange)" />

          {/* 3D Helmet Head */}
          <rect
            x="12"
            y="12"
            width="40"
            height="30"
            rx="11"
            fill="url(#motoRoboDome)"
            stroke={accentHex}
            strokeWidth="1.6"
          />

          {/* Visor */}
          <rect x="17" y="18.5" width="30" height="16.5" rx="6" fill="#0B0F17" />

          {/* Mood Expressions */}
          {mood === 'solved' ? (
            <>
              <path
                d="M21 28 Q24.5 23 28 28"
                stroke="#2ED573"
                strokeWidth="2.6"
                strokeLinecap="round"
                fill="none"
              />
              <path
                d="M36 28 Q39.5 23 43 28"
                stroke="#2ED573"
                strokeWidth="2.6"
                strokeLinecap="round"
                fill="none"
              />
            </>
          ) : mood === 'warning' ? (
            <>
              <circle cx="24.5" cy="27" r="3.6" fill="#FF4D57" />
              <circle cx="39.5" cy="27" r="3.6" fill="#FF4D57" />
              <line x1="20" y1="22" x2="28" y2="24.5" stroke="#FFB020" strokeWidth="2.2" strokeLinecap="round" />
              <line x1="44" y1="22" x2="36" y2="24.5" stroke="#FFB020" strokeWidth="2.2" strokeLinecap="round" />
            </>
          ) : (
            <g className={mood === 'thinking' ? 'animate-pulse' : ''}>
              <circle cx={mood === 'thinking' ? 25.5 : 24.5} cy="26.8" r="4.5" fill={accentHex} opacity="0.28" />
              <circle cx={mood === 'thinking' ? 40.5 : 39.5} cy="26.8" r="4.5" fill={accentHex} opacity="0.28" />
              <circle cx={mood === 'thinking' ? 25.5 : 24.5} cy="26.8" r="3.2" fill={accentHex} />
              <circle cx={mood === 'thinking' ? 40.5 : 39.5} cy="26.8" r="3.2" fill={accentHex} />
              <circle cx={mood === 'thinking' ? 24.5 : 23.5} cy="25.6" r="1.1" fill="#FFFFFF" />
              <circle cx={mood === 'thinking' ? 39.5 : 38.5} cy="25.6" r="1.1" fill="#FFFFFF" />
            </g>
          )}

          {/* Chest Chassis */}
          <rect x="20" y="44" width="24" height="10" rx="4.5" fill="url(#motoRoboOrange)" />
        </svg>

        {/* Animated floating 3D wrench badge */}
        <span
          className={[
            'absolute -bottom-1.5 -right-1.5 h-6 w-6 rounded-lg border border-highlight/40 bg-carbon text-brand flex items-center justify-center shadow-[0_3px_8px_rgba(0,0,0,0.8)]',
            mood === 'thinking' ? 'animate-spin' : 'transition-transform duration-300 hover:rotate-12',
          ].join(' ')}
        >
          <Wrench className="w-3.5 h-3.5" />
        </span>
      </div>

      {statusLabel && (
        <div className="min-w-0">
          <p className="text-[10px] font-extrabold uppercase tracking-[0.14em]" style={{ color: accentHex }}>
            Robo Workshop · {mood.toUpperCase()}
          </p>
          <p className="text-xs font-semibold text-ink-secondary truncate">{statusLabel}</p>
        </div>
      )}
    </div>
  );
}
