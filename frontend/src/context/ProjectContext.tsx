import React, { createContext, useCallback, useContext, useEffect, useState } from 'react';
import { api } from '../api/client';
import type { ProjectResponse } from '../api/types';
import { useAuth } from './AuthContext';

interface ProjectContextValue {
  projects: ProjectResponse[];
  activeProjectId: string | null;
  activeProject: ProjectResponse | null;
  setActiveProjectId: (id: string | null) => void;
  refreshProjects: () => Promise<void>;
}

const STORAGE_KEY = 'testpilot_active_project_id';
const ProjectContext = createContext<ProjectContextValue | null>(null);

export const ProjectProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const { user } = useAuth();
  const [projects, setProjects] = useState<ProjectResponse[]>([]);
  const [activeProjectId, setActiveProjectIdState] = useState<string | null>(() =>
    localStorage.getItem(STORAGE_KEY),
  );

  const setActiveProjectId = useCallback((id: string | null) => {
    setActiveProjectIdState(id);
    if (id) localStorage.setItem(STORAGE_KEY, id);
    else localStorage.removeItem(STORAGE_KEY);
  }, []);

  const refreshProjects = useCallback(async () => {
    if (!user) {
      setProjects([]);
      return;
    }
    try {
      const res = await api.projects.list({ status: 'ACTIVE', size: 50 });
      setProjects(res.content);
      setActiveProjectIdState((curr) => {
        if (curr && res.content.some((p) => p.id === curr)) return curr;
        const first = res.content[0]?.id ?? null;
        if (first) localStorage.setItem(STORAGE_KEY, first);
        else localStorage.removeItem(STORAGE_KEY);
        return first;
      });
    } catch {
      // Keep UI resilient if transient error occurs.
    }
  }, [user]);

  useEffect(() => {
    refreshProjects();
  }, [refreshProjects]);

  const activeProject = projects.find((p) => p.id === activeProjectId) ?? null;

  return (
    <ProjectContext.Provider
      value={{ projects, activeProjectId, activeProject, setActiveProjectId, refreshProjects }}
    >
      {children}
    </ProjectContext.Provider>
  );
};

export function useProjects(): ProjectContextValue {
  const ctx = useContext(ProjectContext);
  if (!ctx) throw new Error('useProjects must be used inside ProjectProvider');
  return ctx;
}
