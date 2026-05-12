# API Style Guide

Ce document définit les conventions d'API communes à tous les services School SaaS.
Il s'applique aux endpoints exposés au travers du Gateway et aux réponses retournées aux clients web ou mobile.
Les conventions ci-dessous sont figées pour la V1 sauf ADR explicite.

## 1. Routing

Format canonique:

```text
/api/{service-name}/v1/{resource}
```

Exemples:

- `/api/tenant/v1/tenants`
- `/api/people/v1/profiles`
- `/api/sis/v1/admissions`
- `/api/learning/v1/assessments`
- `/api/finance/v1/invoices`
- `/api/comm/v1/notifications`
- `/api/audit/v1/logs`

Règles:

1. Le nom de service visible dans l'URL est stable et lisible.
2. La V1 utilise la version dans l'URL, jamais un header de version.
3. Les ressources sont nommées au pluriel quand cela apporte de la clarté.
4. Les sous-actions restent limitées et explicites, par exemple `/publish` ou `/bulk-mark`.

## 2. Headers obligatoires

Chaque requête métier entrante doit contenir:

```text
X-Tenant-Id: <ulid>
X-Correlation-Id: <ulid>
```

Règles:

1. Le Gateway injecte ou propage ces headers.
2. Chaque service revalide `X-Tenant-Id`.
3. `X-Correlation-Id` est renvoyé dans la réponse pour faciliter le support.
4. Une requête sans `X-Tenant-Id` valide est rejetée.

## 3. Format d'erreur standard

Réponse JSON commune:

```json
{
  "code": "NOT_FOUND",
  "message": "Resource not found",
  "validationErrors": [],
  "correlationId": "01ARZ3NDEKTSV4RRFFQ69G5FAV",
  "timestamp": "2026-03-22T12:34:56Z"
}
```

Règles:

1. `code` est stable et exploitable côté client.
2. `message` est lisible par un humain.
3. `validationErrors` contient les détails champ par champ pour les `400`.
4. `correlationId` est toujours présent.
5. `timestamp` est en UTC ISO-8601.

## 4. Pagination obligatoire sur les listes métier

Paramètres de requête:

```text
page=0
size=20
sort=createdAt,desc
```

Contraintes:

- `page` est 0-based.
- `size` par défaut = `20`.
- `size` max = `100`.
- `sort` suit la forme `champ,direction`.

Format de réponse:

```json
{
  "content": [],
  "page": 0,
  "size": 20,
  "totalElements": 150,
  "totalPages": 8
}
```

Règles:

1. Toutes les listes métier paginent.
2. Les exports massifs utilisent un endpoint dédié et non un `size` illimité.
3. Le tri par défaut doit être documenté par ressource.

## 5. IDs

Les identifiants d'API sont des ULID uniquement.

Règles:

1. Format attendu: 26 caractères, Crockford base32.
2. Les IDs sont générés côté serveur.
3. Aucun `Long` auto-increment n'est exposé en API.
4. Les relations entre ressources utilisent également des ULID.

Exemples d'IDs valides:

- `01ARZ3NDEKTSV4RRFFQ69G5FAV`
- `01JQ9V8QG5M3F0C7K2W4Y6N8TP`

## 6. Versionning

Conventions:

1. La V1 est codée dans l'URL: `/v1/`.
2. Aucun header `Accept-Version` n'est utilisé en V1.
3. Une rupture de contrat majeure implique une nouvelle URL versionnée.
4. Les champs optionnels peuvent évoluer sans casser le contrat si leur absence est tolérée.

## 7. Codes HTTP

| Code | Usage |
| --- | --- |
| `200 OK` | GET réussi, PUT retournant la ressource |
| `201 Created` | POST créant une ressource, avec header `Location` |
| `204 No Content` | DELETE, PATCH sans corps |
| `400 Bad Request` | Validation ou format de requête invalide |
| `401 Unauthorized` | JWT absent, invalide ou expiré |
| `403 Forbidden` | Rôle insuffisant ou cross-tenant |
| `404 Not Found` | Ressource inexistante ou masquée |
| `409 Conflict` | Conflit métier ou unicité violée |
| `429 Too Many Requests` | Rate limit Gateway |

## 8. Ressources et verbes

Bonnes pratiques:

1. `POST` crée une ressource ou déclenche une action métier explicite.
2. `PUT` remplace ou met à jour complètement une ressource si le contrat le justifie.
3. `PATCH` modifie partiellement une ressource ou son statut.
4. `DELETE` reste rare et doit être justifié par le domaine.

Exemples:

- `POST /api/sis/v1/admissions`
- `PATCH /api/sis/v1/admissions/{id}/status`
- `POST /api/learning/v1/grades/{id}/publish`

## 9. Dates, montants et formats

1. Toutes les dates/horaires exposées sont en ISO-8601 UTC.
2. Les montants financiers utilisent un couple valeur + devise, jamais des flottants non contrôlés.
3. Les enums exposées sont en majuscules stables.
4. Les booléens suivent les conventions JSON natives.

## 10. Sécurité et multi-tenant

1. Les contrôles d'accès sont faits côté serveur.
2. Le client ne choisit jamais seul son périmètre tenant.
3. Un parent n'accède qu'aux données de ses propres enfants.
4. Un étudiant n'accède qu'à ses propres données.
5. Un enseignant n'agit que sur ses affectations.

## 11. Contrat de création

Pour un `POST` créant une ressource:

1. Réponse attendue: `201 Created`.
2. Header obligatoire: `Location`.
3. Corps retourné: soit la ressource créée, soit une représentation minimale cohérente.
4. Toute création sensible doit générer un audit.

## 12. Contrat de validation

Exemple de validation:

```json
{
  "code": "VALIDATION_ERROR",
  "message": "Validation failed",
  "validationErrors": [
    { "field": "email", "message": "must be a well-formed email address" },
    { "field": "classId", "message": "must not be blank" }
  ],
  "correlationId": "01ARZ3NDEKTSV4RRFFQ69G5FAV",
  "timestamp": "2026-03-22T12:34:56Z"
}
```

Cette structure est obligatoire pour tous les services afin de simplifier le traitement côté front et support.
