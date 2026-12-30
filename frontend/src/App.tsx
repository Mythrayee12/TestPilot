import React, { Suspense, lazy } from 'react';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { AuthProvider } from './context/AuthContext';
import { ProjectProvider } from './context/ProjectContext';
import { ThemeProvider } from './context/ThemeContext';
import { ToastProvider } from './context/ToastContext';
import { Layout } from './components/Layout';
import { ProtectedRoute } from './components/ProtectedRoute';

const LoginPage = lazy(() => import('./pages/LoginPage').then((m) => ({ default: m.LoginPage })));
const RegisterPage = lazy(() => import('./pages/RegisterPage').then((m) => ({ default: m.RegisterPage })));
const VerifyEmailPage = lazy(() => import('./pages/VerifyEmailPage').then((m) => ({ default: m.VerifyEmailPage })));
const ForgotPasswordPage = lazy(() => import('./pages/ForgotPasswordPage').then((m) => ({ default: m.ForgotPasswordPage })));
const ResetPasswordPage = lazy(() => import('./pages/ResetPasswordPage').then((m) => ({ default: m.ResetPasswordPage })));
const DashboardPage = lazy(() => import('./pages/DashboardPage').then((m) => ({ default: m.DashboardPage })));
const ProjectsPage = lazy(() => import('./pages/ProjectsPage').then((m) => ({ default: m.ProjectsPage })));
const ProjectDetailPage = lazy(() => import('./pages/ProjectDetailPage').then((m) => ({ default: m.ProjectDetailPage })));
const TestCasesPage = lazy(() => import('./pages/TestCasesPage').then((m) => ({ default: m.TestCasesPage })));
const TestSuitesPage = lazy(() => import('./pages/TestSuitesPage').then((m) => ({ default: m.TestSuitesPage })));
const TestExecutionPage = lazy(() => import('./pages/TestExecutionPage').then((m) => ({ default: m.TestExecutionPage })));
const DefectsPage = lazy(() => import('./pages/DefectsPage').then((m) => ({ default: m.DefectsPage })));
const AnalyticsPage = lazy(() => import('./pages/AnalyticsPage').then((m) => ({ default: m.AnalyticsPage })));
const OrganizationsPage = lazy(() => import('./pages/OrganizationsPage').then((m) => ({ default: m.OrganizationsPage })));
const UsersPage = lazy(() => import('./pages/UsersPage').then((m) => ({ default: m.UsersPage })));

const PageLoader = () => (
  <div className="flex min-h-[240px] items-center justify-center">
    <div className="flex items-center gap-3 text-xs font-mono uppercase tracking-[0.16em] text-tp-dim">
      <span className="h-2 w-2 rounded-full bg-tp-blue animate-pulse" />
      Loading telemetry...
    </div>
  </div>
);

const withLayout = (node: React.ReactNode, requireAdmin = false) => (
  <ProtectedRoute requireAdmin={requireAdmin}>
    <Layout>
      <Suspense fallback={<PageLoader />}>{node}</Suspense>
    </Layout>
  </ProtectedRoute>
);

export const App: React.FC = () => (
  <ThemeProvider>
    <ToastProvider>
      <AuthProvider>
        <ProjectProvider>
          <BrowserRouter>
            <Suspense fallback={<PageLoader />}>
              <Routes>
                <Route path="/login" element={<LoginPage />} />
                <Route path="/register" element={<RegisterPage />} />
                <Route path="/verify-email" element={<VerifyEmailPage />} />
                <Route path="/forgot-password" element={<ForgotPasswordPage />} />
                <Route path="/reset-password" element={<ResetPasswordPage />} />
                <Route path="/" element={withLayout(<DashboardPage />)} />
                <Route path="/projects" element={withLayout(<ProjectsPage />)} />
                <Route path="/projects/:projectId" element={withLayout(<ProjectDetailPage />)} />
                <Route path="/projects/:projectId/test-cases" element={withLayout(<TestCasesPage />)} />
                <Route path="/projects/:projectId/test-suites" element={withLayout(<TestSuitesPage />)} />
                <Route path="/projects/:projectId/executions" element={withLayout(<TestExecutionPage />)} />
                <Route path="/projects/:projectId/defects" element={withLayout(<DefectsPage />)} />
                <Route path="/projects/:projectId/analytics" element={withLayout(<AnalyticsPage />)} />
                <Route path="/organizations" element={withLayout(<OrganizationsPage />)} />
                <Route path="/users" element={withLayout(<UsersPage />, true)} />
                <Route path="*" element={<Navigate to="/" replace />} />
              </Routes>
            </Suspense>
          </BrowserRouter>
        </ProjectProvider>
      </AuthProvider>
    </ToastProvider>
  </ThemeProvider>
);

export default App;
