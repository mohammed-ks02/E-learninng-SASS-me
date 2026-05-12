# RBAC Matrix School SaaS

Cette matrice décrit les droits d'accès fonctionnels de la V1.
Les autorisations réelles sont toujours calculées côté serveur à partir du JWT, du `tenant_id`, des rôles et des relations métier.
Les cellules ci-dessous expriment l'intention produit, pas un bypass côté client.

## 1. Légende

- `ALLOW`: accès autorisé sur tout le périmètre permis par le tenant.
- `DENY`: accès interdit.
- `SELF`: accès uniquement à ses propres données.
- `OWN-CHILDREN`: accès limité aux enfants liés via `people-service`.
- `OWN-CLASSES`: accès limité aux classes/matières de l'enseignant authentifié.

## 2. Matrice d'accès

| Endpoint | SUPER_ADMIN | SCHOOL_ADMIN | DIRECTION | TEACHER | ACCOUNTING | PARENT | STUDENT |
| --- | --- | --- | --- | --- | --- | --- | --- |
| POST /api/tenant/v1/tenants | ALLOW | DENY | DENY | DENY | DENY | DENY | DENY |
| GET /api/tenant/v1/tenants/{id}/settings | ALLOW | ALLOW | ALLOW | DENY | DENY | DENY | DENY |
| PUT /api/tenant/v1/tenants/{id}/structure | ALLOW | ALLOW | ALLOW | DENY | DENY | DENY | DENY |
| POST /api/people/v1/profiles | ALLOW | ALLOW | ALLOW | DENY | DENY | DENY | DENY |
| PUT /api/people/v1/profiles/{id} | ALLOW | ALLOW | ALLOW | SELF | DENY | SELF | SELF |
| POST /api/people/v1/teacher-assignments | ALLOW | ALLOW | ALLOW | DENY | DENY | DENY | DENY |
| POST /api/people/v1/parent-child-links | ALLOW | ALLOW | ALLOW | DENY | DENY | DENY | DENY |
| POST /api/sis/v1/admissions | DENY | DENY | DENY | DENY | DENY | ALLOW | DENY |
| GET /api/sis/v1/admissions/{id} | ALLOW | ALLOW | ALLOW | DENY | DENY | SELF | DENY |
| PATCH /api/sis/v1/admissions/{id}/status | ALLOW | ALLOW | ALLOW | DENY | DENY | DENY | DENY |
| POST /api/sis/v1/attendance-sessions | ALLOW | ALLOW | ALLOW | OWN-CLASSES | DENY | DENY | DENY |
| POST /api/sis/v1/attendance-sessions/{id}/bulk-mark | ALLOW | ALLOW | ALLOW | OWN-CLASSES | DENY | DENY | DENY |
| GET /api/sis/v1/students/{id}/attendance | ALLOW | ALLOW | ALLOW | OWN-CLASSES | DENY | OWN-CHILDREN | SELF |
| POST /api/learning/v1/assessments | ALLOW | ALLOW | ALLOW | OWN-CLASSES | DENY | DENY | DENY |
| PUT /api/learning/v1/grades/{id} | ALLOW | ALLOW | ALLOW | OWN-CLASSES | DENY | DENY | DENY |
| POST /api/learning/v1/grades/{id}/publish | ALLOW | ALLOW | ALLOW | OWN-CLASSES | DENY | DENY | DENY |
| GET /api/learning/v1/report-cards/{studentId} | ALLOW | ALLOW | ALLOW | OWN-CLASSES | DENY | OWN-CHILDREN | SELF |
| GET /api/finance/v1/invoices | ALLOW | ALLOW | ALLOW | DENY | ALLOW | OWN-CHILDREN | DENY |
| GET /api/finance/v1/invoices/{id} | ALLOW | ALLOW | ALLOW | DENY | ALLOW | OWN-CHILDREN | DENY |
| POST /api/finance/v1/payments | ALLOW | DENY | DENY | DENY | ALLOW | DENY | DENY |
| GET /api/comm/v1/notifications | ALLOW | ALLOW | ALLOW | SELF | SELF | SELF | SELF |
| POST /api/comm/v1/announcements | ALLOW | ALLOW | ALLOW | ALLOW | DENY | DENY | DENY |
| GET /api/audit/v1/logs | ALLOW | ALLOW | ALLOW | DENY | DENY | DENY | DENY |
| GET /api/audit/v1/logs/{id} | ALLOW | ALLOW | ALLOW | DENY | DENY | DENY | DENY |

## 3. Règles spécifiques parent et student

### Parent

1. Un parent ne peut accéder qu'aux élèves reliés à son profil par `people-service`.
2. La contrainte s'applique aux admissions, notifications, factures, bulletins et suivi de présence.
3. Le client mobile ne décide jamais seul si un élève est visible; l'API filtre serveur-side.

### Student

1. Un élève n'accède qu'à ses propres données.
2. Il ne peut pas lister ou consulter les données d'un autre élève du même tenant.
3. Toute tentative de contournement doit être rejetée en `403` ou `404`.

## 4. Règles spécifiques teacher

1. Un enseignant agit uniquement sur ses classes et matières affectées.
2. Il peut créer une session de présence uniquement pour ses propres affectations.
3. Il peut saisir ou publier des notes uniquement dans son périmètre pédagogique.
4. Il ne voit pas l'audit transverse ni la finance globale.

## 5. Règles spécifiques accounting

1. `ACCOUNTING` peut consulter l'ensemble des factures du tenant.
2. `ACCOUNTING` peut enregistrer les paiements et générer des reçus.
3. `ACCOUNTING` n'a pas accès aux admissions, à la structure académique ni aux notes.

## 6. Principes de sécurité

- Tous les contrôles sont **SERVEUR-SIDE uniquement**.
- Le Gateway transmet le contexte mais n'est pas la seule barrière d'accès.
- Les services revalident `X-Tenant-Id`, le rôle et la cohérence des relations métier.
- Une relation parent-enfant est obligatoire avant tout accès `OWN-CHILDREN`.
- Les services peuvent retourner `404` au lieu de `403` pour éviter la fuite d'existence d'une ressource.

## 7. Notes d'implémentation

- Les rôles Keycloak peuvent être combinés avec des permissions métier internes.
- `SUPER_ADMIN` reste multi-tenant mais doit être explicitement journalisé pour chaque action.
- Les endpoints d'audit sont volontairement fermés à `PARENT` et `STUDENT`.
- Les opérations médicales ou sensibles suivent en plus les règles d'audit du document `AUDIT_ACTIONS.md`.
