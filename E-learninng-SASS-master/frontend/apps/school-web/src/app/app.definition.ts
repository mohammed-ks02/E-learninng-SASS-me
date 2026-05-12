import { FrontendDefinition } from '@frontend/shared-models';

export const SCHOOL_WEB_DEFINITION = {
  id: 'school',
  logicalName: 'school-web',
  title: 'School Backoffice',
  summary:
    'Edudash-inspired workspace for academic structure, SIS workflows, learning, finance, communication, and tenant-safe audit review.',
  audience: 'SCHOOL_ADMIN, DIRECTION, TEACHER, ACCOUNTING',
  authRealm: 'Keycloak realm: school-saas',
  gateway: 'Gateway: localhost:8090',
  workspaceNote:
    'Live features sit beside planned placeholders, and every workflow stays aligned with the existing backend contracts instead of local mock stores.',
  theme: {
    accent: '#0f766e',
    accentSoft: '#ccfbf1',
    accentStrong: '#134e4a',
    highlight: '#f59e0b',
    surface: '#f8fafc',
    ink: '#0f172a',
  },
  metrics: [
    {
      label: 'Routes',
      value: '8',
      note: 'Overview plus seven service-aligned school workflows',
    },
    {
      label: 'Primary roles',
      value: '4',
      note: 'Admin, direction, teacher, and accounting personas',
    },
    {
      label: 'Gateway',
      value: '8090',
      note: 'Frontend traffic remains behind the current backend entry point',
    },
  ],
  sections: [
    {
      title: 'Workspace',
      summary: 'Shared landing route and shell-level context for school users.',
      features: [
        {
          slug: 'overview',
          title: 'Overview',
          summary:
            'Starting point for the school-facing workspace, with the shell, route placeholders, and service alignment visible in one place.',
          service: 'gateway',
          roles: ['SCHOOL_ADMIN', 'DIRECTION', 'TEACHER', 'ACCOUNTING'],
          bullets: [
            'Shows the school-only route map without mixing operator workflows.',
            'Keeps the frontend addition focused on the documented backend services.',
            'Acts as the safe landing route while feature pages are still placeholders.',
          ],
          callout:
            'Shell-first route intended for future dashboards, alerts, and shortcuts once real API wiring begins.',
          metrics: [
            {
              label: 'Audience',
              value: '4',
              note: 'School-specific roles defined in the architecture doc',
            },
            {
              label: 'Scope',
              value: 'Tenant',
              note: 'Strict isolation remains enforced by the backend',
            },
            {
              label: 'State',
              value: 'Ready',
              note: 'Common shell and placeholder routes are operational',
            },
          ],
        },
      ],
    },
    {
      title: 'Setup',
      summary:
        'Tenant structure and people management routed to the existing tenant and people services.',
      features: [
        {
          slug: 'structure',
          title: 'Academic structure',
          summary:
            'Live school structure workspace for academic years, levels, classes, and subjects backed by the tenant service.',
          service: 'tenant-service',
          roles: ['SCHOOL_ADMIN'],
          bullets: [
            'Uses the existing tenant-service endpoints for list and create flows without hardcoding tenant values.',
            'Keeps school provisioning inside school-web instead of mixing setup work into operator-web.',
            'Relies on server-side tenant and role enforcement while the UI only guides navigation.',
          ],
          callout:
            'Production-ready foundation for tenant-scoped academic structure management and future edit workflows.',
          metrics: [
            {
              label: 'Service',
              value: 'Tenant',
              note: 'Backed by the existing tenant-service module',
            },
            {
              label: 'Roles',
              value: '1',
              note: 'Academic structure matches the SCHOOL_ADMIN backend policy',
            },
            {
              label: 'Mode',
              value: 'Live',
              note: 'Tenant-scoped list and create flows are available',
            },
          ],
        },
        {
          slug: 'people',
          title: 'People & assignments',
          summary:
            'Reserved for profiles, teacher assignments, and parent-child linking owned by the people service.',
          service: 'people-service',
          roles: ['SCHOOL_ADMIN', 'DIRECTION'],
          bullets: [
            'Aligned with the people-service responsibility in the architecture document.',
            'Supports future teacher assignment and relationship management views.',
            'Avoids introducing fake profile contracts before the APIs are consumed.',
          ],
          callout:
            'Placeholder for school-facing profile administration and assignment management.',
          metrics: [
            {
              label: 'Service',
              value: 'People',
              note: 'Profiles and assignments stay in the dedicated service',
            },
            {
              label: 'Roles',
              value: '2',
              note: 'School admin and direction manage staff structures',
            },
            {
              label: 'Flows',
              value: 'Links',
              note: 'Assignments and parent-child relations are expected here',
            },
          ],
        },
      ],
    },
    {
      title: 'Daily operations',
      summary:
        'Admissions and attendance placeholders tied to the SIS service and V1 manual attendance rules.',
      features: [
        {
          slug: 'admissions',
          title: 'Admissions',
          summary:
            'Live admission queue and review workflow for SCHOOL_ADMIN and DIRECTION users backed by the SIS service.',
          service: 'sis-service',
          roles: ['SCHOOL_ADMIN', 'DIRECTION'],
          bullets: [
            'Loads the tenant-scoped admissions queue with status filters, sorting, and paginated detail navigation.',
            'Keeps parent-facing submission logic out of this backoffice app while exposing review, approve, and reject actions.',
            'Surfaces supporting document references from the existing SIS document endpoint without inventing local contracts.',
          ],
          callout:
            'Production-ready school-side admission workflow with queue filtering, detail review, and status transitions.',
          metrics: [
            {
              label: 'Service',
              value: 'SIS',
              note: 'Admissions stay under the student information service',
            },
            {
              label: 'Roles',
              value: '2',
              note: 'Review and approval belong to school admin and direction',
            },
            {
              label: 'Flow',
              value: 'Live',
              note: 'Queue, detail, review, approve, and reject are wired to SIS',
            },
          ],
        },
        {
          slug: 'attendance',
          title: 'Attendance',
          summary:
            'Live teacher-first attendance workspace for session creation, bulk marking, session history, and student summaries backed by the SIS service.',
          service: 'sis-service',
          roles: ['SCHOOL_ADMIN', 'DIRECTION', 'TEACHER'],
          bullets: [
            'Creates and closes attendance sessions through the existing teacher-owned SIS workflow without touching backend contracts.',
            'Supports table-driven bulk marking, read-only session history, and student attendance summaries for school admins, direction, and teachers.',
            'Keeps the UI honest about current backend limits by avoiding invented roster endpoints and preserving manual but typed operational flows.',
          ],
          callout:
            'Production-ready attendance foundation with teacher-only mutation actions, paginated records, and student summary lookup.',
          metrics: [
            {
              label: 'Service',
              value: 'SIS',
              note: 'Attendance sessions and records stay inside the SIS domain',
            },
            {
              label: 'Roles',
              value: '3',
              note: 'Teachers mutate sessions while admin roles remain read-capable',
            },
            {
              label: 'Flow',
              value: 'Live',
              note: 'Create, mark, close, records, and summary views are wired to SIS',
            },
          ],
        },
      ],
    },
    {
      title: 'Learning & finance',
      summary:
        'Academic evaluation and billing surfaces aligned to the learning and finance services.',
      features: [
        {
          slug: 'learning',
          title: 'Learning',
          summary:
            'Live learning workspace for teacher-owned assessments, bulk grade entry, and report-card operations backed by the learning service.',
          service: 'learning-service',
          roles: ['SCHOOL_ADMIN', 'DIRECTION', 'TEACHER'],
          bullets: [
            'Separates the teacher-owned assessment and grade workflow from the report-card generation and publication workflow.',
            'Keeps grade entry table-driven and honest about current backend limits by avoiding invented roster or lookup contracts.',
            'Uses confirmation flows for publish actions while leaving final authorization to the backend RBAC checks.',
          ],
          callout:
            'Production-ready learning foundation with assessment creation, bulk grade upsert, assessment publish, report-card generate, publish, and PDF access.',
          metrics: [
            {
              label: 'Service',
              value: 'Learning',
              note: 'Assessments, grades, and report cards stay inside learning-service',
            },
            {
              label: 'Roles',
              value: '3',
              note: 'Teachers own assessments while admin roles operate report cards',
            },
            {
              label: 'Flow',
              value: 'Live',
              note: 'Assessment, grades, publish, report cards, and PDF access are wired',
            },
          ],
        },
        {
          slug: 'finance',
          title: 'Finance',
          summary:
            'Live finance workspace for invoice generation, accounting queue review, invoice-scoped payment capture, and receipt-aware follow-up backed by the finance service.',
          service: 'finance-service',
          roles: ['SCHOOL_ADMIN', 'ACCOUNTING'],
          bullets: [
            'Keeps invoice generation available to SCHOOL_ADMIN and ACCOUNTING while leaving invoice list, detail, and payment capture constrained to the backend accounting policy.',
            'Respects invoice-scoped payment flows, currency rules, and asynchronous receipt generation without blocking UI completion on receipt media creation.',
            'Uses the shared API client, tenant context, and typed money formatting helpers instead of hardcoded service URLs or component-level HTTP calls.',
          ],
          callout:
            'Production-ready finance foundation for invoice issuance, collection follow-up, and receipt-aware accounting operations.',
          metrics: [
            {
              label: 'Service',
              value: 'Finance',
              note: 'Invoices and receipts remain on the dedicated service',
            },
            {
              label: 'Roles',
              value: '2',
              note: 'Generation is shared with school admin while accounting owns collections',
            },
            {
              label: 'Flow',
              value: 'Live',
              note: 'Generate, list, detail, payments, and record-payment actions are wired',
            },
          ],
        },
      ],
    },
    {
      title: 'Communication & audit',
      summary:
        'School announcements, notifications, and audit review kept inside their documented backend domains.',
      features: [
        {
          slug: 'communication',
          title: 'Communication',
          summary:
            'Live communication workspace for notification review, read-state handling, and teacher-admin conversation follow-up backed by the communication service.',
          service: 'comm-service',
          roles: ['SCHOOL_ADMIN', 'DIRECTION', 'TEACHER', 'ACCOUNTING'],
          bullets: [
            'Separates tenant notifications from parent-teacher conversations so school users can review alert traffic without mixing it into the message workspace.',
            'Keeps mark-read actions honest to the backend recipient rules, while teacher-only compose actions stay constrained to teacher-participant conversations.',
            'Uses paginated notification, conversation, and message flows from the communication service instead of local unread counters or mock chat stores.',
          ],
          callout:
            'Production-ready school communication foundation with paginated notifications, read-state actions, and a desktop split-view conversation workspace.',
          metrics: [
            {
              label: 'Service',
              value: 'Comm',
              note: 'Announcements and notifications live on the comm-service',
            },
            {
              label: 'Roles',
              value: '4',
              note: 'All school roles can review notifications while teacher/admin messaging stays scoped',
            },
            {
              label: 'Flow',
              value: 'Live',
              note: 'Notifications and conversations are wired to the existing comm endpoints',
            },
          ],
        },
        {
          slug: 'audit',
          title: 'Audit review',
          summary:
            'Live tenant-scoped audit workspace for advanced search, readable state diffs, and correlation timeline review backed by the audit service.',
          service: 'audit-service',
          roles: ['SCHOOL_ADMIN', 'DIRECTION'],
          bullets: [
            'Defaults to tenant-scoped audit behavior so school leaders can search sensitive actions without exposing cross-tenant filters.',
            'Maps advanced search filters directly to the existing audit-service query params, including actor, action, entity, correlation, and date windows.',
            'Provides a readable detail drawer and correlation timeline pivot without treating audit as a developer-only debug page.',
          ],
          callout:
            'Production-ready school audit review surface with pagination, safe JSON rendering, and correlation-driven investigation.',
          metrics: [
            {
              label: 'Service',
              value: 'Audit',
              note: 'School-facing audit queries map to audit-service',
            },
            {
              label: 'Roles',
              value: '2',
              note: 'Restricted to school admin and direction',
            },
            {
              label: 'Trace',
              value: 'Live',
              note: 'Search, detail, and correlation timeline are wired to audit-service',
            },
          ],
        },
      ],
    },
  ],
} satisfies FrontendDefinition;
