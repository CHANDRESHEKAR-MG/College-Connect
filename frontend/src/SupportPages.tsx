import { useState } from 'react';
import type { FormEvent } from 'react';
import { ApiError, apiRequest } from './api';
import ThemeToggle from './ThemeToggle';
import type { Theme } from './ThemeToggle';

const SUPPORT_EMAIL = 'chandan555gowdag@gmail.com';
const SUPPORT_PHONE = '+918867082993';
const WHATSAPP_PHONE = SUPPORT_PHONE.replace(/\D/g, '');

type ContactMethod = 'EMAIL' | 'SMS' | 'WHATSAPP';
type SupportCategory =
  | 'ACCOUNT_ACCESS'
  | 'ATTENDANCE'
  | 'MARKS'
  | 'LEAVE'
  | 'NOTIFICATIONS'
  | 'TECHNICAL'
  | 'OTHER';
type Impact = 'LOW' | 'MODERATE' | 'HIGH' | 'CRITICAL';

interface TicketFormValues {
  name: string;
  email: string;
  phone: string;
  category: SupportCategory;
  location: string;
  subject: string;
  whatHappened: string;
  expectedResult: string;
  whenOccurred: string;
  impact: Impact;
  preferredContact: ContactMethod;
}

interface TicketResponse {
  ticketReference: string;
  message: string;
}

const categoryOptions: Array<{ value: SupportCategory; label: string }> = [
  { value: 'ACCOUNT_ACCESS', label: 'Login or account access' },
  { value: 'ATTENDANCE', label: 'Attendance' },
  { value: 'MARKS', label: 'Marks and assessments' },
  { value: 'LEAVE', label: 'Leave or absence' },
  { value: 'NOTIFICATIONS', label: 'Notifications' },
  { value: 'TECHNICAL', label: 'Technical issue' },
  { value: 'OTHER', label: 'Something else' },
];

const contactOptions: Array<{ value: ContactMethod; label: string; detail: string }> = [
  { value: 'EMAIL', label: 'Email', detail: 'Reply to the email you provide' },
  { value: 'WHATSAPP', label: 'WhatsApp', detail: 'Follow up on your phone number' },
  { value: 'SMS', label: 'SMS', detail: 'Follow up by text message' },
];

function contactLinks() {
  const message = 'Hello CollegeConnect Support, I need help with my account.';
  return {
    whatsapp: `https://wa.me/${WHATSAPP_PHONE}?text=${encodeURIComponent(message)}`,
    sms: `sms:${SUPPORT_PHONE}?body=${encodeURIComponent(message)}`,
    email: `mailto:${SUPPORT_EMAIL}?subject=${encodeURIComponent('CollegeConnect support')}`,
  };
}

function SupportHeader({
  theme,
  onToggleTheme,
  onBackToSignIn,
}: {
  theme: Theme;
  onToggleTheme: () => void;
  onBackToSignIn: () => void;
}) {
  return (
    <header className="support-header">
      <div className="brand">
        <div className="brand-mark">CC</div>
        <div><strong>CollegeConnect</strong><span>Support centre</span></div>
      </div>
      <div className="support-header-actions">
        <ThemeToggle theme={theme} onToggle={onToggleTheme} />
        <button className="button button-quiet" onClick={onBackToSignIn} type="button">
          Back to sign in
        </button>
      </div>
    </header>
  );
}

export function SupportHomePage({
  theme,
  onToggleTheme,
  onBackToSignIn,
  onRaiseTicket,
}: {
  theme: Theme;
  onToggleTheme: () => void;
  onBackToSignIn: () => void;
  onRaiseTicket: () => void;
}) {
  const links = contactLinks();
  return (
    <main className="support-layout">
      <SupportHeader
        theme={theme}
        onToggleTheme={onToggleTheme}
        onBackToSignIn={onBackToSignIn}
      />
      <div className="support-content">
        <section className="support-hero">
          <span className="eyebrow">COLLEGECONNECT HELP</span>
          <h1>How can we help?</h1>
          <p>Choose a direct contact channel or create a support ticket with the details our team needs to investigate.</p>
        </section>

        <section className="support-section" aria-labelledby="contact-options-title">
          <div className="support-section-heading">
            <div>
              <span className="eyebrow">GET IN TOUCH</span>
              <h2 id="contact-options-title">Contact our support team</h2>
            </div>
            <span className="support-availability">Support desk</span>
          </div>
          <div className="support-contact-grid">
            <a className="support-contact-card" href={links.whatsapp} rel="noreferrer" target="_blank">
              <span className="support-contact-icon contact-whatsapp" aria-hidden="true">W</span>
              <strong>Chat on WhatsApp</strong>
              <span>Start a conversation with our support number.</span>
              <b>Open WhatsApp <span aria-hidden="true">↗</span></b>
            </a>
            <a className="support-contact-card" href={links.sms}>
              <span className="support-contact-icon contact-sms" aria-hidden="true">SMS</span>
              <strong>Send an SMS</strong>
              <span>Message the support team from your phone.</span>
              <b>{SUPPORT_PHONE}</b>
            </a>
            <a className="support-contact-card" href={links.email}>
              <span className="support-contact-icon contact-email" aria-hidden="true">@</span>
              <strong>Email support</strong>
              <span>Send details directly to our support inbox.</span>
              <b>{SUPPORT_EMAIL}</b>
            </a>
          </div>
        </section>

        <section className="ticket-cta">
          <div className="ticket-cta-icon" aria-hidden="true">?</div>
          <div>
            <span className="eyebrow">NEED A REQUEST REFERENCE?</span>
            <h2>Raise a support ticket</h2>
            <p>Tell us what happened, where it happened, and what you expected. We’ll email a ticket reference after submission.</p>
          </div>
          <button className="button button-primary" onClick={onRaiseTicket} type="button">
            Create a ticket <span aria-hidden="true">→</span>
          </button>
        </section>
        <p className="support-privacy-note">
          Include only the information needed to resolve your issue. Never share your password or access token.
        </p>
      </div>
    </main>
  );
}

const emptyForm: TicketFormValues = {
  name: '',
  email: '',
  phone: '',
  category: 'ACCOUNT_ACCESS',
  location: '',
  subject: '',
  whatHappened: '',
  expectedResult: '',
  whenOccurred: '',
  impact: 'MODERATE',
  preferredContact: 'EMAIL',
};

export function SupportTicketPage({
  theme,
  onToggleTheme,
  onBackToSignIn,
  onBackToHelp,
}: {
  theme: Theme;
  onToggleTheme: () => void;
  onBackToSignIn: () => void;
  onBackToHelp: () => void;
}) {
  const [values, setValues] = useState<TicketFormValues>(emptyForm);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');
  const [result, setResult] = useState<TicketResponse | null>(null);

  async function submitTicket(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError('');
    setSubmitting(true);
    try {
      const response = await apiRequest<TicketResponse>('/api/support/tickets', {
        method: 'POST',
        body: {
          ...values,
          phone: values.phone.trim(),
          whenOccurred: values.whenOccurred.trim(),
        },
      });
      setResult(response);
    } catch (requestError: unknown) {
      if (requestError instanceof ApiError && requestError.status === 429) {
        setError('Too many ticket attempts. Please wait a few minutes or contact support directly.');
      } else if (requestError instanceof ApiError && requestError.status === 503) {
        setError('We could not deliver your ticket email right now. Please contact support using WhatsApp, SMS, or email.');
      } else if (requestError instanceof ApiError && requestError.status === 400) {
        setError('Please review the required fields and contact details, then try again.');
      } else if (requestError instanceof ApiError && [401, 403, 404].includes(requestError.status)) {
        setError('The ticket service is not available on the running backend yet. Restart it with the latest version, or contact support directly.');
      } else if (requestError instanceof Error) {
        setError(requestError.message);
      } else {
        setError('We could not submit your ticket. Please try again or contact support directly.');
      }
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <main className="support-layout">
      <SupportHeader
        theme={theme}
        onToggleTheme={onToggleTheme}
        onBackToSignIn={onBackToSignIn}
      />
      <div className="support-content support-form-content">
        <button className="text-link support-back-link" onClick={onBackToHelp} type="button">
          <span aria-hidden="true">←</span> Support options
        </button>
        <section className="support-hero support-hero-compact">
          <span className="eyebrow">SUPPORT REQUEST</span>
          <h1>Tell us what’s going on</h1>
          <p>Clear details help us route your issue to the right team and resolve it faster.</p>
        </section>

        {result ? (
          <section className="ticket-success" role="status">
            <div className="ticket-success-mark" aria-hidden="true">✓</div>
            <span className="eyebrow">REQUEST RECEIVED</span>
            <h2>Your ticket is on its way</h2>
            <p>{result.message}</p>
            <div className="ticket-reference">
              <span>Ticket reference</span>
              <strong>{result.ticketReference}</strong>
            </div>
            <p className="small muted">
              Keep this reference for follow-up. Your preferred reply channel and phone number were included in the ticket email.
            </p>
            <div className="support-success-actions">
              <button className="button button-primary" onClick={onBackToSignIn} type="button">Return to sign in</button>
              <button className="button button-secondary" onClick={() => { setResult(null); setValues(emptyForm); }} type="button">
                Raise another ticket
              </button>
            </div>
          </section>
        ) : (
          <form className="ticket-form" onSubmit={submitTicket}>
            <section className="ticket-form-section">
              <div className="ticket-form-section-heading">
                <span className="step-number">01</span>
                <div><h2>About you</h2><p>How can our team identify and reach you?</p></div>
              </div>
              <div className="ticket-field-grid">
                <label className="ticket-field">
                  <span className="ticket-field-label">Full name <span className="required-mark" aria-hidden="true">*</span></span>
                  <input
                    autoComplete="name"
                    maxLength={100}
                    onChange={(event) => setValues({ ...values, name: event.target.value })}
                    required
                    value={values.name}
                  />
                </label>
                <label className="ticket-field">
                  <span className="ticket-field-label">Email address <span className="required-mark" aria-hidden="true">*</span></span>
                  <input
                    autoComplete="email"
                    maxLength={254}
                    onChange={(event) => setValues({ ...values, email: event.target.value })}
                    required
                    type="email"
                    value={values.email}
                  />
                </label>
                <label className="ticket-field">
                  <span className="ticket-field-label">
                    Phone number{values.preferredContact !== 'EMAIL' && <> <span className="required-mark" aria-hidden="true">*</span></>}
                  </span>
                  <input
                    autoComplete="tel"
                    maxLength={24}
                    onChange={(event) => setValues({ ...values, phone: event.target.value })}
                    required={values.preferredContact !== 'EMAIL'}
                    type="tel"
                    value={values.phone}
                  />
                </label>
                <fieldset className="ticket-field ticket-contact-field">
                  <legend>Preferred reply channel</legend>
                  <div className="contact-preference-options">
                    {contactOptions.map((option) => (
                      <label className={`preference-option ${values.preferredContact === option.value ? 'selected' : ''}`} key={option.value}>
                        <input
                          checked={values.preferredContact === option.value}
                          name="preferredContact"
                          onChange={() => setValues({ ...values, preferredContact: option.value })}
                          type="radio"
                          value={option.value}
                        />
                        <span><strong>{option.label}</strong><small>{option.detail}</small></span>
                      </label>
                    ))}
                  </div>
                  <small className="field-hint">The ticket is sent to the support inbox by email. This preference tells the team how you’d like them to reply.</small>
                </fieldset>
              </div>
            </section>

            <section className="ticket-form-section">
              <div className="ticket-form-section-heading">
                <span className="step-number">02</span>
                <div><h2>Describe the issue</h2><p>A few specifics help us investigate without follow-up questions.</p></div>
              </div>
              <div className="ticket-field-grid">
                <label className="ticket-field">
                  <span className="ticket-field-label">Issue type <span className="required-mark" aria-hidden="true">*</span></span>
                  <select
                    onChange={(event) => setValues({ ...values, category: event.target.value as SupportCategory })}
                    required
                    value={values.category}
                  >
                    {categoryOptions.map((option) => <option key={option.value} value={option.value}>{option.label}</option>)}
                  </select>
                </label>
                <label className="ticket-field">
                  <span className="ticket-field-label">Where did it happen? <span className="required-mark" aria-hidden="true">*</span></span>
                  <input
                    maxLength={100}
                    onChange={(event) => setValues({ ...values, location: event.target.value })}
                    placeholder="For example: Sign-in page or Attendance"
                    required
                    value={values.location}
                  />
                </label>
                <label className="ticket-field ticket-field-full">
                  <span className="ticket-field-label">Short summary <span className="required-mark" aria-hidden="true">*</span></span>
                  <input
                    maxLength={140}
                    onChange={(event) => setValues({ ...values, subject: event.target.value })}
                    placeholder="Summarize the issue in a few words"
                    required
                    value={values.subject}
                  />
                </label>
                <label className="ticket-field ticket-field-full">
                  <span className="ticket-field-label">What happened? <span className="required-mark" aria-hidden="true">*</span></span>
                  <textarea
                    maxLength={4000}
                    minLength={10}
                    onChange={(event) => setValues({ ...values, whatHappened: event.target.value })}
                    placeholder="What were you trying to do, and what did you see instead?"
                    required
                    rows={5}
                    value={values.whatHappened}
                  />
                  <small className="field-hint">{values.whatHappened.length}/4000 characters</small>
                </label>
                <label className="ticket-field ticket-field-full">
                  <span className="ticket-field-label">What did you expect to happen? <span className="required-mark" aria-hidden="true">*</span></span>
                  <textarea
                    maxLength={1200}
                    onChange={(event) => setValues({ ...values, expectedResult: event.target.value })}
                    placeholder="Describe the result you expected."
                    required
                    rows={3}
                    value={values.expectedResult}
                  />
                </label>
                <label className="ticket-field">
                  When did it happen?
                  <input
                    onChange={(event) => setValues({ ...values, whenOccurred: event.target.value })}
                    type="datetime-local"
                    value={values.whenOccurred}
                  />
                </label>
                <label className="ticket-field">
                  <span className="ticket-field-label">How much does this affect you? <span className="required-mark" aria-hidden="true">*</span></span>
                  <select
                    onChange={(event) => setValues({ ...values, impact: event.target.value as Impact })}
                    required
                    value={values.impact}
                  >
                    <option value="LOW">Low — minor inconvenience</option>
                    <option value="MODERATE">Moderate — some work is blocked</option>
                    <option value="HIGH">High — important work is blocked</option>
                    <option value="CRITICAL">Critical — unable to use the service</option>
                  </select>
                </label>
              </div>
            </section>

            {error && <div className="notice notice-error" role="alert">{error}</div>}
            <div className="ticket-form-footer">
              <p>By submitting, you agree to share these details with the CollegeConnect support team.</p>
              <button className="button button-primary ticket-submit" disabled={submitting} type="submit">
                {submitting ? 'Sending ticket…' : 'Submit support ticket'}
                {!submitting && <span aria-hidden="true">→</span>}
              </button>
            </div>
          </form>
        )}
      </div>
    </main>
  );
}
