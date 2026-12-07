import { useEffect, useState } from 'react';

/**
 * Lightweight requestAnimationFrame count-up hook that animates strictly toward
 * the real target value (returns 0 immediately when target <= 0 or reduced motion is preferred).
 */
export function useAnimatedNumber(target: number, durationMs = 680): number {
  const safeTarget = Number.isFinite(target) && target > 0 ? target : 0;
  const [value, setValue] = useState(0);

  useEffect(() => {
    if (safeTarget <= 0) {
      setValue(0);
      return;
    }
    const prefersReduced =
      typeof window !== 'undefined' &&
      window.matchMedia?.('(prefers-reduced-motion: reduce)').matches;
    if (prefersReduced) {
      setValue(safeTarget);
      return;
    }

    let frameId = 0;
    const startTime = performance.now();
    const startVal = value > 0 && value < safeTarget ? value * 0.4 : 0;

    const step = (now: number) => {
      const progress = Math.min(1, (now - startTime) / durationMs);
      const eased = 1 - Math.pow(1 - progress, 3);
      setValue(startVal + (safeTarget - startVal) * eased);
      if (progress < 1) {
        frameId = requestAnimationFrame(step);
      } else {
        setValue(safeTarget);
      }
    };

    frameId = requestAnimationFrame(step);
    return () => cancelAnimationFrame(frameId);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [safeTarget, durationMs]);

  return value;
}

interface AnimatedMetricProps {
  value: number;
  decimals?: number;
  prefix?: string;
  suffix?: string;
  zeroFallback?: string;
  className?: string;
}

export function AnimatedMetric({
  value,
  decimals = 0,
  prefix = '',
  suffix = '',
  zeroFallback,
  className = '',
}: AnimatedMetricProps) {
  const animated = useAnimatedNumber(value);

  if (value <= 0 && zeroFallback !== undefined) {
    return <span className={['tabular-nums', className].join(' ')}>{zeroFallback}</span>;
  }

  const formatted =
    decimals <= 0
      ? Math.round(animated).toLocaleString()
      : animated.toFixed(decimals);

  return (
    <span className={['tabular-nums', className].join(' ')}>
      {prefix}
      {formatted}
      {suffix}
    </span>
  );
}
