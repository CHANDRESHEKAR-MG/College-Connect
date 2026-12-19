import { useEffect, useMemo, useState } from 'react';
import type { FormEvent } from 'react';
import { apiRequest, ApiError } from './api';

interface Student {
  studentId: number;
  accountId: number;
  fullName: string;
  usn: string;
  collegeEmail: string | null;
  departmentId: number;
  department: string;
  programmeId: number;
  programme: string;
  semesterId: number;
  semester: string;
  sectionId: number;
  section: string;
  accountStatus: string;
  onboardingEmailStatus: string;
  passwordChangeRequired: boolean;
}

interface StudentOptions {
  departments: { id: number; name: string }[];
  programmes: { id: number; departmentId: number; name: string }[];
  semesters: { id: number; name: string; academicYear: string }[];
  sections: { id: number; programmeId: number; semesterId: number; name: string }[];
}

interface StudentForm {
  fullName: string;
  usn: string;
  collegeEmail: string;
  departmentId: string;
  programmeId: string;
  semesterId: string;
  sectionId: string;
}

const emptyForm: StudentForm = {
  fullName: '',
  usn: '',
  collegeEmail: '',
  departmentId: '',
  programmeId: '',
  semesterId: '',
  sectionId: '',
};

function messageOf(error: unknown): string {
  if (error instanceof ApiError || error instanceof Error) return error.message;
  return 'The request could not be completed.';
}

export default function StudentManagementPage({ token }: { token: string }) {
  const [students, setStudents] = useState<Student[]>([]);
  const [options, setOptions] = useState<StudentOptions | null>(null);
  const [query, setQuery] = useState('');
  const [departmentId, setDepartmentId] = useState('');
  const [semesterId, setSemesterId] = useState('');
  const [sectionId, setSectionId] = useState('');
  const [form, setForm] = useState<StudentForm>(emptyForm);
  const [showForm, setShowForm] = useState(false);
  const [selectedStudent, setSelectedStudent] = useState<Student | null>(null);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [busyStudentId, setBusyStudentId] = useState<number | null>(null);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [reload, setReload] = useState(0);

  useEffect(() => {
    let active = true;
    apiRequest<StudentOptions>('/api/admin/students/options', { token })
      .then((data) => { if (active) setOptions(data); })
      .catch((reason: unknown) => { if (active) setError(messageOf(reason)); });
    return () => { active = false; };
  }, [token]);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setError('');
    const params = new URLSearchParams();
    if (query.trim()) params.set('query', query.trim());
    if (departmentId) params.set('departmentId', departmentId);
    if (semesterId) params.set('semesterId', semesterId);
    if (sectionId) params.set('sectionId', sectionId);
    apiRequest<Student[]>(`/api/admin/students?${params.toString()}`, { token })
      .then((data) => { if (active) setStudents(data); })
      .catch((reason: unknown) => { if (active) setError(messageOf(reason)); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [token, query, departmentId, semesterId, sectionId, reload]);

  const programmes = useMemo(
    () => options?.programmes.filter((item) => item.departmentId === Number(form.departmentId)) ?? [],
    [options, form.departmentId],
  );
  const sections = useMemo(
    () => options?.sections.filter((item) =>
      item.programmeId === Number(form.programmeId)
      && item.semesterId === Number(form.semesterId)) ?? [],
    [options, form.programmeId, form.semesterId],
  );

  async function createStudent(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setSaving(true);
    setError('');
    setNotice('');
    try {
      const student = await apiRequest<Student>('/api/admin/students', {
        token,
        method: 'POST',
        body: {
          ...form,
          usn: form.usn.trim().toUpperCase(),
          fullName: form.fullName.trim(),
          collegeEmail: form.collegeEmail.trim(),
          departmentId: Number(form.departmentId),
          programmeId: Number(form.programmeId),
          semesterId: Number(form.semesterId),
          sectionId: Number(form.sectionId),
        },
      });
      setShowForm(false);
      setForm(emptyForm);
      setReload((value) => value + 1);
      setNotice(
        student.onboardingEmailStatus === 'PENDING'
          ? `Student account created for ${student.usn}. Credential email is queued for delivery.`
          : `Student account created for ${student.usn}, but credential email is unavailable. Configure secure email delivery and use Reset password to issue a fresh credential.`,
      );
    } catch (reason: unknown) {
      setError(messageOf(reason));
    } finally {
      setSaving(false);
    }
  }

  async function performSensitiveAction(student: Student, action: 'resend-onboarding' | 'reset-password') {
    const title = action === 'reset-password' ? 'Reset this student’s password?' : 'Resend onboarding credentials?';
    const detail = action === 'reset-password'
      ? 'This will invalidate the current password and require the student to change the new temporary password at their next login.'
      : 'A new temporary password will be issued. The current password will stop working and the student must change it at next login.';
    if (!window.confirm(`${title}\n\n${detail}`)) return;

    setBusyStudentId(student.studentId);
    setError('');
    setNotice('');
    try {
      const updated = await apiRequest<Student>(
        `/api/admin/students/${student.studentId}/${action}`,
        { token, method: 'POST' },
      );
      setSelectedStudent(updated);
      setReload((value) => value + 1);
      setNotice(
        updated.onboardingEmailStatus === 'PENDING'
          ? `A new temporary credential was queued for ${updated.usn}.`
          : `Password reset for ${updated.usn}, but email delivery is unavailable. Configure secure email delivery before issuing usable credentials.`,
      );
    } catch (reason: unknown) {
      setError(messageOf(reason));
    } finally {
      setBusyStudentId(null);
    }
  }

  return (
    <>
      <header className="page-heading student-admin-heading">
        <div>
          <span className="eyebrow">ADMINISTRATION</span>
          <h1>Student management</h1>
          <p>Create student accounts, review onboarding status, and manage secure credential delivery.</p>
        </div>
        <button className="button button-primary" onClick={() => { setShowForm(true); setError(''); }} type="button">
          Add student
        </button>
      </header>

      {notice && <div className="notice notice-success" role="status">{notice}</div>}
      {error && <div className="notice notice-error" role="alert">{error}</div>}

      {showForm && (
        <form className="student-form-card" onSubmit={createStudent}>
          <div className="section-heading">
            <div><span className="eyebrow">NEW ACCOUNT</span><h2>Student academic profile</h2></div>
            <button className="button button-quiet" onClick={() => setShowForm(false)} type="button">Close</button>
          </div>
          <div className="student-form-grid">
            <label>Full name<input autoComplete="name" maxLength={160} onChange={(event) => setForm({ ...form, fullName: event.target.value })} required value={form.fullName} /></label>
            <label>USN<input autoCapitalize="characters" maxLength={60} onChange={(event) => setForm({ ...form, usn: event.target.value.toUpperCase() })} required value={form.usn} /></label>
            <label>Official college email<input autoComplete="email" maxLength={254} onChange={(event) => setForm({ ...form, collegeEmail: event.target.value })} required type="email" value={form.collegeEmail} /></label>
            <label>Department<select onChange={(event) => setForm({ ...form, departmentId: event.target.value, programmeId: '', sectionId: '' })} required value={form.departmentId}><option value="">Select department</option>{options?.departments.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}</select></label>
            <label>Programme<select disabled={!form.departmentId} onChange={(event) => setForm({ ...form, programmeId: event.target.value, sectionId: '' })} required value={form.programmeId}><option value="">Select programme</option>{programmes.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}</select></label>
            <label>Semester<select onChange={(event) => setForm({ ...form, semesterId: event.target.value, sectionId: '' })} required value={form.semesterId}><option value="">Select semester</option>{options?.semesters.map((item) => <option key={item.id} value={item.id}>{item.name} · {item.academicYear}</option>)}</select></label>
            <label>Section<select disabled={!form.programmeId || !form.semesterId} onChange={(event) => setForm({ ...form, sectionId: event.target.value })} required value={form.sectionId}><option value="">Select section</option>{sections.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}</select></label>
          </div>
          {options && options.departments.length === 0 && <p className="notice notice-warning">No academic departments are configured yet. Add the department, programme, semester and section before onboarding students.</p>}
          <div className="form-actions">
            <span className="muted small">A secure temporary password will be generated. It is never shown or stored in plaintext.</span>
            <button className="button button-primary" disabled={saving || !options?.departments.length} type="submit">{saving ? 'Creating account…' : 'Create student account'}</button>
          </div>
        </form>
      )}

      <section className="student-filter-card">
        <label className="student-search">Search name or USN<input onChange={(event) => setQuery(event.target.value)} placeholder="e.g. Ananya or 1AB23CS001" value={query} /></label>
        <label>Department<select onChange={(event) => setDepartmentId(event.target.value)} value={departmentId}><option value="">All departments</option>{options?.departments.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}</select></label>
        <label>Semester<select onChange={(event) => setSemesterId(event.target.value)} value={semesterId}><option value="">All semesters</option>{options?.semesters.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}</select></label>
        <label>Section<select onChange={(event) => setSectionId(event.target.value)} value={sectionId}><option value="">All sections</option>{options?.sections.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}</select></label>
      </section>

      <section className="student-table-card">
        <div className="student-table-header"><div><span className="eyebrow">STUDENT DIRECTORY</span><h2>Accounts <span className="count-pill">{students.length}</span></h2></div><button className="button button-secondary" onClick={() => setReload((value) => value + 1)} type="button">Refresh list</button></div>
        {loading ? <div className="loading-panel">Loading student accounts…</div> : students.length === 0 ? (
          <div className="empty-panel student-empty"><div className="empty-icon">—</div><h3>No students match these filters</h3><p>Create a student account or adjust the search and academic filters.</p></div>
        ) : (
          <div className="table-scroll"><table className="student-table">
            <thead><tr><th>Student</th><th>Academic placement</th><th>Account</th><th>Email delivery</th><th>First login</th><th>Actions</th></tr></thead>
            <tbody>{students.map((student) => (
              <tr key={student.studentId}>
                <td><button className="student-name-link" onClick={() => setSelectedStudent(student)} type="button">{student.fullName}</button><span className="table-subline">{student.usn}</span><span className="table-subline">{student.collegeEmail ?? 'Email not provided'}</span></td>
                <td>{student.department}<span className="table-subline">{student.programme} · Sem {student.semester} · {student.section}</span></td>
                <td><span className="status-pill">{student.accountStatus}</span></td>
                <td><span className={`status-pill status-${student.onboardingEmailStatus.toLowerCase()}`}>{emailStatusLabel(student.onboardingEmailStatus)}</span></td>
                <td>{student.passwordChangeRequired ? 'Required' : 'Complete'}</td>
                <td><div className="student-row-actions"><button className="button button-quiet" onClick={() => setSelectedStudent(student)} type="button">Details</button><button className="button button-quiet" disabled={busyStudentId === student.studentId} onClick={() => performSensitiveAction(student, 'resend-onboarding')} type="button">Resend</button><button className="button button-quiet" disabled={busyStudentId === student.studentId} onClick={() => performSensitiveAction(student, 'reset-password')} type="button">Reset password</button></div></td>
              </tr>
            ))}</tbody>
          </table></div>
        )}
      </section>

      {selectedStudent && (
        <div className="dialog-backdrop" role="presentation" onClick={() => setSelectedStudent(null)}>
          <section aria-labelledby="student-detail-title" aria-modal="true" className="student-detail-dialog" onClick={(event) => event.stopPropagation()} role="dialog">
            <div className="student-table-header"><div><span className="eyebrow">STUDENT RECORD</span><h2 id="student-detail-title">{selectedStudent.fullName}</h2></div><button aria-label="Close student details" className="button button-quiet" onClick={() => setSelectedStudent(null)} type="button">Close</button></div>
            <dl className="profile-details">
              <div><dt>USN</dt><dd>{selectedStudent.usn}</dd></div><div><dt>College email</dt><dd>{selectedStudent.collegeEmail ?? 'Not provided'}</dd></div>
              <div><dt>Department</dt><dd>{selectedStudent.department}</dd></div><div><dt>Programme</dt><dd>{selectedStudent.programme}</dd></div>
              <div><dt>Semester / section</dt><dd>{selectedStudent.semester} / {selectedStudent.section}</dd></div><div><dt>Account</dt><dd>{selectedStudent.accountStatus}</dd></div>
              <div><dt>Email delivery</dt><dd>{emailStatusLabel(selectedStudent.onboardingEmailStatus)}</dd></div><div><dt>Password change required</dt><dd>{selectedStudent.passwordChangeRequired ? 'Yes' : 'No'}</dd></div>
            </dl>
          </section>
        </div>
      )}
    </>
  );
}

function emailStatusLabel(status: string): string {
  switch (status) {
    case 'PENDING': return 'Pending delivery';
    case 'SENT': return 'Sent';
    case 'FAILED': return 'Failed';
    case 'UNAVAILABLE': return 'Unavailable — configuration required';
    case 'NOT_QUEUED': return 'Not queued';
    default: return status;
  }
}
