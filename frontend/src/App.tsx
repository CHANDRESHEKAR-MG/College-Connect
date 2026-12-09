import { useEffect, useMemo, useState } from 'react';
import type { FormEvent } from 'react';
import { ApiError, apiRequest, apiUrl } from './api';
import { SupportHomePage, SupportTicketPage } from './SupportPages';
import ThemeToggle from './ThemeToggle';
import type { Theme } from './ThemeToggle';
import {
  clearSession,
  login,
  profilePath,
  restoreSession,
  saveSession,
} from './auth';
import type {
  AuthSession,
  Profile,
  Role,
} from './auth';

type ModuleId = 'overview' | 'attendance' | 'leave' | 'marks' | 'notifications' | 'profile';
type ApiAction = {
  id: string;
  label: string;
  description: string;
  path: string;
};
type RequestState = {
  loading: boolean;
  data?: unknown;
  error?: string;
};
const themeStorageKey = 'collegeconnect.theme';

const moduleInfo: Record<ModuleId, { label: string; description: string }> = {
  overview: { label: 'Overview', description: 'Role-specific status and shortcuts.' },
  attendance: { label: 'Attendance', description: 'Attendance summaries, reports, and session rosters.' },
  leave: { label: 'Leave & absence', description: 'Absence cases and leave request records.' },
  marks: { label: 'CIE / SEE marks', description: 'Assessment and published marks views.' },
  notifications: { label: 'Notifications', description: 'Delivery status and notification preferences.' },
  profile: { label: 'Profile', description: 'Your authenticated CollegeConnect profile.' },
};

const modulesByRole: Record<Role, ModuleId[]> = {
  ADMIN: ['overview', 'attendance', 'leave', 'marks', 'notifications', 'profile'],
  PROFESSOR: ['overview', 'attendance', 'leave', 'marks', 'notifications', 'profile'],
  STUDENT: ['overview', 'attendance', 'leave', 'marks', 'notifications', 'profile'],
  PARENT: ['overview', 'attendance', 'leave', 'marks', 'notifications', 'profile'],
};

const localDate = new Date();
const today = [
  localDate.getFullYear(),
  String(localDate.getMonth() + 1).padStart(2, '0'),
  String(localDate.getDate()).padStart(2, '0'),
].join('-');
const yearStart = `${today.slice(0, 4)}-01-01`;

function actionsFor(role: Role, module: ModuleId, studentId: string, sessionId: string): ApiAction[] {
  const student = studentId.trim();
  const session = sessionId.trim();
  if (module === 'attendance') {
    if (role === 'ADMIN' || role === 'PROFESSOR') {
      const base = `/api/${role.toLowerCase()}`;
      const actions: ApiAction[] = [
        {
          id: 'attendance-report',
          label: 'Attendance report',
          description: 'Read attendance records for the current calendar year.',
          path: `${base}/reports/attendance?startDate=${yearStart}&endDate=${today}`,
        },
        {
          id: 'attendance-summary',
          label: 'Attendance summary',
          description: `Group attendance by ${role === 'ADMIN' ? 'section' : 'subject'}.`,
          path: `${base}/reports/attendance/summary?startDate=${yearStart}&endDate=${today}&groupType=${role === 'ADMIN' ? 'SECTION' : 'SUBJECT'}`,
        },
      ];
      if (session) {
        actions.push({
          id: 'session-roster',
          label: 'Session roster',
          description: `Read the roster for session ${session}.`,
          path: `${base}/attendance/sessions/${encodeURIComponent(session)}/roster`,
        });
      }
      return actions;
    }
    if (role === 'STUDENT') {
      return [
        {
          id: 'attendance-summary',
          label: 'My attendance summary',
          description: 'View your attendance percentage and totals.',
          path: '/api/student/attendance/summary',
        },
        {
          id: 'attendance-report',
          label: 'My attendance report',
          description: 'Read your attendance records for the current calendar year.',
          path: `/api/student/reports/attendance?startDate=${yearStart}&endDate=${today}`,
        },
      ];
    }
    return student ? [
      {
        id: 'child-attendance-summary',
        label: 'Child attendance summary',
        description: `Read attendance summary for student ${student}.`,
        path: `/api/parent/students/${encodeURIComponent(student)}/attendance/summary`,
      },
      {
        id: 'child-attendance-report',
        label: 'Child attendance report',
        description: `Read attendance report for student ${student}.`,
        path: `/api/parent/students/${encodeURIComponent(student)}/reports/attendance?startDate=${yearStart}&endDate=${today}`,
      },
    ] : [];
  }

  if (module === 'leave') {
    if (role === 'ADMIN' || role === 'PROFESSOR') {
      const base = `/api/${role.toLowerCase()}`;
      return [
        { id: 'absence-cases', label: 'Absence cases', description: 'List visible absence cases.', path: `${base}/absence-cases` },
        { id: 'leave-requests', label: 'Leave requests', description: 'List visible leave requests.', path: `${base}/leave-requests` },
      ];
    }
    if (role === 'STUDENT') {
      return [{
        id: 'absence-cases',
        label: 'My absence cases',
        description: 'List your absence cases.',
        path: '/api/student/absence-cases',
      }];
    }
    const actions: ApiAction[] = [{
      id: 'leave-requests',
      label: 'Leave requests',
      description: 'List leave requests submitted by this Parent.',
      path: '/api/parent/leave-requests',
    }];
    if (student) {
      actions.push({
        id: 'child-absence-cases',
        label: 'Child absence cases',
        description: `List absence cases for student ${student}.`,
        path: `/api/parent/students/${encodeURIComponent(student)}/absence-cases`,
      });
    }
    return actions;
  }

  if (module === 'marks') {
    if (role === 'STUDENT') {
      return [{
        id: 'published-marks',
        label: 'My published marks',
        description: 'List marks published for your account.',
        path: '/api/student/marks',
      }];
    }
    if ((role === 'ADMIN' || role === 'PARENT') && student) {
      const base = role === 'ADMIN' ? '/api/admin' : '/api/parent';
      return [{
        id: 'student-marks',
        label: role === 'ADMIN' ? 'Student marks' : 'Child published marks',
        description: `Read marks for student ${student}.`,
        path: `${base}/students/${encodeURIComponent(student)}/marks`,
      }];
    }
    return [];
  }

  if (module === 'notifications') {
    if (role === 'ADMIN') {
      return [
        {
          id: 'outbox-summary',
          label: 'Outbox summary',
          description: 'View notification delivery counts.',
          path: '/api/admin/notifications/outbox/summary',
        },
        {
          id: 'outbox-events',
          label: 'Outbox events',
          description: 'List notification delivery events.',
          path: '/api/admin/notifications/outbox',
        },
        {
          id: 'webhook-events',
          label: 'Webhook events',
          description: 'List recent WhatsApp webhook events.',
          path: '/api/admin/notifications/webhooks?limit=10',
        },
        {
          id: 'notification-defaults',
          label: 'Global defaults',
          description: 'Read default notification preferences.',
          path: '/api/admin/notification-preferences/defaults',
        },
      ];
    }
    if (role === 'PARENT') {
      return [{
        id: 'notification-preferences',
        label: 'My notification preferences',
        description: 'Read notification preferences for this Parent.',
        path: '/api/parent/notification-preferences',
      }];
    }
    return [];
  }

  return [];
}

function displayError(error: unknown): string {
  if (error instanceof Error) {
    return error.message;
  }
  return 'An unexpected error occurred.';
}

function initialTheme(): Theme {
  const savedTheme = localStorage.getItem(themeStorageKey);
  if (savedTheme === 'light' || savedTheme === 'dark') {
    return savedTheme;
  }
  return window.matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light';
}

function pretty(value: unknown): string {
  if (typeof value === 'string') {
    return value;
  }
  const serialized = JSON.stringify(value, null, 2);
  return serialized ?? 'No response body.';
}

function App() {
  const [session, setSession] = useState<AuthSession | null>(() => restoreSession());
  const [theme, setTheme] = useState<Theme>(initialTheme);
  const [loginView, setLoginView] = useState<'login' | 'help' | 'ticket'>('login');
  const [profile, setProfile] = useState<Profile | null>(null);
  const [profileError, setProfileError] = useState('');
  const [activeModule, setActiveModule] = useState<ModuleId>('overview');
  const [loginIdentifier, setLoginIdentifier] = useState('');
  const [password, setPassword] = useState('');
  const [loginError, setLoginError] = useState('');
  const [loginLoading, setLoginLoading] = useState(false);
  const [studentId, setStudentId] = useState('');
  const [sessionId, setSessionId] = useState('');
  const [results, setResults] = useState<Record<string, RequestState>>({});

  const availableModules = useMemo(
    () => session ? modulesByRole[session.role] : [],
    [session],
  );

  useEffect(() => {
    document.documentElement.dataset.theme = theme;
    localStorage.setItem(themeStorageKey, theme);
    document.querySelector('meta[name="theme-color"]')
      ?.setAttribute('content', theme === 'dark' ? '#0a1324' : '#f5f7fb');
  }, [theme]);

  useEffect(() => {
    if (!session) {
      setProfile(null);
      setProfileError('');
      return;
    }

    let active = true;
    apiRequest<Profile>(profilePath(session.role), { token: session.accessToken })
      .then((response) => {
        if (active) {
          setProfile(response);
          setProfileError('');
        }
      })
      .catch((error: unknown) => {
        if (active) {
          setProfileError(displayError(error));
          if (error instanceof ApiError && error.status === 401) {
            signOut();
          }
        }
      });
    return () => {
      active = false;
    };
  }, [session]);

  async function handleLogin(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setLoginError('');
    setLoginLoading(true);
    try {
      const authenticated = await login(loginIdentifier.trim(), password);
      saveSession(authenticated);
      setSession(authenticated);
      setPassword('');
      setActiveModule('overview');
      setLoginView('login');
      setResults({});
    } catch (error: unknown) {
      setLoginError(displayError(error));
    } finally {
      setLoginLoading(false);
    }
  }

  function signOut() {
    clearSession();
    setSession(null);
    setProfile(null);
    setResults({});
    setActiveModule('overview');
    setLoginView('login');
  }

  async function runAction(action: ApiAction) {
    if (!session) {
      return;
    }
    setResults((previous) => ({
      ...previous,
      [action.id]: { loading: true },
    }));
    try {
      const response = await apiRequest<unknown>(action.path, { token: session.accessToken });
      setResults((previous) => ({
        ...previous,
        [action.id]: { loading: false, data: response },
      }));
    } catch (error: unknown) {
      const message = displayError(error);
      setResults((previous) => ({
        ...previous,
        [action.id]: { loading: false, error: message },
      }));
      if (error instanceof ApiError && error.status === 401) {
        signOut();
        setLoginError('Your session expired. Please sign in again.');
      }
    }
  }

  if (!session) {
    const supportPageProps = {
      theme,
      onToggleTheme: () => setTheme((current) => current === 'light' ? 'dark' : 'light'),
      onBackToSignIn: () => setLoginView('login'),
    };
    if (loginView === 'help') {
      return (
        <SupportHomePage
          {...supportPageProps}
          onRaiseTicket={() => setLoginView('ticket')}
        />
      );
    }
    if (loginView === 'ticket') {
      return (
        <SupportTicketPage
          {...supportPageProps}
          onBackToHelp={() => setLoginView('help')}
        />
      );
    }
    return (
      <LoginPage
        loginIdentifier={loginIdentifier}
        password={password}
        error={loginError}
        loading={loginLoading}
        theme={theme}
        onToggleTheme={() => setTheme((current) => current === 'light' ? 'dark' : 'light')}
        onOpenHelp={() => setLoginView('help')}
        onIdentifierChange={setLoginIdentifier}
        onPasswordChange={setPassword}
        onSubmit={handleLogin}
      />
    );
  }

  const selectedModule = availableModules.find((item) => item === activeModule) ?? 'overview';
  const actions = actionsFor(session.role, selectedModule, studentId, sessionId);

  return (
    <div className="app-shell">
      <aside className="sidebar">
        <div className="brand">
          <div className="brand-mark">CC</div>
          <div>
            <strong>CollegeConnect</strong>
            <span>Campus portal</span>
          </div>
        </div>
        <div className="nav-label">WORKSPACE</div>
        <nav className="side-nav" aria-label="Main navigation">
          {availableModules.map((module) => (
            <button
              className={`nav-item ${selectedModule === module ? 'active' : ''}`}
              key={module}
              onClick={() => setActiveModule(module)}
              type="button"
            >
              <span className="nav-dot" />
              {moduleInfo[module].label}
            </button>
          ))}
        </nav>
        <div className="sidebar-footer">
          <span className="connection-dot" />
          API configured
          <small>{apiUrl()}</small>
        </div>
      </aside>

      <main className="main-area">
        <header className="topbar">
          <div className="breadcrumb">Workspace <span>/</span> {moduleInfo[selectedModule].label}</div>
          <div className="account-menu">
            <ThemeToggle
              theme={theme}
              onToggle={() => setTheme((current) => current === 'light' ? 'dark' : 'light')}
            />
            <div className="avatar">{session.role.slice(0, 1)}</div>
            <div className="account-copy">
              <strong>{profile?.displayName ?? session.loginIdentifier}</strong>
              <span>{roleLabel(session.role)}</span>
            </div>
            <button className="button button-quiet" onClick={signOut} type="button">Sign out</button>
          </div>
        </header>

        <div className="page-content" key={`${session.role}-${selectedModule}`}>
          {selectedModule === 'overview' ? (
            <Overview
              profile={profile}
              profileError={profileError}
              role={session.role}
              onNavigate={setActiveModule}
            />
          ) : selectedModule === 'profile' ? (
            <ProfilePage profile={profile} error={profileError} />
          ) : (
            <ModulePage
              module={selectedModule}
              role={session.role}
              actions={actions}
              studentId={studentId}
              sessionId={sessionId}
              results={results}
              onStudentIdChange={setStudentId}
              onSessionIdChange={setSessionId}
              onRun={runAction}
            />
          )}
        </div>
      </main>
    </div>
  );
}

function LoginPage(props: {
  loginIdentifier: string;
  password: string;
  error: string;
  loading: boolean;
  theme: Theme;
  onToggleTheme: () => void;
  onOpenHelp: () => void;
  onIdentifierChange: (value: string) => void;
  onPasswordChange: (value: string) => void;
  onSubmit: (event: FormEvent<HTMLFormElement>) => void;
}) {
  return (
    <main className="login-layout">
      <section className="login-promo">
        <div className="brand brand-light">
          <div className="brand-mark">CC</div>
          <div><strong>CollegeConnect</strong><span>Campus portal</span></div>
        </div>
        <div className="promo-copy">
          <span className="eyebrow">ONE CONNECTED CAMPUS</span>
          <h1>Everything your college community needs, in one place.</h1>
          <p>Access attendance, academic progress, leave workflows, and notifications through a secure role-based portal.</p>
        </div>
        <div className="promo-foot">Secure access for Admin, Professor, Student, and Parent.</div>
      </section>
      <section className="login-panel">
        <ThemeToggle theme={props.theme} onToggle={props.onToggleTheme} />
        <form className="login-card" onSubmit={props.onSubmit}>
          <span className="eyebrow">WELCOME BACK</span>
          <h2>Sign in</h2>
          <p className="muted">Use your CollegeConnect account to continue.</p>
          <label className="field-label" htmlFor="loginIdentifier">Login identifier</label>
          <input
            autoComplete="username"
            id="loginIdentifier"
            onChange={(event) => props.onIdentifierChange(event.target.value)}
            placeholder="name@college.edu"
            required
            value={props.loginIdentifier}
          />
          <label className="field-label" htmlFor="password">Password</label>
          <input
            autoComplete="current-password"
            id="password"
            onChange={(event) => props.onPasswordChange(event.target.value)}
            required
            type="password"
            value={props.password}
          />
          {props.error && <div className="notice notice-error" role="alert">{props.error}</div>}
          <button className="button button-primary login-submit" disabled={props.loading} type="submit">
            {props.loading ? 'Signing in…' : 'Sign in'}
          </button>
          <div className="login-note">
            Access is based on your account role.{' '}
            <a
              className="text-link"
              href="#support"
              onClick={(event) => {
                event.preventDefault();
                props.onOpenHelp();
              }}
            >
              Get help
            </a>
          </div>
        </form>
      </section>
    </main>
  );
}

function Overview(props: {
  profile: Profile | null;
  profileError: string;
  role: Role;
  onNavigate: (module: ModuleId) => void;
}) {
  const quickLinks: ModuleId[] = ['attendance', 'leave', 'marks', 'notifications'];
  return (
    <>
      <PageHeading
        eyebrow={`${roleLabel(props.role)} WORKSPACE`}
        title={`Good day${props.profile?.displayName ? `, ${props.profile.displayName}` : ''}`}
        description="Here is your CollegeConnect workspace."
      />
      {props.profileError && <div className="notice notice-error" role="alert">{props.profileError}</div>}
      <section className="summary-grid">
        <SummaryCard label="Account status" value={props.profile?.accountStatus ?? 'Loading'} tone="green" />
        <SummaryCard label="Your role" value={roleLabel(props.role)} />
        <SummaryCard label="Account ID" value={props.profile ? String(props.profile.accountId) : '—'} />
      </section>
      <section className="section-block">
        <div className="section-heading">
          <div><span className="eyebrow">YOUR MODULES</span><h2>Quick access</h2></div>
        </div>
        <div className="module-grid">
          {quickLinks.map((module, index) => (
            <button className="module-card" key={module} onClick={() => props.onNavigate(module)} type="button">
              <span className={`module-index index-${index + 1}`}>0{index + 1}</span>
              <strong>{moduleInfo[module].label}</strong>
              <span>{moduleInfo[module].description}</span>
              <span className="card-link">Open module <b>→</b></span>
            </button>
          ))}
        </div>
      </section>
      <section className="note-panel">
        <div className="note-icon">i</div>
        <div><strong>Connected to your backend</strong><p>Dashboard data is loaded from the Spring Boot API. Available actions depend on your account role and linked academic records.</p></div>
      </section>
    </>
  );
}

function ProfilePage({ profile, error }: { profile: Profile | null; error: string }) {
  return (
    <>
      <PageHeading eyebrow="ACCOUNT" title="Profile management" description="Profile information for the signed-in account." />
      {error && <div className="notice notice-error" role="alert">{error}</div>}
      {profile ? (
        <section className="profile-card">
          <div className="profile-heading">
            <div className="avatar avatar-large">{profile.role.slice(0, 1)}</div>
            <div><h2>{profile.displayName}</h2><span className="status-chip">{profile.accountStatus}</span></div>
          </div>
          <dl className="profile-details">
            <ProfileValue label="Account ID" value={String(profile.accountId)} />
            <ProfileValue label="Role" value={roleLabel(profile.role)} />
            <ProfileValue label="College identifier" value={profile.collegeIdentifier} />
            <ProfileValue label="Employee identifier" value={profile.employeeIdentifier} />
            <ProfileValue label="Verified mobile" value={profile.verifiedMobile} />
          </dl>
          <p className="muted small">Profile editing is not exposed by the current backend API.</p>
        </section>
      ) : !error ? <div className="loading-panel">Loading profile…</div> : null}
    </>
  );
}

function ModulePage(props: {
  module: ModuleId;
  role: Role;
  actions: ApiAction[];
  studentId: string;
  sessionId: string;
  results: Record<string, RequestState>;
  onStudentIdChange: (value: string) => void;
  onSessionIdChange: (value: string) => void;
  onRun: (action: ApiAction) => void;
}) {
  const requiresStudentId = (props.role === 'PARENT' && ['attendance', 'leave', 'marks'].includes(props.module))
    || (props.role === 'ADMIN' && props.module === 'marks');
  const hasSessionInput = (props.role === 'ADMIN' || props.role === 'PROFESSOR')
    && props.module === 'attendance';
  const unavailableText = props.module === 'marks' && props.role === 'PROFESSOR'
    ? 'The current Professor API supports creating assessments and entering marks; it has no read-only marks list.'
    : props.role === 'PROFESSOR' || props.role === 'STUDENT'
      ? 'There is no read endpoint for this module in the current API.'
      : 'Enter a linked student profile ID to load these records.';

  return (
    <>
      <PageHeading
        eyebrow={`${roleLabel(props.role)} MODULE`}
        title={moduleInfo[props.module].label}
        description={moduleInfo[props.module].description}
      />
      {(requiresStudentId || hasSessionInput) && (
        <section className="filter-bar">
          {requiresStudentId && (
            <label>
              Student profile ID
              <input
                inputMode="numeric"
                onChange={(event) => props.onStudentIdChange(event.target.value)}
                placeholder="Enter a student profile ID"
                value={props.studentId}
              />
            </label>
          )}
          {hasSessionInput && (
            <label>
              Session ID (optional)
              <input
                inputMode="numeric"
                onChange={(event) => props.onSessionIdChange(event.target.value)}
                placeholder="Enter a session ID to load its roster"
                value={props.sessionId}
              />
            </label>
          )}
        </section>
      )}
      {props.actions.length > 0 ? (
        <section className="action-grid">
          {props.actions.map((action) => (
            <article className="request-card" key={action.id}>
              <div className="request-card-top">
                <span className="method-chip">GET</span>
                <span className="endpoint">{action.path}</span>
              </div>
              <h3>{action.label}</h3>
              <p>{action.description}</p>
              <button
                className="button button-secondary"
                disabled={props.results[action.id]?.loading}
                onClick={() => props.onRun(action)}
                type="button"
              >
                {props.results[action.id]?.loading ? 'Loading…' : 'Load data'}
              </button>
              {props.results[action.id]?.error && (
                <div className="notice notice-error result-notice" role="alert">
                  {props.results[action.id]?.error}
                </div>
              )}
              {props.results[action.id]?.data !== undefined && (
                <pre className="json-result">{pretty(props.results[action.id]?.data)}</pre>
              )}
            </article>
          ))}
        </section>
      ) : (
        <div className="empty-panel">
          <div className="empty-icon">—</div>
          <h3>{requiresStudentId && !props.studentId.trim() ? 'A student account ID is required' : 'No read endpoint available'}</h3>
          <p>{requiresStudentId && !props.studentId.trim()
            ? 'Use the profile ID of a student linked to your account. Access is still checked by the backend.'
            : unavailableText}</p>
        </div>
      )}
      {props.module !== 'profile' && props.module !== 'overview' && (
        <p className="module-footnote">
          This first frontend increment calls the existing read APIs. Data-changing actions will be added alongside the workflow tests.
        </p>
      )}
    </>
  );
}

function PageHeading({ eyebrow, title, description }: { eyebrow: string; title: string; description: string }) {
  return (
    <div className="page-heading">
      <span className="eyebrow">{eyebrow}</span>
      <h1>{title}</h1>
      <p>{description}</p>
    </div>
  );
}

function SummaryCard({ label, value, tone }: { label: string; value: string; tone?: 'green' }) {
  return (
    <article className="summary-card">
      <span>{label}</span>
      <strong className={tone === 'green' ? 'text-green' : ''}>{value}</strong>
    </article>
  );
}

function ProfileValue({ label, value }: { label: string; value: string | null }) {
  return (
    <div>
      <dt>{label}</dt>
      <dd>{value || 'Not provided'}</dd>
    </div>
  );
}

function roleLabel(role: Role): string {
  return role.charAt(0) + role.slice(1).toLowerCase();
}

export default App;
