import { type ReactNode, useEffect, useRef, useState } from 'react';
import { ChevronLeft, ChevronRight } from 'lucide-react';
import { Link } from 'react-router-dom';
import { Button } from './Button';

export interface SlideDeckEntry {
  id: string;
  badge: string;
  title: string;
  subtitle: string;
  metric?: string;
  tone?: 'orange' | 'cyan' | 'success' | 'warning' | 'danger';
  icon?: ReactNode;
  actionLabel?: string;
  to?: string;
  onAction?: () => void;
}

interface SlideDeckCarouselProps {
  slides: SlideDeckEntry[];
  autoPlayMs?: number;
  className?: string;
}

const toneRing: Record<NonNullable<SlideDeckEntry['tone']>, string> = {
  orange: 'border-brand/50 from-brand/20 via-surface to-graphite',
  cyan: 'border-cyan/50 from-cyan/20 via-surface to-graphite',
  success: 'border-status-success/45 from-status-success/18 via-surface to-graphite',
  warning: 'border-status-warning/50 from-status-warning/20 via-surface to-graphite',
  danger: 'border-status-danger/55 from-status-danger/22 via-surface to-graphite',
};

const toneBadge: Record<NonNullable<SlideDeckEntry['tone']>, string> = {
  orange: 'border-brand/45 bg-brand/15 text-brand',
  cyan: 'border-cyan/45 bg-cyan/15 text-cyan',
  success: 'border-status-success/45 bg-status-success/15 text-status-success',
  warning: 'border-status-warning/45 bg-status-warning/15 text-status-warning',
  danger: 'border-status-danger/50 bg-status-danger/15 text-status-danger',
};

const toneDot: Record<NonNullable<SlideDeckEntry['tone']>, string> = {
  orange: 'bg-brand shadow-[0_0_10px_rgba(255,107,0,0.85)]',
  cyan: 'bg-cyan shadow-[0_0_10px_rgba(0,212,255,0.85)]',
  success: 'bg-status-success shadow-[0_0_10px_rgba(46,213,115,0.8)]',
  warning: 'bg-status-warning shadow-[0_0_10px_rgba(255,176,32,0.8)]',
  danger: 'bg-status-danger shadow-[0_0_10px_rgba(255,77,87,0.85)]',
};

export function SlideDeckCarousel({
  slides,
  autoPlayMs = 4600,
  className = '',
}: SlideDeckCarouselProps) {
  const [active, setActive] = useState(0);
  const [paused, setPaused] = useState(false);
  const touchStartX = useRef<number | null>(null);

  useEffect(() => {
    if (slides.length <= 1 || paused || autoPlayMs <= 0) return;
    const timer = window.setInterval(() => {
      setActive((prev) => (prev + 1) % slides.length);
    }, autoPlayMs);
    return () => window.clearInterval(timer);
  }, [slides.length, paused, autoPlayMs]);

  if (slides.length === 0) return null;

  const safeIndex = active % slides.length;
  const prevIndex = (safeIndex - 1 + slides.length) % slides.length;
  const nextIndex = (safeIndex + 1) % slides.length;
  const current = slides[safeIndex];
  const prevSlide = slides.length >= 3 ? slides[prevIndex] : null;
  const nextSlide = slides.length >= 2 ? slides[nextIndex] : null;
  const tone = current.tone ?? 'orange';

  const stepPrev = () => setActive((prev) => (prev - 1 + slides.length) % slides.length);
  const stepNext = () => setActive((prev) => (prev + 1) % slides.length);

  return (
    <div
      className={['relative', className].filter(Boolean).join(' ')}
      onMouseEnter={() => setPaused(true)}
      onMouseLeave={() => setPaused(false)}
      onTouchStart={(e) => {
        touchStartX.current = e.touches[0]?.clientX ?? null;
      }}
      onTouchEnd={(e) => {
        if (touchStartX.current === null || slides.length <= 1) return;
        const delta = (e.changedTouches[0]?.clientX ?? touchStartX.current) - touchStartX.current;
        touchStartX.current = null;
        if (delta < -36) stepNext();
        else if (delta > 36) stepPrev();
      }}
    >
      <div className="flex items-stretch gap-3 [perspective:1200px]">
        {/* Left 3D Coverflow Peek Card */}
        {prevSlide && (
          <button
            type="button"
            onClick={stepPrev}
            aria-label={`Preview previous slide: ${prevSlide.title}`}
            style={{ transform: 'perspective(1100px) rotateY(18deg) scale(0.92)' }}
            className={[
              'hidden xl:flex w-44 shrink-0 flex-col justify-between rounded-2xl border p-4 text-left bg-gradient-to-br opacity-55 hover:opacity-85 transition-all duration-500 cursor-pointer select-none',
              'shadow-[0_14px_28px_-14px_rgba(0,0,0,0.8)]',
              toneRing[prevSlide.tone ?? 'orange'],
            ].join(' ')}
          >
            <span
              className={[
                'inline-flex w-fit items-center gap-1 rounded-full border px-2 py-0.5 text-[9px] font-extrabold uppercase tracking-wider',
                toneBadge[prevSlide.tone ?? 'orange'],
              ].join(' ')}
            >
              {prevSlide.icon}
              {prevSlide.badge}
            </span>
            <div className="space-y-1">
              <p className="text-xs font-extrabold text-ink-primary line-clamp-2">{prevSlide.title}</p>
              {prevSlide.metric && (
                <p className="text-[10px] font-mono text-ink-muted truncate">{prevSlide.metric}</p>
              )}
            </div>
          </button>
        )}

        {/* Active Center 3D Slide */}
        <div
          key={current.id}
          className={[
            'relative z-20 flex-1 min-w-0 overflow-hidden rounded-2xl border p-5 sm:p-6 bg-gradient-to-br cockpit-grid-bg animate-fade-slide',
            'shadow-[inset_0_1px_0_rgba(255,255,255,0.12),0_7px_0_#05070B,0_22px_46px_-14px_rgba(0,0,0,0.85)]',
            toneRing[tone],
          ].join(' ')}
        >
          <div className="flex flex-col md:flex-row md:items-center md:justify-between gap-4">
            <div className="space-y-2.5 min-w-0">
              <div className="flex flex-wrap items-center gap-2">
                <span
                  className={[
                    'inline-flex items-center gap-1.5 rounded-full border px-2.5 py-0.5 text-[10px] font-extrabold uppercase tracking-[0.12em]',
                    toneBadge[tone],
                  ].join(' ')}
                >
                  {current.icon}
                  {current.badge}
                </span>
                {current.metric && (
                  <span className="rounded-lg border border-divider bg-carbon/85 px-2.5 py-0.5 font-mono text-[11px] font-bold text-ink-primary">
                    {current.metric}
                  </span>
                )}
                <span className="text-[11px] font-mono text-ink-muted">
                  {String(safeIndex + 1).padStart(2, '0')} / {String(slides.length).padStart(2, '0')}
                </span>
              </div>

              <h3 className="text-lg sm:text-xl font-extrabold tracking-tight text-ink-primary truncate">
                {current.title}
              </h3>
              <p className="text-xs sm:text-sm text-ink-secondary max-w-2xl leading-relaxed">
                {current.subtitle}
              </p>
            </div>

            <div className="flex flex-wrap items-center gap-2 shrink-0">
              {current.actionLabel && current.to ? (
                <Link to={current.to}>
                  <Button variant={tone === 'cyan' ? 'cyan' : tone === 'danger' ? 'danger' : 'primary'} size="sm">
                    {current.actionLabel}
                  </Button>
                </Link>
              ) : current.actionLabel && current.onAction ? (
                <Button
                  variant={tone === 'cyan' ? 'cyan' : tone === 'danger' ? 'danger' : 'primary'}
                  size="sm"
                  onClick={current.onAction}
                >
                  {current.actionLabel}
                </Button>
              ) : null}

              {slides.length > 1 && (
                <div className="flex items-center gap-1.5">
                  <Button
                    variant="secondary"
                    size="sm"
                    aria-label="Previous slide"
                    onClick={stepPrev}
                  >
                    <ChevronLeft className="w-4 h-4" />
                  </Button>
                  <Button
                    variant="secondary"
                    size="sm"
                    aria-label="Next slide"
                    onClick={stepNext}
                  >
                    <ChevronRight className="w-4 h-4" />
                  </Button>
                </div>
              )}
            </div>
          </div>

          {slides.length > 1 && (
            <div className="mt-4 pt-3 border-t border-white/[0.07] flex flex-wrap items-center justify-between gap-2">
              <div className="flex items-center gap-1.5">
                {slides.map((s, idx) => {
                  const isCur = idx === safeIndex;
                  return (
                    <button
                      key={s.id}
                      type="button"
                      aria-label={`Go to slide ${idx + 1}: ${s.title}`}
                      onClick={() => setActive(idx)}
                      className={[
                        'h-2 rounded-full transition-all duration-300 ease-[cubic-bezier(0.34,1.56,0.64,1)] cursor-pointer',
                        isCur ? `w-7 ${toneDot[tone]}` : 'w-2 bg-highlight hover:bg-ink-secondary',
                      ].join(' ')}
                    />
                  );
                })}
              </div>
              <span className="text-[10px] font-mono uppercase tracking-wider text-ink-muted">
                {paused ? 'Paused' : '3D Coverflow Deck'}
              </span>
            </div>
          )}
        </div>

        {/* Right 3D Coverflow Peek Card */}
        {nextSlide && (
          <button
            type="button"
            onClick={stepNext}
            aria-label={`Preview next slide: ${nextSlide.title}`}
            style={{ transform: 'perspective(1100px) rotateY(-18deg) scale(0.92)' }}
            className={[
              'hidden xl:flex w-44 shrink-0 flex-col justify-between rounded-2xl border p-4 text-left bg-gradient-to-br opacity-55 hover:opacity-85 transition-all duration-500 cursor-pointer select-none',
              'shadow-[0_14px_28px_-14px_rgba(0,0,0,0.8)]',
              toneRing[nextSlide.tone ?? 'orange'],
            ].join(' ')}
          >
            <span
              className={[
                'inline-flex w-fit items-center gap-1 rounded-full border px-2 py-0.5 text-[9px] font-extrabold uppercase tracking-wider',
                toneBadge[nextSlide.tone ?? 'orange'],
              ].join(' ')}
            >
              {nextSlide.icon}
              {nextSlide.badge}
            </span>
            <div className="space-y-1">
              <p className="text-xs font-extrabold text-ink-primary line-clamp-2">{nextSlide.title}</p>
              {nextSlide.metric && (
                <p className="text-[10px] font-mono text-ink-muted truncate">{nextSlide.metric}</p>
              )}
            </div>
          </button>
        )}
      </div>
    </div>
  );
}
