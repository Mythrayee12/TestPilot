import React from 'react';
import { Link, useLocation, useParams } from 'react-router-dom';
import { ChevronRight } from 'lucide-react';
import { useProjects } from '../../context/ProjectContext';

const SEGMENT_LABELS: Record<string, string> = {
  projects: 'Projects',
  'test-cases': 'Test Cases',
  'test-suites': 'Test Suites',
  executions: 'Test Execution',
  defects: 'Defects',
  analytics: 'Analytics & Insights',
  users: 'Administration',
};

export const Breadcrumbs: React.FC = () => {
  const { pathname } = useLocation();
  const { projectId } = useParams();
  const { projects } = useProjects();

  if (pathname === '/') return null;

  const projectName = projects.find((p) => p.id === projectId)?.name;
  const parts = pathname.split('/').filter(Boolean);

  const crumbs = parts.map((segment, index) => {
    const to = '/' + parts.slice(0, index + 1).join('/');
    const isId = segment === projectId;
    const label = isId ? projectName || 'Project' : SEGMENT_LABELS[segment] || segment;
    return { to, label, isLast: index === parts.length - 1 };
  });

  return (
    <nav className="mb-4 flex flex-wrap items-center gap-1.5 text-xs text-tp-dim" aria-label="Breadcrumb">
      <Link to="/" className="transition hover:text-tp-text">
        Overview
      </Link>
      {crumbs.map((c) => (
        <React.Fragment key={c.to}>
          <ChevronRight className="h-3.5 w-3.5 text-tp-border-strong" />
          {c.isLast ? (
            <span className="font-medium text-tp-text">{c.label}</span>
          ) : (
            <Link to={c.to} className="transition hover:text-tp-text">
              {c.label}
            </Link>
          )}
        </React.Fragment>
      ))}
    </nav>
  );
};
