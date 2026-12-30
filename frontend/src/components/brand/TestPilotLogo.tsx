import React from 'react';

interface TestPilotLogoProps {
  compact?: boolean;
  size?: 'sm' | 'md' | 'lg';
}

export const TestPilotLogo: React.FC<TestPilotLogoProps> = ({ compact = false, size = 'md' }) => {
  const iconSize = size === 'lg' ? 'h-10 w-10' : size === 'sm' ? 'h-7 w-7' : 'h-8 w-8';
  const textSize = size === 'lg' ? 'text-xl' : size === 'sm' ? 'text-sm' : 'text-base';

  return (
    <span className="inline-flex items-center gap-2.5 select-none">
      <span
        className={`relative flex ${iconSize} shrink-0 items-center justify-center rounded-lg border border-tp-border bg-tp-elevated/90 shadow-inner`}
      >
        <svg viewBox="0 0 32 32" className="h-[78%] w-[78%]" fill="none" aria-hidden="true">
          <ellipse
            cx="16"
            cy="16"
            rx="12"
            ry="5.5"
            transform="rotate(-32 16 16)"
            stroke="#63B3FF"
            strokeOpacity="0.7"
            strokeWidth="1.6"
          />
          <path d="M16 5.5L21.5 21L16 17.8L10.5 21L16 5.5Z" fill="url(#tp_logo_grad)" />
          <circle cx="25" cy="9.8" r="2.1" fill="#A78BFA" />
          <defs>
            <linearGradient id="tp_logo_grad" x1="10.5" y1="5.5" x2="21.5" y2="21" gradientUnits="userSpaceOnUse">
              <stop stopColor="#63B3FF" />
              <stop offset="1" stopColor="#A78BFA" />
            </linearGradient>
          </defs>
        </svg>
      </span>
      {!compact && (
        <span className="flex flex-col leading-none">
          <span className={`font-display ${textSize} font-bold tracking-tight text-tp-text`}>
            Test<span className="text-tp-blue">Pilot</span>
          </span>
          {size !== 'sm' && (
            <span className="mt-0.5 font-mono text-[9.5px] uppercase tracking-[0.14em] text-tp-dim">
              Command Centre
            </span>
          )}
        </span>
      )}
    </span>
  );
};
