import React, { useEffect, useState } from 'react';
import { useTheme } from '../../context/ThemeContext';

const HERO_IMAGE_URL = 'https://wallpaperset.com/w/full/4/5/7/427364.jpg';

/**
 * Multi-layer parallax backdrop for Login, Registration, and Email Verification pages.
 * Inspired by layered depth compositions: background wallpaper, orbital SVG telemetry layer,
 * oversized background wordmark, and atmospheric theme-aware scrim.
 */
export const ParallaxAuthBackdrop: React.FC = () => {
  const { theme } = useTheme();
  const [pointer, setPointer] = useState({ x: 0, y: 0 });
  const [imageFailed, setImageFailed] = useState(false);

  useEffect(() => {
    const prefersReduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    if (prefersReduced) return;

    let raf = 0;
    const onMove = (e: MouseEvent) => {
      cancelAnimationFrame(raf);
      raf = requestAnimationFrame(() => {
        const x = (e.clientX / window.innerWidth - 0.5) * 2;
        const y = (e.clientY / window.innerHeight - 0.5) * 2;
        setPointer({ x, y });
      });
    };

    window.addEventListener('mousemove', onMove, { passive: true });
    return () => {
      cancelAnimationFrame(raf);
      window.removeEventListener('mousemove', onMove);
    };
  }, []);

  const isDark = theme === 'dark';

  return (
    <div className="pointer-events-none fixed inset-0 overflow-hidden bg-tp-bg" aria-hidden="true">
      {/* Layer 1: Deep background wallpaper with gentle parallax */}
      <div
        className="absolute inset-[-6%] transition-transform duration-300 ease-out will-change-transform"
        style={{
          transform: `translate3d(${pointer.x * -14}px, ${pointer.y * -10}px, 0) scale(1.06)`,
        }}
      >
        {!imageFailed ? (
          <img
            src={HERO_IMAGE_URL}
            alt=""
            loading="eager"
            onError={() => setImageFailed(true)}
            className="h-full w-full object-cover object-center"
            style={{
              filter: isDark
                ? 'brightness(0.55) saturate(0.95) contrast(1.08)'
                : 'brightness(0.92) saturate(0.85) contrast(1.02)',
            }}
          />
        ) : (
          <div
            className="h-full w-full"
            style={{
              background: isDark
                ? 'radial-gradient(ellipse at 30% 25%, #172a4d 0%, #080d1a 70%)'
                : 'radial-gradient(ellipse at 30% 25%, #dbeafe 0%, #f4f7fb 70%)',
            }}
          />
        )}
      </div>

      {/* Layer 2: Atmospheric scrim tuned for crisp readability in both themes */}
      <div
        className="absolute inset-0 transition-colors duration-300"
        style={{
          background: isDark
            ? 'linear-gradient(180deg, rgba(8,13,26,0.52) 0%, rgba(8,13,26,0.38) 45%, rgba(8,13,26,0.82) 100%)'
            : 'linear-gradient(180deg, rgba(244,247,251,0.58) 0%, rgba(244,247,251,0.42) 45%, rgba(244,247,251,0.84) 100%)',
        }}
      />

      {/* Layer 3: Mid-depth telemetry grid & orbital arcs */}
      <div
        className="telemetry-grid absolute inset-[-4%] opacity-45 transition-transform duration-300 ease-out will-change-transform"
        style={{
          transform: `translate3d(${pointer.x * 10}px, ${pointer.y * 8}px, 0)`,
        }}
      />
      <div
        className="absolute inset-0 flex items-center justify-center transition-transform duration-300 ease-out will-change-transform"
        style={{
          transform: `translate3d(${pointer.x * 18}px, ${pointer.y * 12}px, 0)`,
        }}
      >
        <svg viewBox="0 0 900 900" className="h-[115vmin] w-[115vmin] opacity-30" fill="none">
          <ellipse
            cx="450"
            cy="450"
            rx="380"
            ry="185"
            transform="rotate(-22 450 450)"
            stroke={isDark ? '#63B3FF' : '#1D72E8'}
            strokeWidth="1.2"
          />
          <circle
            cx="450"
            cy="450"
            r="300"
            stroke={isDark ? '#A78BFA' : '#6D4AE6'}
            strokeWidth="0.9"
            strokeDasharray="6 10"
          />
          <circle cx="745" cy="296" r="4" fill={isDark ? '#A78BFA' : '#6D4AE6'} />
          <circle cx="156" cy="596" r="3.2" fill={isDark ? '#63B3FF' : '#1D72E8'} />
        </svg>
      </div>

      {/* Layer 4: Oversized layered background wordmark (Osmo-style depth framing) */}
      <div
        className="absolute inset-x-0 top-[9%] flex justify-center transition-transform duration-300 ease-out will-change-transform select-none"
        style={{
          transform: `translate3d(${pointer.x * 26}px, ${pointer.y * 16}px, 0)`,
        }}
      >
        <span
          className="font-display text-[17vw] font-bold leading-none tracking-[-0.05em] sm:text-[13vw] lg:text-[10.5vw]"
          style={{
            color: isDark ? 'rgba(241, 245, 249, 0.08)' : 'rgba(15, 23, 42, 0.075)',
          }}
        >
          TESTPILOT
        </span>
      </div>
    </div>
  );
};
