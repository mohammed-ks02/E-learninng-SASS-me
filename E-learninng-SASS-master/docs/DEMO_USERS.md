# Demo Users

## Seeded Realm Users

The local generator imports these Keycloak users from `infra/.runtime/keycloak/realm-school-saas.json`. Use the generated `DEMO_USER_PASSWORD` value from `infra/.env`.

| Username | Password | Role | Tenant Claim | Intended Use |
| --- | --- | --- | --- | --- |
| `super@demo.com` | `DEMO_USER_PASSWORD` | `SUPER_ADMIN` | none | safest starting account for the Sprint 1 demo |
| `admin@alpha.com` | `DEMO_USER_PASSWORD` | `SCHOOL_ADMIN` | `tenant_alpha` | alpha-school admin examples |
| `teacher@alpha.com` | `DEMO_USER_PASSWORD` | `TEACHER` | `tenant_alpha` | alpha teacher examples |
| `parent@alpha.com` | `DEMO_USER_PASSWORD` | `PARENT` | `tenant_alpha` | alpha parent examples |
| `admin@beta.com` | `DEMO_USER_PASSWORD` | `SCHOOL_ADMIN` | `tenant_beta` | second-tenant isolation examples |

## Supported Roles

The imported realm defines these roles:

- `SUPER_ADMIN`
- `SCHOOL_ADMIN`
- `DIRECTION`
- `TEACHER`
- `ACCOUNTING`
- `INTERNAL_SERVICE`
- `PARENT`
- `STUDENT`

## Important Limitation

The repo seeds Keycloak identities and role mappings, but it does not fully seed matching application data for all of them.

- `super@demo.com` is immediately usable.
- The tenant-scoped sample users are useful as identity examples, but they assume matching tenant/application records exist.
- The MVP smoke scenario creates its own tenant records and provisions additional tenant-scoped users dynamically.

## Recommended Demo Usage

Use `super@demo.com` to drive the happy path:

1. Create an Alpha tenant and a Beta tenant.
2. Provision tenant-scoped actors for Alpha.
3. Use those Alpha actors for the school admin, teacher, parent, accounting, and student actions in the scenario.
4. Use Beta only to demonstrate cross-tenant isolation.

## Happy Path To Present

Present this sequence through the gateway:

1. Log in as `super@demo.com`.
2. Create the Alpha tenant.
3. Create tenant settings and academic setup for Alpha.
4. Create teacher, parent, and student profiles and link the parent to the student.
5. Submit an admission as the parent and approve it as the school admin.
6. Assign the teacher, create an attendance session, and mark the student absent.
7. Show the generated notification and matching audit entries.
8. Create a fee plan, generate an invoice, and record payment.
9. Show that the parent can see only the expected invoice.
10. Show one forbidden or not-found cross-tenant access using Beta data.
