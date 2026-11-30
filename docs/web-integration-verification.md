# BankGuard local web verification

Verified on 30 November 2026 with Java 17, Maven 3.9.12 and Chromium.
The development-branch run used disposable SQLite databases. A seeded database created by the baseline code at `9bad024` was copied and upgraded twice. Both SQLite integrity checks passed, the legacy project and task survived, and the original file retained its SHA-256 checksum.

| Check | Result |
| --- | --- |
| GitHub baseline at `9bad024` | 117 Java tests passed |
| Integrated Maven suite | 128 Java and HTTP tests passed |
| Legacy data migration | Existing project and task survived repeated startup; owner checks held across browser and console services |
| Browser onboarding | Confirmation validation, password visibility, one-time setup and failed sign-in passed |
| Authentication and account administration | Lockout, time-based session expiration, account changes, role-based access, session revocation and logout passed across Java and browser tests |
| Personal workspace | Project and task creation, task progress, project completion and reopening passed in Chromium |
| Assignments and portfolio | Draft reload, submission, completion-based selection and removal on reopening passed in Chromium |
| Project privacy | Cross-account reads and updates were denied; explicit summary sharing and revocation passed; reports remained owner-only |
| GRC workflow | Risk, control, assessment, evidence, review, finding, remediation, independent verification and closure passed; premature approval and closure were rejected |
| CRO reporting | Empty and populated views, authorised access, risk ownership and denial of administrator access passed |
| PDF export | Chromium download, saved fields, byte-for-byte original embedded logo and page numbers passed; text was independently extracted with Poppler; Java tests checked long reports and escaping |
| Frontend | Mobile navigation, keyboard focus and reduced-motion preference passed the Chromium smoke check |

The first HTTP run exposed an imported fixture that started the test server
without initialising SQLite. The fixture now provisions a temporary database.
Chromium exposed an origin check failure on the setup form caused by the
referrer policy. Browser form submission passed after changing it to
`same-origin`.

## Limits of verification

- Browser acceptance covered Chromium. Firefox, Safari, screen readers and a
  comprehensive WCAG audit were outside this run.
- The acceptance run submits the IT risk module. The other five case studies
  use the same persistence and feedback path.
- Legacy projects have no trustworthy owner information. They remain in the
  existing shared console workspace. Private browser projects start with a
  recorded owner, and optional sharing grants only summary access.
- Each project has one guided assignment. Public sharing and evidence-file
  upload are unavailable. Evidence is recorded as references.
- The imported PDF format uses WinAnsi fonts. Characters outside that
  encoding may be replaced in exported reports.
- The app is a local educational system with fictional records. Production
  deployment, penetration testing and financial compliance certification were
  outside this verification.
