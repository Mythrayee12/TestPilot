import type {
  ApiError,
  AttachmentEntityType,
  AttachmentResponse,
  AuditLogResponse,
  AuthResponse,
  AutomationClientResponse,
  AutomationRunResponse,
  DefectComment,
  DefectHistoryItem,
  DefectResponse,
  DefectSeverity,
  DefectStatus,
  ExecutionStatus,
  OrganizationResponse,
  OrganizationStatus,
  PageResponse,
  ProjectAnalytics,
  ProjectInsights,
  ProjectMemberResponse,
  ProjectModuleResponse,
  ProjectResponse,
  ProjectRole,
  ProjectStatus,
  RoleName,
  TestCaseDetail,
  TestCaseStatus,
  TestCaseSummary,
  TestCaseVersion,
  TestCycleResponse,
  TestCycleStatus,
  TestExecutionResponse,
  TestPriority,
  TestStep,
  TestSuiteDetail,
  TestSuiteSummary,
  TestType,
  UserDirectoryEntry,
  UserResponse,
} from './types';

const API_BASE = (import.meta.env.VITE_API_BASE_URL || '') + '/api/v1';

const ACCESS_KEY = 'testpilot_access_token';
const REFRESH_KEY = 'testpilot_refresh_token';

export class ApiRequestError extends Error {
  status: number;
  code: string;
  fieldErrors?: { field: string; message: string }[];

  constructor(err: ApiError) {
    super(err.message || 'Request failed');
    this.status = err.status;
    this.code = err.code;
    this.fieldErrors = err.fieldErrors;
  }
}

export const tokenStore = {
  getAccess: () => localStorage.getItem(ACCESS_KEY),
  getRefresh: () => localStorage.getItem(REFRESH_KEY),
  setTokens: (access: string, refresh: string) => {
    localStorage.setItem(ACCESS_KEY, access);
    localStorage.setItem(REFRESH_KEY, refresh);
  },
  clear: () => {
    localStorage.removeItem(ACCESS_KEY);
    localStorage.removeItem(REFRESH_KEY);
  },
};

let refreshingPromise: Promise<boolean> | null = null;

async function tryRefresh(): Promise<boolean> {
  const refreshToken = tokenStore.getRefresh();
  if (!refreshToken) return false;
  if (!refreshingPromise) {
    refreshingPromise = fetch(`${API_BASE}/auth/refresh`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ refreshToken }),
    })
      .then(async (res) => {
        if (!res.ok) {
          tokenStore.clear();
          return false;
        }
        const data = (await res.json()) as AuthResponse;
        if (!data.accessToken || !data.refreshToken) {
          tokenStore.clear();
          return false;
        }
        tokenStore.setTokens(data.accessToken, data.refreshToken);
        return true;
      })
      .catch(() => {
        tokenStore.clear();
        return false;
      })
      .finally(() => {
        refreshingPromise = null;
      });
  }
  return refreshingPromise;
}

async function request<T>(path: string, options: RequestInit = {}, retry = true): Promise<T> {
  const headers = new Headers(options.headers);
  if (!headers.has('Content-Type') && options.body && !(options.body instanceof FormData)) {
    headers.set('Content-Type', 'application/json');
  }
  const token = tokenStore.getAccess();
  if (token) {
    headers.set('Authorization', `Bearer ${token}`);
  }

  const res = await fetch(`${API_BASE}${path}`, { ...options, headers });
  if (res.status === 401 && retry && !path.startsWith('/auth/')) {
    const refreshed = await tryRefresh();
    if (refreshed) {
      return request<T>(path, options, false);
    }
  }

  if (res.status === 204) {
    return undefined as T;
  }

  if (!res.ok) {
    let payload: ApiError;
    try {
      payload = (await res.json()) as ApiError;
    } catch {
      payload = { status: res.status, code: 'HTTP_ERROR', message: res.statusText || 'Request failed' };
    }
    throw new ApiRequestError(payload);
  }

  return (await res.json()) as T;
}

function qs(params: Record<string, string | number | boolean | undefined | null>): string {
  const sp = new URLSearchParams();
  Object.entries(params).forEach(([k, v]) => {
    if (v !== undefined && v !== null && v !== '') {
      sp.set(k, String(v));
    }
  });
  const s = sp.toString();
  return s ? `?${s}` : '';
}

export const api = {
  auth: {
    register: (body: { email: string; username: string; password: string; fullName: string; role?: RoleName }) =>
      request<AuthResponse>('/auth/register', { method: 'POST', body: JSON.stringify(body) }),
    login: (identifier: string, password: string) =>
      request<AuthResponse>('/auth/login', { method: 'POST', body: JSON.stringify({ identifier, password }) }),
    logout: (refreshToken: string) =>
      request<void>('/auth/logout', { method: 'POST', body: JSON.stringify({ refreshToken }) }),
    me: () => request<UserResponse>('/auth/me'),
    verifyEmail: (token: string) =>
      request<UserResponse>('/auth/verify-email', { method: 'POST', body: JSON.stringify({ token }) }),
    verifyLoginOtp: (identifier: string, password: string, code: string) =>
      request<AuthResponse>('/auth/verify-login-otp', {
        method: 'POST',
        body: JSON.stringify({ identifier, password, code }),
      }),
    resendLoginOtp: (identifier: string, password: string) =>
      request<void>('/auth/resend-login-otp', {
        method: 'POST',
        body: JSON.stringify({ identifier, password }),
      }),
    resendVerification: () =>
      request<void>('/auth/resend-verification', { method: 'POST' }),
    forgotPassword: (email: string) =>
      request<void>('/auth/forgot-password', { method: 'POST', body: JSON.stringify({ email }) }),
    resetPassword: (token: string, newPassword: string) =>
      request<void>('/auth/reset-password', {
        method: 'POST',
        body: JSON.stringify({ token, newPassword }),
      }),
  },
  organizations: {
    current: () => request<OrganizationResponse>('/organizations/current'),
    list: () => request<OrganizationResponse[]>('/organizations'),
    create: (body: { name: string; slug: string }) =>
      request<OrganizationResponse>('/organizations', { method: 'POST', body: JSON.stringify(body) }),
    updateStatus: (id: string, status: OrganizationStatus) =>
      request<OrganizationResponse>(`/organizations/${id}/status`, {
        method: 'PATCH',
        body: JSON.stringify({ status }),
      }),
  },
  users: {
    directory: (search?: string) =>
      request<PageResponse<UserDirectoryEntry>>(`/users/directory${qs({ search, size: 50 })}`),
    list: (params: { search?: string; enabled?: boolean; page?: number; size?: number } = {}) =>
      request<PageResponse<UserResponse>>(`/users${qs(params)}`),
    updateRoles: (id: string, roles: RoleName[]) =>
      request<UserResponse>(`/users/${id}/roles`, { method: 'PATCH', body: JSON.stringify({ roles }) }),
    updateStatus: (id: string, enabled: boolean) =>
      request<UserResponse>(`/users/${id}/status`, { method: 'PATCH', body: JSON.stringify({ enabled }) }),
  },
  projects: {
    list: (params: { status?: ProjectStatus; search?: string; page?: number; size?: number } = {}) =>
      request<PageResponse<ProjectResponse>>(`/projects${qs(params)}`),
    get: (id: string) => request<ProjectResponse>(`/projects/${id}`),
    create: (body: { projectKey: string; name: string; description?: string }) =>
      request<ProjectResponse>('/projects', { method: 'POST', body: JSON.stringify(body) }),
    update: (id: string, body: { name: string; description?: string; version?: number }) =>
      request<ProjectResponse>(`/projects/${id}`, { method: 'PUT', body: JSON.stringify(body) }),
    archive: (id: string) => request<ProjectResponse>(`/projects/${id}/archive`, { method: 'POST' }),
    restore: (id: string) => request<ProjectResponse>(`/projects/${id}/restore`, { method: 'POST' }),
    delete: (id: string) => request<void>(`/projects/${id}`, { method: 'DELETE' }),
    members: (id: string) => request<ProjectMemberResponse[]>(`/projects/${id}/members`),
    addMember: (id: string, userId: string, projectRole: ProjectRole) =>
      request<ProjectMemberResponse>(`/projects/${id}/members`, {
        method: 'POST',
        body: JSON.stringify({ userId, projectRole }),
      }),
    removeMember: (id: string, userId: string) =>
      request<void>(`/projects/${id}/members/${userId}`, { method: 'DELETE' }),
    modules: (id: string) => request<ProjectModuleResponse[]>(`/projects/${id}/modules`),
    createModule: (id: string, name: string, description?: string) =>
      request<ProjectModuleResponse>(`/projects/${id}/modules`, {
        method: 'POST',
        body: JSON.stringify({ name, description }),
      }),
    auditLogs: (id: string, page = 0) =>
      request<PageResponse<AuditLogResponse>>(`/projects/${id}/audit-logs${qs({ page, size: 20 })}`),
  },
  testCases: {
    list: (
      projectId: string,
      params: { status?: TestCaseStatus; priority?: TestPriority; testType?: TestType; moduleId?: string; search?: string; page?: number; size?: number } = {},
    ) => request<PageResponse<TestCaseSummary>>(`/projects/${projectId}/test-cases${qs(params)}`),
    get: (projectId: string, id: string) =>
      request<TestCaseDetail>(`/projects/${projectId}/test-cases/${id}`),
    create: (
      projectId: string,
      body: { moduleId?: string; title: string; description?: string; preconditions?: string; priority?: TestPriority; testType?: TestType; steps?: TestStep[] },
    ) => request<TestCaseDetail>(`/projects/${projectId}/test-cases`, { method: 'POST', body: JSON.stringify(body) }),
    update: (
      projectId: string,
      id: string,
      body: { moduleId?: string; title: string; description?: string; preconditions?: string; priority?: TestPriority; testType?: TestType; status?: TestCaseStatus; changeSummary?: string; version?: number; steps?: TestStep[] },
    ) => request<TestCaseDetail>(`/projects/${projectId}/test-cases/${id}`, { method: 'PUT', body: JSON.stringify(body) }),
    duplicate: (projectId: string, id: string) =>
      request<TestCaseDetail>(`/projects/${projectId}/test-cases/${id}/duplicate`, { method: 'POST' }),
    archive: (projectId: string, id: string) =>
      request<TestCaseDetail>(`/projects/${projectId}/test-cases/${id}/archive`, { method: 'POST' }),
    delete: (projectId: string, id: string) =>
      request<void>(`/projects/${projectId}/test-cases/${id}`, { method: 'DELETE' }),
    bulkDelete: (projectId: string, ids: string[]) =>
      request<{ deletedCount: number; skippedCount: number; skippedReasons: string[] }>(
        `/projects/${projectId}/test-cases/bulk-delete`,
        { method: 'POST', body: JSON.stringify({ ids }) },
      ),
    versions: (projectId: string, id: string) =>
      request<TestCaseVersion[]>(`/projects/${projectId}/test-cases/${id}/versions`),
    generateFromOpenApi: (
      projectId: string,
      body: { openApiJson: string; includeNegativeCases?: boolean; maxEndpoints?: number },
    ) =>
      request<{
        totalEndpointsScanned: number;
        createdCount: number;
        created: { id: string; caseKey: string; title: string; method: string; path: string; category: string }[];
      }>(`/projects/${projectId}/test-cases/generate/openapi`, {
        method: 'POST',
        body: JSON.stringify(body),
      }),
    generateFromDiscovery: (
      projectId: string,
      body: {
        pages: { url: string; title?: string; forms?: { name?: string; fields?: string[] }[]; buttons?: string[] }[];
        includeNegativeCases?: boolean;
        maxPages?: number;
      },
    ) =>
      request<{
        totalEndpointsScanned: number;
        createdCount: number;
        created: { id: string; caseKey: string; title: string; method: string; path: string; category: string }[];
      }>(`/projects/${projectId}/test-cases/generate/discovery`, {
        method: 'POST',
        body: JSON.stringify(body),
      }),
    generateFromAi: (projectId: string, body: { prompt: string; maxCases?: number }) =>
      request<{
        totalEndpointsScanned: number;
        createdCount: number;
        created: { id: string; caseKey: string; title: string; method: string; path: string; category: string }[];
      }>(`/projects/${projectId}/test-cases/generate/ai`, {
        method: 'POST',
        body: JSON.stringify(body),
      }),
    generatePlaywrightScript: (
      projectId: string,
      testCaseId: string,
      body: { targetUrl?: string; appContext?: string },
    ) =>
      request<{ caseKey: string; filename: string; script: string }>(
        `/projects/${projectId}/test-cases/generate/ai/playwright-script/${testCaseId}`,
        { method: 'POST', body: JSON.stringify(body) },
      ),
    runPlaywrightScript: (projectId: string, body: { script: string; filename?: string }) =>
      request<{ status: 'PASS' | 'FAIL'; durationMs: number; output: string; errorMessage: string | null }>(
        `/projects/${projectId}/test-cases/generate/run-script`,
        { method: 'POST', body: JSON.stringify(body) },
      ),
  },
  suites: {
    list: (projectId: string, search?: string) =>
      request<PageResponse<TestSuiteSummary>>(`/projects/${projectId}/test-suites${qs({ search, size: 50 })}`),
    get: (projectId: string, suiteId: string) =>
      request<TestSuiteDetail>(`/projects/${projectId}/test-suites/${suiteId}`),
    create: (projectId: string, body: { name: string; description?: string; assigneeId?: string }) =>
      request<TestSuiteDetail>(`/projects/${projectId}/test-suites`, { method: 'POST', body: JSON.stringify(body) }),
    archive: (projectId: string, suiteId: string) =>
      request<TestSuiteDetail>(`/projects/${projectId}/test-suites/${suiteId}/archive`, { method: 'POST' }),
    delete: (projectId: string, suiteId: string) =>
      request<void>(`/projects/${projectId}/test-suites/${suiteId}`, { method: 'DELETE' }),
    bulkDelete: (projectId: string, ids: string[]) =>
      request<{ deletedCount: number; skippedCount: number; skippedReasons: string[] }>(
        `/projects/${projectId}/test-suites/bulk-delete`,
        { method: 'POST', body: JSON.stringify({ ids }) },
      ),
    addCase: (projectId: string, suiteId: string, testCaseId: string) =>
      request<TestSuiteDetail>(`/projects/${projectId}/test-suites/${suiteId}/cases`, {
        method: 'POST',
        body: JSON.stringify({ testCaseId }),
      }),
    removeCase: (projectId: string, suiteId: string, testCaseId: string) =>
      request<TestSuiteDetail>(`/projects/${projectId}/test-suites/${suiteId}/cases/${testCaseId}`, {
        method: 'DELETE',
      }),
    reorder: (projectId: string, suiteId: string, orderedTestCaseIds: string[]) =>
      request<TestSuiteDetail>(`/projects/${projectId}/test-suites/${suiteId}/cases/reorder`, {
        method: 'PUT',
        body: JSON.stringify({ orderedTestCaseIds }),
      }),
  },
  cycles: {
    list: (projectId: string, status?: TestCycleStatus) =>
      request<PageResponse<TestCycleResponse>>(`/projects/${projectId}/test-cycles${qs({ status, size: 50 })}`),
    create: (
      projectId: string,
      body: { name: string; description?: string; environment?: string; startDate?: string; endDate?: string; suiteIds?: string[] },
    ) => request<TestCycleResponse>(`/projects/${projectId}/test-cycles`, { method: 'POST', body: JSON.stringify(body) }),
    recordExecution: (
      projectId: string,
      cycleId: string,
      body: { testCaseId: string; suiteId?: string; status: ExecutionStatus; actualResult?: string; comments?: string; durationMs?: number },
    ) =>
      request<TestExecutionResponse>(`/projects/${projectId}/test-cycles/${cycleId}/executions`, {
        method: 'POST',
        body: JSON.stringify(body),
      }),
    executions: (projectId: string, cycleId: string) =>
      request<PageResponse<TestExecutionResponse>>(`/projects/${projectId}/test-cycles/${cycleId}/executions?size=100`),
  },
  defects: {
    list: (
      projectId: string,
      params: { status?: DefectStatus; severity?: DefectSeverity; search?: string; page?: number } = {},
    ) => request<PageResponse<DefectResponse>>(`/projects/${projectId}/defects${qs({ ...params, size: 25 })}`),
    create: (
      projectId: string,
      body: { title: string; description: string; severity: DefectSeverity; priority: TestPriority; moduleId?: string; sourceExecutionId?: string; testCaseId?: string; assigneeId?: string },
    ) => request<DefectResponse>(`/projects/${projectId}/defects`, { method: 'POST', body: JSON.stringify(body) }),
    update: (
      projectId: string,
      defectId: string,
      body: { title: string; description: string; severity: DefectSeverity; priority: TestPriority; moduleId?: string; assigneeId?: string; version?: number },
    ) => request<DefectResponse>(`/projects/${projectId}/defects/${defectId}`, { method: 'PUT', body: JSON.stringify(body) }),
    transition: (projectId: string, defectId: string, status: DefectStatus, reason?: string) =>
      request<DefectResponse>(`/projects/${projectId}/defects/${defectId}/status`, {
        method: 'PATCH',
        body: JSON.stringify({ status, reason }),
      }),
    comments: (projectId: string, defectId: string) =>
      request<DefectComment[]>(`/projects/${projectId}/defects/${defectId}/comments`),
    addComment: (projectId: string, defectId: string, body: string) =>
      request<DefectComment>(`/projects/${projectId}/defects/${defectId}/comments`, {
        method: 'POST',
        body: JSON.stringify({ body }),
      }),
    history: (projectId: string, defectId: string) =>
      request<DefectHistoryItem[]>(`/projects/${projectId}/defects/${defectId}/history`),
    delete: (projectId: string, defectId: string) =>
      request<void>(`/projects/${projectId}/defects/${defectId}`, { method: 'DELETE' }),
    bulkDelete: (projectId: string, ids: string[]) =>
      request<{ deletedCount: number; skippedCount: number; skippedReasons: string[] }>(
        `/projects/${projectId}/defects/bulk-delete`,
        { method: 'POST', body: JSON.stringify({ ids }) },
      ),
  },
  automation: {
    clients: (projectId: string) =>
      request<AutomationClientResponse[]>(`/projects/${projectId}/automation-clients`),
    createClient: (projectId: string, name: string) =>
      request<{ client: AutomationClientResponse; apiKey: string }>(`/projects/${projectId}/automation-clients`, {
        method: 'POST',
        body: JSON.stringify({ name }),
      }),
    runs: (projectId: string) =>
      request<AutomationRunResponse[]>(`/projects/${projectId}/automation-runs`),
  },
  analytics: {
    get: (projectId: string) => request<ProjectAnalytics>(`/projects/${projectId}/analytics`),
    insights: (projectId: string) => request<ProjectInsights>(`/projects/${projectId}/insights`),
    downloadReport: async (projectId: string, format: 'csv' | 'json') => {
      const token = tokenStore.getAccess();
      const res = await fetch(`${API_BASE}/projects/${projectId}/analytics/export?format=${format}`, {
        headers: token ? { Authorization: `Bearer ${token}` } : {},
      });
      if (!res.ok) throw new Error('Failed to export report');
      const blob = await res.blob();
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = `testpilot-report.${format}`;
      a.click();
      URL.revokeObjectURL(url);
    },
  },
  attachments: {
    list: (projectId: string, entityType: AttachmentEntityType, entityId: string) =>
      request<AttachmentResponse[]>(
        `/projects/${projectId}/attachments${qs({ entityType, entityId })}`,
      ),
    upload: async (
      projectId: string,
      entityType: AttachmentEntityType,
      entityId: string,
      file: File,
    ): Promise<AttachmentResponse> => {
      const form = new FormData();
      form.append('entityType', entityType);
      form.append('entityId', entityId);
      form.append('file', file);
      return request<AttachmentResponse>(`/projects/${projectId}/attachments`, {
        method: 'POST',
        body: form,
      });
    },
    download: async (projectId: string, attachmentId: string, fileName: string) => {
      const token = tokenStore.getAccess();
      const res = await fetch(`${API_BASE}/projects/${projectId}/attachments/${attachmentId}/download`, {
        headers: token ? { Authorization: `Bearer ${token}` } : {},
      });
      if (!res.ok) throw new Error('Failed to download attachment');
      const blob = await res.blob();
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = fileName;
      a.click();
      URL.revokeObjectURL(url);
    },
    remove: (projectId: string, attachmentId: string) =>
      request<void>(`/projects/${projectId}/attachments/${attachmentId}`, { method: 'DELETE' }),
  },
};
