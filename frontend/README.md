# CollegeConnect frontend

React + TypeScript frontend for the existing Spring Boot API. It provides role-aware sign-in, profile management, dashboards, and read-only views for the currently available attendance, leave/absence, marks, and notification endpoints.

## Run locally

1. Start the backend at `http://localhost:8080`.
2. Copy `.env.example` to `.env.local` if the API runs at another URL; set `VITE_API_BASE_URL`.
3. From this directory, run:

   ```cmd
   npm install
   npm run dev
   ```

4. Open `http://localhost:5173`.

The backend's default CORS allowlist already includes `http://localhost:5173`. Sign in with an existing account. Parent password login is available only for the development test account while the backend runs with the `dev` profile.

The access token is kept in `sessionStorage` for the current browser tab and cleared on sign out or expiry. The frontend reads the role claim only to select the UI; the backend remains responsible for authorization.

The interface follows the system color preference on first visit. Use the theme toggle to switch between light and dark mode; the choice is saved in browser storage. Page and card transitions are intentionally subtle and respect the operating system's reduced-motion preference.

The login page's **Get help** link opens the support centre with WhatsApp, SMS, and email shortcuts plus a structured ticket form. Ticket submission uses `POST /api/support/tickets`; the backend must have SMTP configured for delivery. The form's preferred reply channel is included in the email, while the direct-contact links open the user's messaging or mail app. The ticket email is the support record; the application does not persist tickets or automatically send SMS/WhatsApp notifications.

Write actions for attendance, leave/absence, marks, and notification operations are intentionally not exposed in this initial integration. Add them alongside the workflow test fixtures so requests can be tested against valid records.
