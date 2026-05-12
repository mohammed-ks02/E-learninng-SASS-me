import { FrontendDefinition } from '@frontend/shared-models';

export const OPERATOR_WEB_DEFINITION = {
  id: 'operator',
  logicalName: 'operator-web',
  title: 'Operator Backoffice',
  summary:
    'Command surface for cross-tenant provisioning, lifecycle supervision, support coordination, observability, and audit review.',
  audience: 'SUPER_ADMIN and operator support',
  authRealm: 'Keycloak realm: school-saas',
  gateway: 'Gateway: localhost:8090',
  workspaceNote:
    'Operator routes stay separate from school routes so cross-tenant controls remain explicit and auditable.',
  theme: {
    accent: '#1d4ed8',
    accentSoft: '#dbeafe',
    accentStrong: '#1e3a8a',
    highlight: '#fb7185',
    surface: '#f8fafc',
    ink: '#0f172a',
  },
  metrics: [
        {
          label: 'Routes',
          value: '6',
          note: 'Overview plus five operator-only routes stay isolated from school-web',
        },
    {
      label: 'Primary role',
      value: '1',
      note: 'SUPER_ADMIN remains the main audience for V1',
    },
    {
      label: 'Visibility',
      value: 'Multi-tenant',
      note: 'Operator controls span tenant provisioning and supervision',
    },
  ],
  sections: [
    {
      title: 'Workspace',
      summary:
        'Operator landing route with shell-level context for tenant supervision.',
      features: [
        {
          slug: 'overview',
          title: 'Overview',
          summary:
            'Starting point for operator-facing navigation, health context, and audit-aware cross-tenant supervision.',
          service: 'gateway',
          roles: ['SUPER_ADMIN'],
          bullets: [
            'Keeps operator navigation isolated from the school-facing route map.',
            'Provides the landing zone for future provisioning and support widgets.',
            'Maintains a clean shell without inventing unsupported backend contracts.',
          ],
          callout:
            'Shell-first landing route for future platform health, alerts, and operator shortcuts.',
          metrics: [
            {
              label: 'Audience',
              value: '1',
              note: 'Operator controls are centered on the SUPER_ADMIN role',
            },
            {
              label: 'Scope',
              value: 'Global',
              note: 'Cross-tenant visibility belongs only to the operator app',
            },
            {
              label: 'State',
              value: '4 live',
              note: 'Overview, tenant provisioning, lifecycle, and audit are wired',
            },
          ],
        },
      ],
    },
    {
      title: 'Tenant command',
      summary:
        'Provisioning and tenant lifecycle controls tied to the existing tenant service.',
      features: [
        {
          slug: 'tenants',
          title: 'Tenant provisioning',
          summary:
            'Live operator workspace for tenant creation, direct tenant detail lookup, and audit-aware provisioning follow-up handled by the tenant service.',
          service: 'tenant-service',
          roles: ['SUPER_ADMIN'],
          bullets: [
            'Maps directly to the real super-admin flow where a tenant is created before any tenant-scoped school operations begin.',
            'Keeps tenant provisioning inside operator-web instead of leaking school setup into the tenant-facing backoffice.',
            'Provides a clean path from create into detail and audit without inventing unsupported list endpoints.',
          ],
          callout:
            'Production-ready operator provisioning route with typed create form, direct detail lookup, and audit pivots.',
          metrics: [
            {
              label: 'Service',
              value: 'Tenant',
              note: 'Provisioning stays with the tenant-service',
            },
            {
              label: 'Roles',
              value: '1',
              note: 'Only the super admin owns this route in V1',
            },
            {
              label: 'Flow',
              value: 'Create + detail',
              note: 'Provisioning moves directly into operator detail review',
            },
          ],
        },
        {
          slug: 'lifecycle',
          title: 'Tenant lifecycle',
          summary:
            'Live lifecycle command route for activation, suspension, archival, and audit-aware governance across tenants.',
          service: 'tenant-service',
          roles: ['SUPER_ADMIN'],
          bullets: [
            'Matches the architecture note that operator teams control activation and suspension from a dedicated cross-tenant route.',
            'Reuses the tenant workspace component with a lifecycle-first default instead of copying school admin patterns.',
            'Keeps each state transition visible, operator-owned, and ready for audit follow-up.',
          ],
          callout:
            'Production-ready lifecycle workspace for direct tenant lookup and controlled status transitions.',
          metrics: [
            {
              label: 'Service',
              value: 'Tenant',
              note: 'Lifecycle control remains in the tenant domain',
            },
            {
              label: 'Roles',
              value: '1',
              note: 'Operator-only governance action',
            },
            {
              label: 'Focus',
              value: 'State',
              note: 'ACTIVE, SUSPENDED, and ARCHIVED actions are wired here now',
            },
          ],
        },
      ],
    },
    {
      title: 'Supervision',
      summary:
        'Support, observability, and audit routes for operator-wide oversight.',
      features: [
        {
          slug: 'support',
          title: 'Support desk',
          summary:
            'Reserved for support triage, tenant context lookup, and correlation-id driven troubleshooting.',
          service: 'gateway / audit-service',
          roles: ['SUPER_ADMIN'],
          bullets: [
            'Reflects the documented operator support use case without inventing a separate support backend.',
            'Prepares a safe place for future cross-service casework and lookup tools.',
            'Keeps troubleshooting anchored to the existing gateway and audit context.',
          ],
          callout:
            'Placeholder for operator support tooling and guided incident triage.',
          metrics: [
            {
              label: 'Service',
              value: 'Support',
              note: 'Composed from gateway context and audit lookup',
            },
            {
              label: 'Roles',
              value: '1',
              note: 'Handled by operator support under super-admin control',
            },
            {
              label: 'Tooling',
              value: 'Lookup',
              note: 'Correlation-id troubleshooting will anchor this area',
            },
          ],
        },
        {
          slug: 'observability',
          title: 'Observability',
          summary:
            'Reserved for platform health, correlated traces, and service-state monitoring across the stack.',
          service: 'gateway / platform logs',
          roles: ['SUPER_ADMIN'],
          bullets: [
            'Matches the architecture emphasis on JSON logs and correlation-id visibility.',
            'Keeps platform oversight separate from the transactional school workflows.',
            'Avoids baking in dashboards that conflict with the real operational tooling.',
          ],
          callout:
            'Placeholder for health summaries, trace pivots, and operational visibility.',
          metrics: [
            {
              label: 'Surface',
              value: 'Health',
              note: 'Gateway and service status belong in this route later',
            },
            {
              label: 'Roles',
              value: '1',
              note: 'Platform-level visibility remains operator-only',
            },
            {
              label: 'Signals',
              value: 'Logs',
              note: 'Correlation-id and health indicators are the expected core',
            },
          ],
        },
        {
          slug: 'audit',
          title: 'Cross-tenant audit',
          summary:
            'Live operator-wide audit workspace for explicit tenant filtering, detailed record review, and correlation timeline investigation across sensitive platform actions.',
          service: 'audit-service',
          roles: ['SUPER_ADMIN'],
          bullets: [
            'Exposes an explicit tenant filter for global operators while still allowing all-tenant search when the backend scope permits it.',
            'Keeps school-level audit review distinct from operator-wide investigation and support workflows.',
            'Provides readable detail drawers and correlation timelines without relying on raw unreadable JSON dumps.',
          ],
          callout:
            'Production-ready operator audit review surface with paginated search, safe JSON payload rendering, and correlation pivots.',
          metrics: [
            {
              label: 'Service',
              value: 'Audit',
              note: 'Audit service remains the source of truth',
            },
            {
              label: 'Roles',
              value: '1',
              note: 'Operator-wide audit visibility is restricted',
            },
            {
              label: 'Trace',
              value: 'Live',
              note: 'Search, detail, and correlation timeline are wired for operators',
            },
          ],
        },
      ],
    },
  ],
} satisfies FrontendDefinition;
