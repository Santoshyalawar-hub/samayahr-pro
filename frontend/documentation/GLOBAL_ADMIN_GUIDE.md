# SamayaHR Global Admin Guide

## Purpose

The Global Admin console is the SamayaHR platform owner's workspace. It is used for platform-wide tenant operations and does not replace the Company Admin or Employee portals. The console is available only to an authenticated account with the `GLOBAL_ADMIN` authority.

## Navigation

| Area | Page | Main use |
| --- | --- | --- |
| Platform | Dashboard | Review platform/company summaries and recent activity exposed by the current dashboard APIs. |
| Platform | Companies | Find, register, view, edit, activate/suspend, and manage tenant companies. |
| Platform | Subscriptions | Review and manage company subscription data exposed by the subscription API. |
| SaaS Business Management | Billing & Invoices | Create saved invoices for a selected tenant, download invoice PDFs, submit invoice emails, and record manual payments. |
| SaaS Business Management | Revenue Management | Review actual invoice totals, recorded collections, current outstanding balances, overdue balances, trends, and payment history. |
| Platform | Plans & Features | Create plan records and edit feature entitlements for a plan. |
| Platform | User Management | Search the platform user directory and manage supported account status changes. |
| Insights & Operations | Analytics | Review platform analytics currently returned by the analytics APIs. |
| Insights & Operations | Salary Slip Settings | Configure platform defaults and tenant-specific salary slip options. |
| Insights & Operations | System Logs | Inspect available platform activity/audit records. |
| Security & Configuration | Security & Compliance | Review the security information currently supported by the page and backend. |
| Security & Configuration | Support | Review tickets across tenants and update supported ticket states/add notes. |
| Security & Configuration | Platform Settings | Review or change settings represented by the existing settings APIs. |
| Security & Configuration | Maintenance Mode | Publish or remove the platform maintenance notice. Global Admin access remains available. |
| Security & Configuration | Email Communications | Review platform email settings and manage templates or supported sends. |

## Common workflows

### Register a company

1. Open **Companies** and choose **Add Company**. The wizard is intentionally opened on demand.
2. Complete the existing steps: Company Info, Admin, Contact, Subscription, and Slip Settings.
3. Review the registration summary and submit. Company registration and salary slip settings use the existing backend endpoints.
4. After creation, use the company actions to inspect or edit its record and upload its logo. Logo upload is saved against that company through the backend.

### Inspect one company's workspace

1. Search/filter the Companies list by company name, admin email, or tenant code.
2. Choose **View workspace** on the company card or table row.
3. The workspace keeps the selected company's tenant code visible and offers Overview, Employees, Company Administrators, Departments, Hierarchy, Subscription, Plans & Features, Salary Slip, Support, Activity, Company Configuration, Branding, and Security & Access sections.
4. The workspace selection is remembered while moving between Global Admin modules. Tenant employee, ticket, activity, salary settings, and hierarchy reads use the selected company ID or tenant code.
5. Return to the directory with **Back to Companies**.

In **Departments**, edit an employee's department and save it; changes are checked against the selected company on the server. In **Hierarchy**, create a root or add, edit, and delete reporting nodes; each request carries the selected tenant code and is authorized by the backend. The **Subscription** section can assign an active plan or renew a term and displays the resulting activity history. Salary settings, support, activity, and entitlements read from company-scoped APIs. Company configuration uses the saved company record.

### Manage plans and entitlements

1. Open **Plans & Features** and select a plan.
2. Search or filter the feature catalog, change feature toggles, and save.
3. The backend persists plan-feature state. Feature access is enforced by the backend entitlement filter; frontend visibility alone does not grant access.
4. Creating a plan creates a plan record. Configure its feature availability before assigning it to tenants.
5. Configure the plan description, catalog price/currency, duration, trial days, employee limit, and storage limit in the plan configuration panel. These values are saved as plan metadata; no payment is charged from this console.

### Issue invoices and record local payments

1. Open **Billing & Invoices**, select one company card, and create an invoice using the actual billable amount, dates, plan label, and tax/discount amounts.
2. Download the saved invoice PDF or submit it to the registered company contact. A successful response means the mail provider accepted submission; it does not confirm delivery.
3. Open payment history for an invoice and record a manual payment with date, method, reference, and notes. The backend rejects amounts above the remaining balance and recalculates the invoice state.
4. Open **Revenue Management** to review actual invoice and payment history. It does not estimate recurring revenue. Figures are not combined across multiple currencies.

### Configure salary slip defaults or a tenant

1. Open **Salary Slip Settings**.
2. Use global defaults for the platform baseline, or select a tenant/company for a scoped configuration.
3. Save the settings for that tenant. The backend checks tenant scope for company administrators and allows platform administrators to access authorized tenant settings.
4. Registration also submits the Slip Settings step for the newly created tenant.

### Operate maintenance mode

1. Open **Maintenance Mode**, update the announcement and optional estimated completion time, and set the desired state.
2. Save and confirm the operation.
3. The backend persists the maintenance setting. The application checks the public status endpoint; the maintenance filter blocks non-Global-Admin access while enabled, preserving the operator's recovery path.

### Review users, support, logs, and email

- **User Management** reads the platform directory. Account state changes use the Global Admin status endpoint; the final active Global Admin cannot be disabled and an administrator cannot disable their own account.
- **Support** reads tickets across companies. Use search/status filters and the ticket detail action to inspect and apply the supported update.
- **System Logs** and **Analytics** show only data returned by their connected APIs. If a filter or metric is unavailable, the UI must not invent a value.
- **Email Communications** uses the platform email endpoints. A provider submission response means the provider accepted the request; it is not proof of final inbox delivery.
- **Email history** offers retry for supported automated onboarding and subscription reminder messages that failed before provider submission. Custom one-off messages cannot be reconstructed for retry.
- **Security & Compliance** includes successful and failed sign-in events recorded by the authentication API. The platform does not expose JWT session revocation or a full infrastructure compliance assessment.

## Feature coverage notes

Company cards, shared company selection, scoped employee/admin lists, department editing, hierarchy mutation, company tickets, salary slip settings, activity, plan entitlements, subscription assignment/renewal, invoice records, PDF downloads, invoice email submission, manual payments, revenue views, supported email retry, and logo operations are connected to backend APIs. Company-specific analytics are based on actual company, employee, and activity records. Payment gateway processing, final email delivery receipts, future maintenance start scheduling, session revocation, and comprehensive feature-adoption analytics require additional services or infrastructure.

## Tenant branding

Company logo and display name are company data. The authenticated `/api/tenant/branding` endpoint derives the tenant from the JWT, and Company Admin, Employee, and Super Admin headers refresh their logo/name from that endpoint. The existing by-tenant company lookup is also restricted to the caller's own tenant. Global Admin keeps SamayaHR platform branding and shows selected-company context in its workspace. Uploaded company logos are also used by the salary slip generation path.

## Troubleshooting

- **401/403:** Sign in again and confirm the account has the Global Admin role. Backend authorization is authoritative.
- **Empty company user list:** Check that the user record has the selected company ID or tenant code. The UI does not merge users from other tenants.
- **Save failure:** Keep the displayed server error and retry after checking API availability and field validation.
- **Missing module detail:** Some requirements in the platform redesign brief need new backend capabilities. Current support is recorded in the backend implementation document; do not treat a visual placeholder as a completed operation.

## Frontend implementation map

- Shell and page registry: `src/app/AppShell.jsx`
- Navigation: `src/features/GlobalAdmin/components/Sidebar.jsx`
- Global Admin pages: `src/features/GlobalAdmin/pages/`
- Authenticated API client: `src/lib/apiClient.js`
- Shared UI primitives: `src/components/ui/`

The Global Admin work is scoped to its own shell and pages. Shared routing/authentication and backend changes must remain backward compatible with the other portals.
