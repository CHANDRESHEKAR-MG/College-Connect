import { useEffect, useMemo, useState } from 'react';
import { apiRequest } from './api';

interface StudentProfile {
  studentId: number;
  fullName: string;
  usn: string;
  collegeEmail: string | null;
  department: string;
  programme: string;
  semester: string;
  section: string;
  lowAttendanceThreshold: number;
}

interface AttendanceSummary {
  submittedSessions: number;
  presentSessions: number;
  absentSessions: number;
  attendancePercentage: string | number;
}

interface AttendanceRow {
  subjectName: string;
  subjectCode: string;
  sessionDate: string;
  status: string;
}

interface PublishedMark {
  assessmentId: number;
  assessmentType: string;
  assessmentName: string;
  subjectCode: string;
  subjectName: string;
  value: string;
  maximumMarks: string | null;
  publishedRevision: number | null;
  publishedAt: string | null;
}

interface StudentNotification {
  id: number;
  title: string;
  message: string | null;
  createdAt: string;
  readAt: string | null;
}

function errorText(error: unknown): string {
  return error instanceof Error ? error.message : 'This data could not be loaded.';
}

export default function StudentDashboard({
  token,
}: {
  token: string;
}) {
  const [profile, setProfile] = useState<StudentProfile | null>(null);
  const [summary, setSummary] = useState<AttendanceSummary | null>(null);
  const [attendance, setAttendance] = useState<AttendanceRow[]>([]);
  const [marks, setMarks] = useState<PublishedMark[]>([]);
  const [notifications, setNotifications] = useState<StudentNotification[]>([]);
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [reload, setReload] = useState(0);

  useEffect(() => {
    let active = true;
    setErrors({});
    const now = new Date();
    const datePart = (value: Date) => [
      value.getFullYear(),
      String(value.getMonth() + 1).padStart(2, '0'),
      String(value.getDate()).padStart(2, '0'),
    ].join('-');
    const startDate = `${now.getFullYear()}-01-01`;
    const endDate = datePart(now);
    function load<T>(key: string, path: string, setValue: (value: T) => void) {
      apiRequest<T>(path, { token })
        .then((response) => { if (active) setValue(response); })
        .catch((error: unknown) => {
          if (!active) return;
          setErrors((previous) => ({ ...previous, [key]: errorText(error) }));
        });
    }
    load<StudentProfile>('profile', '/api/student/dashboard/profile', setProfile);
    load<AttendanceSummary>('attendanceSummary', '/api/student/attendance/summary', setSummary);
    load<AttendanceRow[]>('attendance', `/api/student/reports/attendance?startDate=${startDate}&endDate=${endDate}`, setAttendance);
    load<PublishedMark[]>('marks', '/api/student/marks', setMarks);
    load<StudentNotification[]>('notifications', '/api/student/notifications', setNotifications);
    return () => { active = false; };
  }, [token, reload]);

  const subjectAttendance = useMemo(() => {
    const groups = new Map<string, { code: string; name: string; present: number; absent: number }>();
    attendance.forEach((item) => {
      const key = item.subjectCode || item.subjectName || 'Unknown subject';
      const group = groups.get(key) ?? {
        code: item.subjectCode,
        name: item.subjectName,
        present: 0,
        absent: 0,
      };
      if (item.status.toUpperCase() === 'PRESENT') group.present += 1;
      if (item.status.toUpperCase() === 'ABSENT') group.absent += 1;
      groups.set(key, group);
    });
    return [...groups.values()].map((item) => ({
      ...item,
      total: item.present + item.absent,
      percentage: item.present + item.absent === 0
        ? null
        : Math.round((item.present * 10000) / (item.present + item.absent)) / 100,
    })).sort((a, b) => a.name.localeCompare(b.name));
  }, [attendance]);

  const trend = useMemo(() => {
    const weeks = new Map<string, { label: string; present: number; absent: number }>();
    attendance.forEach((record) => {
      const date = new Date(`${record.sessionDate}T00:00:00`);
      if (Number.isNaN(date.getTime())) return;
      const monday = new Date(date);
      monday.setDate(date.getDate() - ((date.getDay() + 6) % 7));
      const key = monday.toISOString().slice(0, 10);
      const point = weeks.get(key) ?? { label: monday.toLocaleDateString(undefined, { month: 'short', day: 'numeric' }), present: 0, absent: 0 };
      if (record.status.toUpperCase() === 'PRESENT') point.present += 1;
      if (record.status.toUpperCase() === 'ABSENT') point.absent += 1;
      weeks.set(key, point);
    });
    return [...weeks.entries()].sort(([a], [b]) => a.localeCompare(b)).slice(-8).map(([key, point]) => ({
      key,
      ...point,
      percentage: point.present + point.absent === 0
        ? 0
        : Math.round((point.present * 100) / (point.present + point.absent)),
    }));
  }, [attendance]);

  const percentage = summary ? Number(summary.attendancePercentage) : null;
  const lowThreshold = profile?.lowAttendanceThreshold ?? 75;
  const cieMarks = marks.filter((mark) => mark.assessmentType.toUpperCase() === 'CIE');
  const seeMarks = marks.filter((mark) => mark.assessmentType.toUpperCase() === 'SEE');
  const cieTotals = useMemo(() => {
    const groups = new Map<string, { subject: string; value: number; maximum: number; complete: boolean }>();
    cieMarks.forEach((mark) => {
      const key = mark.subjectCode || mark.subjectName;
      const value = Number(mark.value);
      const maximum = mark.maximumMarks === null ? Number.NaN : Number(mark.maximumMarks);
      const group = groups.get(key) ?? {
        subject: mark.subjectName,
        value: 0,
        maximum: 0,
        complete: true,
      };
      if (Number.isFinite(value)) group.value += value;
      else group.complete = false;
      if (Number.isFinite(maximum)) group.maximum += maximum;
      else group.complete = false;
      groups.set(key, group);
    });
    return [...groups.entries()].map(([key, group]) => ({ key, ...group }));
  }, [cieMarks]);
  const cieComparisons = useMemo(() => {
    const groups = new Map<string, PublishedMark[]>();
    cieMarks.forEach((mark) => {
      const key = mark.subjectCode || mark.subjectName;
      groups.set(key, [...(groups.get(key) ?? []), mark]);
    });
    const comparisons = new Map<string, { assessmentId: number | null; change: number }>();
    groups.forEach((group, key) => {
      const ordered = group
        .filter((mark) => mark.publishedAt !== null)
        .sort((a, b) => new Date(a.publishedAt ?? '').getTime() - new Date(b.publishedAt ?? '').getTime());
      if (ordered.length < 2) return;
      const previous = ordered[ordered.length - 2];
      const current = ordered[ordered.length - 1];
      const previousMaximum = Number(previous.maximumMarks);
      const currentMaximum = Number(current.maximumMarks);
      const previousPercentage = Number(previous.value) / previousMaximum * 100;
      const currentPercentage = Number(current.value) / currentMaximum * 100;
      if (previousMaximum > 0
        && currentMaximum > 0
        && Number.isFinite(previousPercentage)
        && Number.isFinite(currentPercentage)) {
        comparisons.set(key, {
          assessmentId: Number(current.assessmentId),
          change: currentPercentage - previousPercentage,
        });
      }
    });
    return comparisons;
  }, [cieMarks]);

  return (
    <>
      <header className="page-heading student-dashboard-heading">
        <div><span className="eyebrow">STUDENT WORKSPACE</span><h1>{profile ? `Welcome, ${profile.fullName}` : 'Your academic overview'}</h1><p>Your attendance, published results and college updates in one place.</p></div>
        <button className="button button-secondary" onClick={() => setReload((value) => value + 1)} type="button">Refresh dashboard</button>
      </header>
      {percentage !== null && percentage < lowThreshold && (
        <div className="notice notice-warning attendance-warning" role="status">
          Your overall attendance is {percentage.toFixed(2)}%, below the college policy threshold of {lowThreshold}%. Please review your subject attendance and contact your department if you need support.
        </div>
      )}

      <section className="summary-grid student-summary-grid">
        <SummaryCard label="Overall attendance" value={percentage === null ? '—' : `${percentage.toFixed(2)}%`} hint={errors.attendanceSummary ?? 'Based on recorded present and absent sessions'} />
        <SummaryCard label="Sessions recorded" value={summary ? String(summary.submittedSessions) : '—'} hint={summary ? `${summary.presentSessions} present · ${summary.absentSessions} absent` : (errors.attendanceSummary ?? 'Attendance totals will appear when recorded')} />
        <SummaryCard label="Published assessments" value={marks.length.toString()} hint={errors.marks ?? 'Only marks published by your college are shown'} />
      </section>

      <section className="student-dashboard-grid">
        <article className="dashboard-panel attendance-panel">
          <PanelHeading eyebrow="ATTENDANCE" title="Subject-wise attendance" />
          {errors.attendance ? <EmptyState message={errors.attendance} /> : subjectAttendance.length === 0 ? <EmptyState message="No attendance records have been submitted for this academic year yet." /> : (
            <div className="subject-attendance-list">{subjectAttendance.map((subject) => (
              <div className="subject-attendance-row" key={subject.code || subject.name}>
                <div className="subject-attendance-copy"><strong>{subject.name || 'Subject'}</strong><span>{subject.code || '—'} · {subject.present} present · {subject.absent} absent</span></div>
                <div className="subject-attendance-score"><strong>{subject.percentage === null ? '—' : `${subject.percentage.toFixed(1)}%`}</strong><span>{subject.total} sessions</span></div>
              </div>
            ))}</div>
          )}
          {summary && <p className="panel-footnote">{summary.presentSessions} present and {summary.absentSessions} absent sessions are currently recorded.</p>}
        </article>

        <article className="dashboard-panel trend-panel">
          <PanelHeading eyebrow="RECENT HISTORY" title="Attendance trend" />
          {errors.attendance ? <EmptyState message={errors.attendance} /> : trend.length === 0 ? <EmptyState message="Attendance trend will appear when session records are available." /> : (
            <div aria-label="Weekly attendance trend" className="attendance-chart" role="img">
              {trend.map((item) => <div className="trend-column" key={item.key}><span className="trend-value">{item.percentage}%</span><div className="trend-bar-track"><span className="trend-bar" style={{ height: `${Math.max(item.percentage, 3)}%` }} /></div><small>{item.label}</small></div>)}
            </div>
          )}
        </article>
      </section>

      <section className="student-dashboard-grid">
        <article className="dashboard-panel">
          <PanelHeading eyebrow="CONTINUOUS INTERNAL EVALUATION" title="CIE marks" />
          {errors.marks ? <EmptyState message={errors.marks} /> : cieMarks.length === 0 ? <EmptyState message="No CIE marks have been published for your account yet." /> : (
            <>
              {cieTotals.some((item) => item.complete) && <div className="cie-total-list">{cieTotals.filter((item) => item.complete).map((item) => <div key={item.key}><span>{item.subject} total</span><strong>{item.value} / {item.maximum}</strong></div>)}</div>}
              <div className="table-scroll"><table className="academic-table"><thead><tr><th>Subject</th><th>Assessment</th><th>Published marks</th><th>Revision</th><th>Vs previous published</th></tr></thead><tbody>
                {cieMarks.map((mark) => {
                  const key = mark.subjectCode || mark.subjectName;
                  const comparison = cieComparisons.get(key);
                  const showComparison = comparison?.assessmentId === mark.assessmentId;
                  return <tr key={`${mark.assessmentType}-${mark.assessmentName}-${mark.subjectCode}`}><td>{mark.subjectName}<span className="table-subline">{mark.subjectCode}</span></td><td>{mark.assessmentName}</td><td><strong>{mark.value}</strong>{mark.maximumMarks && <span className="table-subline">out of {mark.maximumMarks}</span>}</td><td>#{mark.publishedRevision ?? '—'}</td><td>{showComparison && comparison ? <span className={comparison.change > 0.01 ? 'performance-up' : comparison.change < -0.01 ? 'performance-down' : 'performance-steady'}>{comparison.change > 0.01 ? 'Improved' : comparison.change < -0.01 ? 'Declined' : 'No change'} · {comparison.change > 0 ? '+' : ''}{comparison.change.toFixed(1)} pts</span> : '—'}</td></tr>;
                })}
              </tbody></table></div>
            </>
          )}
        </article>
        <article className="dashboard-panel">
          <PanelHeading eyebrow="SEMESTER END EXAMINATION" title="SEE results" />
          {errors.marks ? <EmptyState message={errors.marks} /> : seeMarks.length === 0 ? <EmptyState message="No SEE results have been published for your account yet. Results will appear here when released." /> : (
            <div className="table-scroll"><table className="academic-table"><thead><tr><th>Subject</th><th>Examination</th><th>Published result</th></tr></thead><tbody>
              {seeMarks.map((mark) => <tr key={`${mark.assessmentName}-${mark.subjectCode}`}><td>{mark.subjectName}<span className="table-subline">{mark.subjectCode}</span></td><td>{mark.assessmentName}</td><td><strong>{mark.value}</strong></td></tr>)}
            </tbody></table></div>
          )}
        </article>
      </section>

      <section className="student-dashboard-grid">
        <article className="dashboard-panel">
          <PanelHeading eyebrow="STUDENT PROFILE" title="Academic details" />
          {errors.profile ? <EmptyState message={errors.profile} /> : profile ? (
            <dl className="profile-details student-academic-profile">
              <div><dt>Full name</dt><dd>{profile.fullName}</dd></div><div><dt>USN</dt><dd>{profile.usn}</dd></div>
              <div><dt>Department</dt><dd>{profile.department}</dd></div><div><dt>Programme</dt><dd>{profile.programme}</dd></div>
              <div><dt>Semester</dt><dd>{profile.semester}</dd></div><div><dt>Section</dt><dd>{profile.section}</dd></div>
              <div><dt>Registered college email</dt><dd>{profile.collegeEmail || 'Not provided'}</dd></div>
            </dl>
          ) : <EmptyState message="Loading your academic profile…" />}
        </article>
        <article className="dashboard-panel">
          <PanelHeading eyebrow="CAMPUS UPDATES" title="Notifications" />
          {errors.notifications ? <EmptyState message={errors.notifications} /> : notifications.length === 0 ? <EmptyState message="You have no college notifications right now." /> : (
            <div className="student-notification-list">{notifications.map((item) => (
              <article className="student-notification" key={item.id}><div className="notification-meta"><strong>{item.title}</strong><time dateTime={item.createdAt}>{new Date(item.createdAt).toLocaleDateString()}</time></div><p>{item.message || 'There are no additional details for this notification.'}</p>{!item.readAt && <span className="notification-unread">New</span>}</article>
            ))}</div>
          )}
        </article>
      </section>
    </>
  );
}

function SummaryCard({ label, value, hint }: { label: string; value: string; hint: string }) {
  return <article className="summary-card student-summary-card"><span>{label}</span><strong>{value}</strong><small>{hint}</small></article>;
}

function PanelHeading({ eyebrow, title }: { eyebrow: string; title: string }) {
  return <div className="panel-heading"><span className="eyebrow">{eyebrow}</span><h2>{title}</h2></div>;
}

function EmptyState({ message }: { message: string }) {
  return <div className="student-empty-state"><span className="empty-icon">—</span><p>{message}</p></div>;
}
