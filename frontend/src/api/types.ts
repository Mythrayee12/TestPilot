export type RoleName = 'SUPER_ADMIN' | 'ADMIN' | 'QA_ENGINEER' | 'DEVELOPER';
export type OrganizationStatus = 'ACTIVE' | 'SUSPENDED';

export interface OrganizationResponse {
  id: string;
  name: string;
  slug: string;
  status: OrganizationStatus;
  userCount: number;
  projectCount: number;
  createdAt: string;
  updatedAt: string;
}
export type ProjectRole = 'OWNER' | 'QA_LEAD' | 'QA_ENGINEER' | 'DEVELOPER' | 'VIEWER';
export type ProjectStatus = 'ACTIVE' | 'ARCHIVED';
export type TestPriority = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';
export type TestType = 'FUNCTIONAL' | 'REGRESSION' | 'SMOKE' | 'INTEGRATION' | 'E2E' | 'SECURITY' | 'PERFORMANCE';
export type TestCaseStatus = 'DRAFT' | 'ACTIVE' | 'ARCHIVED';
export type TestSuiteStatus = 'ACTIVE' | 'ARCHIVED';
export type TestCycleStatus = 'PLANNED' | 'IN_PROGRESS' | 'COMPLETED' | 'ABORTED';
export type ExecutionStatus = 'PASS' | 'FAIL' | 'BLOCKED' | 'SKIPPED' | 'NOT_RUN';
export type DefectSeverity = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';
export type DefectStatus =
  | 'OPEN'
  | 'IN_PROGRESS'
  | 'BLOCKED'
  | 'RESOLVED'
  | 'VERIFIED'
  | 'CLOSED'
  | 'REOPENED'
  | 'WONT_FIX'
  | 'DUPLICATE';

export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  first: boolean;
  last: boolean;
  sort: string;
}

export interface ApiError {
  status: number;
  code: string;
  message: string;
  requestId?: string;
  fieldErrors?: { field: string; message: string }[];
}

export interface UserResponse {
  id: string;
  email: string;
  username: string;
  fullName: string;
  enabled: boolean;
  emailVerified: boolean;
  emailVerifiedAt?: string;
  roles: RoleName[];
  lastLoginAt?: string;
  createdAt: string;
  updatedAt: string;
}

export interface UserDirectoryEntry {
  id: string;
  username: string;
  fullName: string;
  email: string;
}

export interface AuthResponse {
  tokenType: string;
  accessToken: string | null;
  expiresInSeconds: number;
  refreshToken: string | null;
  refreshExpiresInSeconds: number;
  verificationRequired?: boolean;
  user: UserResponse;
}

export interface ProjectResponse {
  id: string;
  projectKey: string;
  name: string;
  description?: string;
  ownerId: string;
  ownerName: string;
  ownerUsername: string;
  status: ProjectStatus;
  archivedAt?: string;
  createdAt: string;
  updatedAt: string;
  version: number;
}

export interface ProjectMemberResponse {
  id: string;
  userId: string;
  username: string;
  email: string;
  fullName: string;
  projectRole: ProjectRole;
  joinedAt: string;
}

export interface ProjectModuleResponse {
  id: string;
  projectId: string;
  name: string;
  slug: string;
  description?: string;
  createdAt: string;
}

export interface TestStep {
  id?: string;
  stepNumber?: number;
  action: string;
  testData?: string;
  expectedResult: string;
}

export interface TestCaseSummary {
  id: string;
  projectId: string;
  moduleId?: string;
  moduleName?: string;
  caseKey: string;
  title: string;
  priority: TestPriority;
  testType: TestType;
  status: TestCaseStatus;
  currentVersion: number;
  updatedAt: string;
  version: number;
}

export interface TestCaseDetail extends TestCaseSummary {
  description?: string;
  preconditions?: string;
  steps: TestStep[];
  createdBy?: string;
  updatedBy?: string;
  archivedAt?: string;
  createdAt: string;
}

export interface TestCaseVersion {
  id: string;
  versionNumber: number;
  snapshot: Record<string, unknown>;
  changeSummary?: string;
  createdBy?: string;
  createdAt: string;
}

export interface SuiteCaseItem {
  testCaseId: string;
  caseKey: string;
  title: string;
  moduleName?: string;
  priority: TestPriority;
  testType: TestType;
  status: TestCaseStatus;
  displayOrder: number;
}

export interface TestSuiteSummary {
  id: string;
  projectId: string;
  name: string;
  description?: string;
  assigneeId?: string;
  assigneeName?: string;
  status: TestSuiteStatus;
  testCaseCount: number;
  updatedAt: string;
  version: number;
}

export interface TestSuiteDetail {
  id: string;
  projectId: string;
  name: string;
  description?: string;
  assigneeId?: string;
  assigneeName?: string;
  status: TestSuiteStatus;
  testCases: SuiteCaseItem[];
  createdAt: string;
  updatedAt: string;
  version: number;
}

export interface TestCycleResponse {
  id: string;
  projectId: string;
  name: string;
  description?: string;
  environment?: string;
  status: TestCycleStatus;
  startDate?: string;
  endDate?: string;
  suites: { id: string; name: string }[];
  statusCounts: Record<ExecutionStatus, number>;
  createdAt: string;
  updatedAt: string;
  version: number;
}

export interface TestExecutionResponse {
  id: string;
  projectId: string;
  cycleId: string;
  cycleName: string;
  testCaseId: string;
  caseKey: string;
  testCaseTitle: string;
  testCaseVersion: number;
  suiteId?: string;
  suiteName?: string;
  automationRunId?: string;
  attemptNumber: number;
  status: ExecutionStatus;
  actualResult?: string;
  comments?: string;
  durationMs?: number;
  executedById?: string;
  executedByName: string;
  executedAt: string;
}

export interface DefectResponse {
  id: string;
  projectId: string;
  moduleId?: string;
  moduleName?: string;
  defectKey: string;
  title: string;
  description: string;
  severity: DefectSeverity;
  priority: TestPriority;
  status: DefectStatus;
  allowedNextStates: DefectStatus[];
  sourceExecutionId?: string;
  testCaseId?: string;
  testCaseKey?: string;
  reporterId: string;
  reporterName: string;
  assigneeId?: string;
  assigneeName?: string;
  reopenCount: number;
  resolvedAt?: string;
  closedAt?: string;
  createdAt: string;
  updatedAt: string;
  version: number;
}

export interface DefectComment {
  id: string;
  authorId: string;
  authorName: string;
  body: string;
  createdAt: string;
}

export interface DefectHistoryItem {
  id: string;
  changedById: string;
  changedByName: string;
  fieldName: string;
  oldValue?: string;
  newValue?: string;
  reason?: string;
  changedAt: string;
}

export interface AutomationClientResponse {
  id: string;
  projectId: string;
  name: string;
  apiKeyPrefix: string;
  enabled: boolean;
  lastUsedAt?: string;
  expiresAt?: string;
  createdAt: string;
}

export interface AutomationRunResponse {
  id: string;
  projectId: string;
  cycleId?: string;
  externalRunId: string;
  sourceFramework: string;
  branch?: string;
  commitSha?: string;
  environment?: string;
  totalCount: number;
  passedCount: number;
  failedCount: number;
  skippedCount: number;
  durationMs: number;
  acceptedCount: number;
  receivedAt: string;
}

export type AttachmentEntityType = 'TEST_CASE' | 'TEST_EXECUTION' | 'DEFECT';

export interface AttachmentResponse {
  id: string;
  projectId: string;
  entityType: AttachmentEntityType;
  entityId: string;
  fileName: string;
  contentType: string;
  sizeBytes: number;
  uploadedById: string;
  uploadedByName: string;
  createdAt: string;
}

export interface CycleTrendPoint {
  cycleId: string;
  cycleName: string;
  startDate?: string;
  total: number;
  passed: number;
  failed: number;
  blocked: number;
  skipped: number;
  passRatePercent: number;
  failureRatePercent: number;
}

export interface ProjectAnalytics {
  projectId: string;
  totalTestCases: number;
  activeTestCases: number;
  archivedTestCases: number;
  totalExecutions: number;
  executionsByStatus: Record<ExecutionStatus, number>;
  passPercentage: number;
  failurePercentage: number;
  totalDefects: number;
  defectsBySeverity: Record<DefectSeverity, number>;
  defectsByStatus: Record<DefectStatus, number>;
  resolvedDefects: number;
  avgResolutionHours?: number;
  defectsByModule: { moduleName: string; count: number }[];
  historicalTrends: CycleTrendPoint[];
}

export interface FlakyTestSummary {
  testCaseId: string;
  caseKey: string;
  title: string;
  totalRuns: number;
  failCount: number;
  statusFlips: number;
  flakinessScore: number;
}

export interface InsightRecommendation {
  category: string;
  severity: string;
  title: string;
  explanation: string;
  recommendation: string;
  evidence: Record<string, unknown>;
}

export interface ProjectInsights {
  projectId: string;
  repeatedlyFailingAndFlakyTests: FlakyTestSummary[];
  recommendations: InsightRecommendation[];
}

export interface AuditLogResponse {
  id: string;
  projectId?: string;
  actorId?: string;
  action: string;
  entityType: string;
  entityId?: string;
  details?: Record<string, unknown>;
  requestId?: string;
  createdAt: string;
}
