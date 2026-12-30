import React from 'react';

interface SpaceBackdropProps {
  variant?: 'auth' | 'header';
}

/**
 * Restrained orbital geometry, subtle nebula glow, and fine telemetry grid.
 * Used exclusively on authentication pages and lightweight header accents.
 */
export const SpaceBackdrop: React.FC<SpaceBackdropProps> = ({ variant = 'auth' }) => {
  if (variant === 'header') {
    return (
      <div className="pointer-events-none absolute inset-0 overflow-hidden rounded-xl" aria-hidden="true">
        <div
          className="absolute -right-24 -top-24 h-64 w-64 rounded-full opacity-20 blur-3xl"
          style={{ background: 'radial-gradient(circle, #63B3FF 0%, rgba(167,139,250,0.4) 55%, transparent 75%)' }}
        />
        <svg
          className="absolute -right-12 -top-16 h-60 w-60 opacity-[0.14]"
          viewBox="0 0 240 240"
          fill="none"
        >
          <circle cx="140" cy="100" r="76" stroke="#63B3FF" strokeWidth="1" strokeDasharray="4 6" />
          <circle cx="140" cy="100" r="108" stroke="#A78BFA" strokeWidth="0.8" />
          <circle cx="86" cy="46" r="2.5" fill="#63B3FF" />
        </svg>
      </div>
    );
  }

  return (
    <div className="pointer-events-none fixed inset-0 overflow-hidden bg-tp-bg" aria-hidden="true">
      <div className="starfield absolute inset-0" />
      <div className="telemetry-grid absolute inset-0 opacity-60 [mask-image:radial-gradient(ellipse_75%_65%_at_50%_40%,#000_25%,transparent_100%)]" />
      <div
        className="absolute -left-32 top-[-10%] h-[460px] w-[460px] rounded-full opacity-20 blur-[110px]"
        style={{ background: 'radial-gradient(circle, #63B3FF 0%, transparent 70%)' }}
      />
      <div
        className="absolute -right-28 bottom-[-12%] h-[420px] w-[420px] rounded-full opacity-18 blur-[120px]"
        style={{ background: 'radial-gradient(circle, #A78BFA 0%, transparent 70%)' }}
      />
      <svg
        className="absolute left-1/2 top-1/2 h-[780px] w-[780px] -translate-x-1/2 -translate-y-1/2 opacity-[0.12]"
        viewBox="0 0 780 780"
        fill="none"
      >
        <ellipse
          cx="390"
          cy="390"
          rx="340"
          ry="170"
          transform="rotate(-24 390 390)"
          stroke="#63B3FF"
          strokeWidth="1"
        />
        <ellipse
          cx="390"
          cy="390"
          rx="270"
          ry="270"
          stroke="#26354C"
          strokeWidth="1"
          strokeDasharray="6 10"
        />
        <circle cx="672" cy="245" r="3" fill="#A78BFA" />
        <circle cx="145" cy="510" r="2.5" fill="#63B3FF" />
      </svg>
    </div>
  );
};
