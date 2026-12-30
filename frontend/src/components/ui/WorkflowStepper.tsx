import React from 'react';
import { Link } from 'react-router-dom';

export interface WorkflowStage {
  step: string;
  title: string;
  description: string;
  detail?: string;
  to: string;
  status: 'completed' | 'active' | 'upcoming';
}

interface WorkflowStepperProps {
  projectName: string;
  projectKey: string;
  stages: WorkflowStage[];
}

export const WorkflowStepper: React.FC<WorkflowStepperProps> = ({
  projectName,
  projectKey,
  stages,
}) => {
  const completedCount = stages.filter((s) => s.status === 'completed').length;
  const activeCount = stages.filter((s) => s.status === 'active').length;
  const progressPercent = Math.min(
    100,
    Math.round(((completedCount + activeCount * 0.35) / Math.max(stages.length, 1)) * 100),
  );

  return (
    <section
      aria-label={`Workflow progress for ${projectName}`}
      className="space-y-2.5"
    >
      <div className="flex flex-wrap items-baseline justify-between gap-2">
        <div className="flex items-baseline gap-2.5">
          <h2 className="font-display text-sm font-semibold text-tp-text">Workflow Progress</h2>
          <span className="text-xs text-tp-dim">{projectName}</span>
        </div>
        <span className="font-mono text-[11px] text-tp-dim">
          {projectKey} · {completedCount}/{stages.length} done
        </span>
      </div>

      {/* Connected horizontal 3-step chevron bar directly on the canvas (no outer box) */}
      <div className="flex flex-col divide-y divide-tp-border overflow-hidden rounded-xl border border-tp-border bg-tp-sidebar/80 backdrop-blur-sm md:flex-row md:divide-y-0">
        {stages.map((stage, idx) => {
          const isFirst = idx === 0;
          const isLast = idx === stages.length - 1;
          const clipClass = isFirst
            ? 'stepper-seg-first'
            : isLast
              ? 'stepper-seg-last'
              : 'stepper-seg-mid';

          const stateSurface =
            stage.status === 'completed'
              ? 'bg-tp-success/10 hover:bg-tp-success/15'
              : stage.status === 'active'
                ? 'bg-tp-blue/10 hover:bg-tp-blue/15'
                : 'bg-transparent hover:bg-tp-elevated/60';

          const stateText =
            stage.status === 'completed'
              ? 'text-tp-success'
              : stage.status === 'active'
                ? 'text-tp-blue'
                : 'text-tp-dim';

          const padClass = isFirst
            ? 'px-4 py-3.5 md:pl-5 md:pr-8'
            : isLast
              ? 'px-4 py-3.5 md:pl-9 md:pr-5'
              : 'px-4 py-3.5 md:pl-9 md:pr-8';

          return (
            <Link
              key={stage.step}
              to={stage.to}
              className={`group relative flex flex-1 flex-col justify-between transition duration-200 focus-visible:z-20 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-inset focus-visible:ring-tp-blue ${clipClass} ${stateSurface} ${padClass} ${
                !isFirst ? 'md:-ml-3' : ''
              }`}
            >
              <span
                aria-hidden="true"
                className={`absolute inset-x-0 top-0 h-[2px] transition-colors duration-200 ${
                  stage.status === 'completed'
                    ? 'bg-tp-success/80'
                    : stage.status === 'active'
                      ? 'bg-tp-blue'
                      : 'bg-transparent group-hover:bg-tp-border-strong'
                }`}
              />

              <div className="flex items-center justify-between gap-2">
                <span className={`font-mono text-[11px] font-semibold tracking-wider ${stateText}`}>
                  {stage.step}
                </span>
                {stage.status === 'completed' && (
                  <span className="font-mono text-[10px] uppercase tracking-[0.12em] text-tp-success">
                    Done
                  </span>
                )}
              </div>

              <div className="mt-1.5">
                <p className="font-display text-sm font-semibold text-tp-text transition-colors group-hover:text-tp-blue">
                  {stage.title}
                </p>
                <p className="mt-0.5 text-xs text-tp-muted">{stage.description}</p>
              </div>
            </Link>
          );
        })}
      </div>

      {/* Thin continuous progress hairline */}
      <div className="h-[2px] w-full overflow-hidden rounded-full bg-tp-elevated">
        <div
          className="h-full rounded-full bg-tp-blue transition-all duration-300 ease-out"
          style={{ width: `${progressPercent}%` }}
        />
      </div>
    </section>
  );
};
