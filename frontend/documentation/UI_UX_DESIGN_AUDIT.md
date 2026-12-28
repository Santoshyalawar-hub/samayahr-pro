# SamayaHR UI/UX Standardization Audit

## Status

Phase 1 audit only. No frontend code, routes, APIs, business logic, validation, or data were changed. No attached screenshots were available in the current request, so this audit uses the existing source as the visual reference.

The audit covers the four authenticated role portals and their shared application chrome. Public marketing pages are outside the role portal inventory below; login and password recovery remain shared entry screens and should use the global design tokens if the user approves implementation.

## Existing role page inventory

Pages below are the destinations in `frontend/src/app/Navroutes.jsx`. This audit preserves all of them unless a future approved design review identifies an exact duplicate.

| Role | Existing pages |
|---|---|
| Employee (15) | My Dashboard; Attendance; Leave; Finance Hub; Payslips; Reimbursements; Tax Declaration; Performance; Assets; Documents; Policy Vault; Help & Support; Notifications; Exit Portal; Exit Status |
| Admin (28) | Dashboard; Manage Employees; Add Employee; Attendance; Work Arrangements; Leave Management; Payroll; Finance Hub; Finance Overview; Manual Entry; Auto Payroll; Salary Revisions; Performance; Assets; Org Hierarchy; Employee Documents; HR Documents; Policy Vault; Reimbursements; Exit Requests; Tax Declarations; Payslip Management; Compliance; Audit Logs; Notifications; Support; Management; Company |
| Super Admin (10) | Dashboard; Employees; Manage Admins; Add Employee; Finance; Attendance; Work Arrangements; HR Documents; Policy Vault; Support |
| Global Admin (10) | Dashboard; Companies; Subscriptions; Users & Roles; Reports; Salary Setup; Security; Support Tickets; Audit Logs; Settings |

## Findings and proposed decisions

### 1. Shell, header, and page structure

**What exists:** `AdminLayout`, `EmployeeLayout`, `SuperAdminLayout`, and `GlobalAdminLayout` independently define sidebar, topbar, page scroll, background, and content padding. Their matching navigation components are separate implementations. Admin main padding is 28px 32px; Employee uses responsive Tailwind padding; Global Admin uses 24px; Super Admin page padding is often set inside each page. There is no consistent 1280px content container.

**Inconsistency:** role portals differ in alignment, topbar contents, page width, vertical scrolling, background, mobile behavior, and where page padding is applied. Several page components also own their own full page width and padding, so shell sizing is not predictable.

**Proposed keep / merge / remove:**

- Keep one shared responsive shell, one Sidebar, one Topbar, and role-configured navigation. Keep each role's current destinations and permission visibility.
- Merge the four shell implementations around the same layout contract. Role identity, company identity, profile actions, and navigation data remain configurable.
- Keep one PageHeader per page: title, one-line description, and right-side actions. Remove the second copy of the current page title from the topbar where that page already has an `h1`.
- Keep company/user identity in the topbar and product identity in the sidebar. Remove repeated decorative `SamayaHR` or role/department labels from page-level hero banners.
- Replace current page-owned outer padding with the shared 24px page container and 1280px maximum width. Keep page-specific content and form spacing inside it.

### 2. Tokens, typography, and surfaces

**What exists:** `frontend/src/styles/index.css` defines some global type/color variables, but several values do not match the requested brand palette or type scale. It still has navy/blue/teal variables, blue radial page backgrounds, old gradient hero styles, and a selector that tries to restyle inline gradient banners. Components additionally define local colors, font sizes, padding, shadows, borders, and gradients in inline styles, Tailwind classes, and injected `<style>` blocks.

**Inconsistency:** plus jakarta sans is globally declared, while pages and navbars import or specify DM Sans, Sora, Outfit, Figtree, and Inter. CSS also globally forces a font with `!important`. Color families include navy, teal, blue, purple, and multiple oranges; card radius, input height, label size, shadows, and spacing differ between modules. The existing CSS variables are not a single source of truth.

**Proposed keep / merge / remove:**

- Keep Plus Jakarta Sans and the requested orange/white palette. Put the supplied exact palette, font sizes/weights, spacing steps, radius values, control height, status colors, and layout widths in global CSS variables.
- Merge repeated page values into semantic tokens and shared component variants. Migrate page-local styling to those tokens instead of preserving parallel design constants.
- Remove per-page font imports, duplicated token objects, hard-coded brand colors, gradient title backgrounds, and CSS overrides that target incidental markup such as `div[style*="linear-gradient"]`.
- Keep green, amber, and red for status meaning only. Keep hierarchy or chart color differentiation only where data meaning requires it; use accessible status/series tokens rather than arbitrary page branding.

### 3. Shared components and controls

**What exists:** shared UI components include `PageShell` and `StatCard`. `PageShell` adds its own branded gradient hero and does not define the requested neutral header structure. It has no `max-width` container. `StatCard` hard-codes a navy/blue/teal tone map. Buttons, fields, cards, tables, tabs, steppers, badges, modals, toasts, and empty/loading/error states are mostly repeated in individual pages.

**Inconsistency:** visually similar controls use different dimensions, labels, colors, border radii, and states. Pages implement table headers, badges, card headers, modal shells, and loading/empty messages independently.

**Proposed keep / merge / remove:**

- Keep all current fields, table columns, actions, validation, and state behavior.
- Replace the current generic `PageShell`/`StatCard` styling with shared components that follow the approved tokens and PageHeader structure.
- Build one shared component each for Button, Input, Card, Stat, Table, Tabs, Stepper, Badge, Modal, Toast, and Empty/Loading/Error states. Preserve variants only for actual role or semantic needs.
- Merge repeated page-local modal/table/status implementations into those shared components after approval. Do not remove page content or actions during this merge.

### 4. Icons and repeated visual elements

**What exists:** role pages use `lucide-react`, `react-icons/fi`, custom inline SVG path helpers, and emoji icons. Sidebar and topbar components also define their own brand logo/initials treatments and similar profile/logout/notification controls.

**Inconsistency:** stroke, size, alignment, and visual weight differ. Similar notification, logout, refresh, employee, and action icons are drawn or sourced differently.

**Proposed keep / merge / remove:**

- Keep Lucide as the one icon library, since it is already the most broadly used installed library.
- Replace equivalent inline path helpers, Feather icons, and emoji used as interface icons with Lucide equivalents. Keep emojis only if they are actual user-provided content, not controls.
- Keep one shared brand/logo fallback and one implementation for profile, notification, logout, and refresh controls.

### 5. Exact duplicate information and actions

| Page / element | Duplicate found | Proposed decision and reason |
|---|---|---|
| Super Admin Dashboard | `Active Staff` and `Admins` are in the top stat cards and repeated in `Workforce Overview`. The Departments helper also repeats the staff total already shown by `Total Employees`. | Keep the headline stat cards as the primary summary. Remove the repeated Active Staff/Admins rows and the repeated staff total from the department helper. Keep `Inactive` in Workforce Overview because it is not represented in a stat card. The underlying employee/admin data remains available on the existing Employees and Manage Admins pages. |
| Role page headers | The page title is passed to role navbars and page components commonly render their own page heading. Header/hero blocks also repeat the `SamayaHR` brand or role label. | Keep the title in PageHeader and the user/company context in Topbar. Remove the second page title and repeated decorative brand label after checking each page. |
| Refresh controls | Topbars and some pages independently expose refresh/reload buttons. Their labels and behavior vary (browser reload versus page data refresh). | Keep a single clearly named refresh action in a consistent location. During implementation, preserve the page's data-refresh behavior where available; do not replace it with a hard browser reload if that changes behavior. |
| Finance and payroll destinations | Admin has Finance Hub, Finance Overview, Payroll, Auto Payroll, Manual Entry, and Payslip Management. Employee has Finance Hub plus reimbursement, tax, and payslip pages. | Keep these destinations. Their navigation/summary and transaction/processing functions are distinct, so merging or removing them would hide existing workflows. Use links from overview pages instead of repeating detailed charts or tables. |
| Exit workflows | Employee has Exit Portal and Exit Status; Admin has Exit Requests. | Keep all three. Submission, employee status tracking, and Admin review are distinct role actions. Group visually under a consistent Exit naming pattern only if it does not alter routes. |
| Documents | Admin has Employee Documents and HR Documents; Super Admin has HR Documents; Employee has Documents. | Keep all destinations because user/company document scopes differ. Use consistent naming and layout; do not merge lists with different ownership or permissions. |
| Support | Employee Help & Support, Admin Support, and Global Admin Support Tickets are separate role views. | Keep all. Standardize the ticket UI while retaining role-specific actions and data scope. |

No other exact duplicated metric was confirmed in this source pass. Other repeated cards, charts, tables, and actions should be checked against rendered pages before removal so unique information is not lost.

### 6. Responsive layout and readability

**What exists:** layouts mix fixed viewport heights, `overflow: hidden`, inline widths, responsive Tailwind classes, fixed multi-column grids, and page-specific mobile rules. Content padding and topbar contents are different by role. Several tables and dashboards use minimum/fixed widths and desktop-only grid definitions.

**Inconsistency:** a design that fits one role/page at desktop width may overflow or compress controls on another at 1024px and 390px. Small labels are often 9–12px, below the requested 13px label size. Shared contrast is also inconsistent because muted text and brand text colors vary.

**Proposed keep / merge / remove:**

- Keep existing data and actions; make the shared shell and page container responsive at 1440px, 1024px, and 390px.
- Merge responsive rules into shared breakpoints and components. At mobile widths, stack PageHeader actions, allow table overflow or use existing row/card presentations, and make navigation collapsible without hiding functionality.
- Raise shared text to the specified scale and check contrast for muted text, status badges, disabled controls, and focus states.

## Proposed implementation sequence after approval

1. Add the global design tokens and shared components in the frontend.
2. Standardize the shared shell, sidebar, topbar, and PageHeader for all roles.
3. Apply the system to Admin Dashboard first and show it for review. Keep all data, actions, and routes.
4. After Dashboard approval, migrate pages module by module in this order: Employee; Admin; Super Admin; Global Admin. Keep route and API behavior unchanged.
5. Verify each page at 1440px, 1024px, and 390px. Check that every existing field/action remains and report visual changes, duplicate removals, and any screens not checked.

## Phase 2–3 review checkpoint

The user approved the design direction and then approved continuing beyond the Dashboard. Shared tokens and UI primitives are in place. The four role layouts now use a shared responsive shell, and all pages inherit a common content width, typography, control sizing, and responsive navigation treatment. The Admin Dashboard uses the shared page header, cards, stats, buttons, and design tokens.

Global Admin Maintenance Mode and Email Communications now use the shared PageShell; the email history view stays inside the Email Communications page without repeating its title. The remaining Feather icons in Admin HR Documents, Super Admin HR Documents, and Employee Documents were migrated to Lucide.

Repeated dark-gradient Global Admin headers are normalized through the shared stylesheet: the duplicated SamayaHR label is hidden, the header surface uses the brand system, and header actions use consistent button styling. Dynamic status copy and existing actions remain visible.

The shared header treatment now also covers the recurring Admin dark-gradient hero pattern, standardizing its surface, title, description, and header actions while hiding the repeated brand line. The Admin production build passes; page-specific flows and API interactions remain unchanged.

The Admin sidebar was corrected after visual review: the shared shell had changed its surface to white without changing its legacy white navigation text. The sidebar now has readable dark labels and icons, orange active/hover states, visible company status text, and a non-inverted logo. Admin pages inherit these fixes through the shared shell.

All Admin folder pages now use the shared `PageHeader`, including Add Employee, Attendance, Assets, Admin Management, Company Management, Documents, HR Documents, Finance Hub, Finance Overview, payroll, performance, support, and hierarchy screens. Existing refresh, export, create, filter/tab, navigation, contact, tenant, and stepper information was moved into shared header actions or metadata. The old hero blocks were removed where they were replaced; page-specific stats and content remain. The final frontend production build passes.

The approved Super Admin Dashboard duplicate summaries were removed: Active Staff and Admin counts remain in the primary stat cards, while Workforce Overview retains only the distinct Inactive count. The Departments helper now shows only department count, since total staff is already in the stat cards.

The frontend production build passed after these changes. This verifies compilation and bundling only; it does not replace interactive review at 1440px, 1024px, and 390px. The Admin folder migration is complete at the shared PageHeader level. Employee, Super Admin, and the remaining Global Admin screens still need page-by-page migration and responsive review.
