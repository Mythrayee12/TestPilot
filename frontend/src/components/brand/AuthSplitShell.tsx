import React, { useState } from 'react';
import { Link } from 'react-router-dom';
import { ThemeToggle } from '../ui/ThemeToggle';
import { TestPilotLogo } from './TestPilotLogo';

interface SlideItem {
  heading: string;
  body: string;
}

const SLIDES: SlideItem[] = [
  {
    heading: 'TestPilot',
    body: 'Monitor test execution, track defects and understand the quality of your software releases.',
  },
  {
    heading: 'Project Overview',
    body: 'Organize suites, execute release cycles and trace every defect back to its failed run.',
  },
  {
    heading: 'Automated Insights',
    body: 'Ingest Playwright runs, prevent duplicate submissions and surface flaky test patterns.',
  },
];

interface AuthSplitShellProps {
  children: React.ReactNode;
  footer?: React.ReactNode;
}

export const AuthSplitShell: React.FC<AuthSplitShellProps> = ({ children, footer }) => {
  const [activeSlide, setActiveSlide] = useState(0);
  const slide = SLIDES[activeSlide];

  return (
    <div className="grid min-h-screen w-full bg-tp-card lg:grid-cols-2">
      {/* Left column — clean solid form canvas */}
      <div className="flex min-h-screen flex-col justify-between px-6 py-7 sm:px-10 lg:px-14">
        <div className="flex items-center justify-between">
          <Link to="/login" className="focus:outline-none">
            <TestPilotLogo size="md" />
          </Link>
          <ThemeToggle className="rounded-xl" />
        </div>

        <main className="mx-auto my-8 w-full max-w-[380px]">{children}</main>

        <div className="min-h-[20px] text-xs text-tp-dim">{footer}</div>
      </div>

      {/* Right column — bespoke space editorial artwork */}
      <aside
        aria-label="TestPilot overview"
        className="relative hidden overflow-hidden bg-[#080D1A] lg:flex lg:flex-col lg:justify-end"
      >
        <img
          src="/auth-space.jpg"
          alt="Abstract cobalt and violet deep-space nebula artwork"
          className="absolute inset-0 h-full w-full object-cover object-center"
        />

        {/* Subtle atmospheric gradient scrim for crisp legibility */}
        <div
          aria-hidden="true"
          className="pointer-events-none absolute inset-0 bg-gradient-to-t from-[#050814]/85 via-[#050814]/20 to-transparent"
        />

        {/* Minimal bottom editorial caption & slide dots */}
        <div className="relative z-10 flex items-end justify-between gap-6 p-10 xl:p-12">
          <div className="max-w-md">
            <h2 className="font-display text-3xl font-semibold tracking-tight text-white">
              {slide.heading}
            </h2>
            <p className="mt-2 text-sm leading-relaxed text-slate-200/90">
              {slide.body}
            </p>
          </div>

          <div className="flex shrink-0 items-center gap-1.5 pb-1.5" role="tablist" aria-label="Feature highlights">
            {SLIDES.map((s, idx) => {
              const isActive = idx === activeSlide;
              return (
                <button
                  key={s.heading}
                  type="button"
                  role="tab"
                  aria-selected={isActive}
                  aria-label={`Show ${s.heading}`}
                  onClick={() => setActiveSlide(idx)}
                  className={`h-1.5 rounded-full transition-all duration-200 ${
                    isActive ? 'w-6 bg-white' : 'w-1.5 bg-white/50 hover:bg-white/75'
                  }`}
                />
              );
            })}
          </div>
        </div>
      </aside>
    </div>
  );
};
