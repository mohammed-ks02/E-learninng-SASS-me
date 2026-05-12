# Architecture School SaaS

Ce document décrit l'architecture cible V1 de la plateforme.
Il sert de référence produit et technique pour les échanges entre backend, frontend, sécurité et exploitation.
La V1 est multi-tenant stricte: chaque requête métier est scindée par `tenant_id`, chaque action sensible est auditée et chaque flux est corrélé par `correlation_id`.

## 1. Vue d'ensemble plateforme

### Schéma global

```mermaid
flowchart LR
    C[Client Web ou Mobile] --> G[API Gateway\nSpring Cloud Gateway :8090]
    G --> KC[Keycloak\nOIDC + RBAC]
    G --> TS[Tenant Service :8081]
    G --> FS[Finance Service :8082]
    G --> PS[People Service :8083]
    G --> SS[SIS Service :8084]
    G --> LS[Learning Service :8085]
    G --> CS[Comm Service :8086]
    G --> AS[Audit Service :8087]

    TS --> TDB[(tenant_db)]
    FS --> FDB[(finance_db)]
    PS --> PDB[(people_db)]
    SS --> SDB[(sis_db)]
    LS --> LDB[(learning_db)]
    CS --> CDB[(comm_db)]
    AS --> ADB[(audit_db)]

    TS -. async .-> K[(Kafka)]
    FS -. async .-> K
    PS -. async .-> K
    SS -. async .-> K
    LS -. async .-> K
    CS -. async .-> K
    AS -. async .-> K

    CS --> O[(MinIO / S3)]
    SS --> O
    LS --> O

    G --> OBS[Observabilité\nlogs JSON + correlation-id]
    TS --> OBS
    FS --> OBS
    PS --> OBS
    SS --> OBS
    LS --> OBS
    CS --> OBS
    AS --> OBS
```

### Composants structurants

| Composant | Rôle dans la plateforme |
| --- | --- |
| Keycloak | Authentification OIDC/OAuth2, émission des JWT, rôles globaux et rôles tenant-scopés |
| API Gateway | Point d'entrée unique, validation des tokens, routage, rate limiting, propagation des headers `X-Tenant-Id` et `X-Correlation-Id` |
| Kafka | Bus d'événements asynchrones pour synchronisation inter-services et workflows découplés |
| PostgreSQL | Une base dédiée par service métier pour garantir l'autonomie du modèle de données |
| MinIO / S3 | Stockage objet pour pièces jointes, justificatifs d'admission, médias et documents générés |
| Observabilité | Logs JSON corrélés, traces applicatives, métriques de santé et recherche par `correlation_id` |

### Principes d'architecture

1. Chaque service possède sa base et ne lit jamais directement la base d'un autre service.
2. Les échanges synchrones passent par le Gateway, les échanges asynchrones par Kafka.
3. Le multi-tenant est imposé côté serveur, jamais côté client.
4. Les IDs exposés en API sont des ULID 26 caractères.
5. Les fichiers binaires sont stockés hors base relationnelle, via MinIO/S3.

## 2. Microservices métier, mission, ports et bases

| Composant | Mission principale | Port local | Base de données |
| --- | --- | --- | --- |
| gateway | Entrée unique, sécurité, routage, limites de trafic, headers de contexte | 8090 | Aucune |
| tenant-service | Provisioning du tenant, paramètres d'école, structure académique globale | 8081 | `tenant_db` |
| finance-service | Facturation, paiements, états de compte, reçus | 8082 | `finance_db` |
| people-service | Profils, rôles métier, liens parent-enfant, affectations enseignants | 8083 | `people_db` |
| sis-service | Admissions, dossiers élèves, inscriptions, présence, alertes d'absence | 8084 | `sis_db` |
| learning-service | Évaluations, notes, bulletins, progression pédagogique | 8085 | `learning_db` |
| comm-service | Notifications, annonces, distribution de contenu vers parents/élèves | 8086 | `comm_db` |
| audit-service | Centralisation et consultation des traces d'audit métier et sécurité | 8087 | `audit_db` |

### Répartition fonctionnelle

- `tenant-service` porte les paramètres structurants du tenant.
- `people-service` gère les identités métier, hors authentification.
- `sis-service` concentre les opérations scolaires transactionnelles du quotidien.
- `learning-service` gère l'évaluation et les rendus académiques.
- `finance-service` couvre le cycle de facturation et d'encaissement.
- `comm-service` diffuse les informations vers les utilisateurs finaux.
- `audit-service` conserve les preuves d'action et permet la recherche par `correlation_id`.

## 3. Frontends

### Angular Backoffice École

Nom logique: `school-web`

- Utilisateurs cibles: `SCHOOL_ADMIN`, `DIRECTION`, `TEACHER`, `ACCOUNTING`
- Cas d'usage: gestion structure, admissions, présence, notes, factures, notifications
- Accès: navigateur desktop prioritaire, responsive tablette

### Angular Backoffice Opérateur

Nom logique: `operator-web`

- Utilisateurs cibles: `SUPER_ADMIN`, support opérateur, équipes de supervision
- Cas d'usage: création tenant, activation/désactivation tenant, support, observabilité, audit transverse
- Accès: réseau interne ou accès admin renforcé

### Flutter App Mobile

- Modes applicatifs: `student` et `parent`
- La vue active dépend du rôle présent dans le JWT et des relations métier récupérées côté serveur
- Cas d'usage parent: admission, consultation notifications, factures, présence, bulletins
- Cas d'usage student: emploi du temps, devoirs, notes, notifications, état scolaire

## 4. Décision V1 figée

### DÉCISION PRODUIT V1: software-only

**DÉCISION PRODUIT V1: software-only. Aucun IoT, aucun badge RFID, aucun QR code hardware, aucune caméra, aucun capteur physique. La présence est marquée manuellement par l'enseignant.**

Conséquences immédiates:

1. Aucun flux de présence n'attend d'événement matériel externe.
2. Aucune intégration V1 ne dépend d'un équipement en salle.
3. Toute logique de présence part d'une action humaine authentifiée côté application.
4. Les futures intégrations hardware, si elles existent un jour, seront hors périmètre V1 et derrière un ADR dédié.

## 5. Flux MVP de démo

### Séquence fonctionnelle complète

1. `SUPER_ADMIN` crée un tenant via `tenant-service`.
2. Le tenant reçoit ses paramètres initiaux, son statut et son identifiant ULID.
3. `SCHOOL_ADMIN` configure l'année scolaire, les niveaux, les classes et les matières.
4. `ADMIN` crée les profils personnes et affecte les rôles métier via `people-service`.
5. `ADMIN` crée le lien parent-enfant et l'affectation enseignant-classe-matière.
6. Le parent soumet une admission avec documents justificatifs stockés dans MinIO/S3.
7. `SCHOOL_ADMIN` ou `DIRECTION` valide l'admission.
8. `sis-service` crée l'élève actif et publie l'événement de création.
9. L'enseignant crée une session de présence.
10. L'enseignant effectue le marquage de présence en masse.
11. Le moteur SIS détecte un seuil d'absence et publie `AttendanceAlertTriggered`.
12. `comm-service` produit une notification visible côté parent.
13. `audit-service` ou le stockage d'audit conserve chaque action sensible avec `correlation_id`.
14. Le support ou la direction peut rejouer la chaîne de bout en bout via recherche de `correlation_id`.

### Vue séquentielle simplifiée

```text
SUPER_ADMIN -> tenant-service -> tenant_db
SCHOOL_ADMIN -> tenant-service -> tenant_db
ADMIN -> people-service -> people_db
PARENT -> sis-service -> sis_db + MinIO/S3
SCHOOL_ADMIN -> sis-service -> sis_db -> Kafka(StudentCreated)
TEACHER -> sis-service -> sis_db -> Kafka(AttendanceMarked / AttendanceAlertTriggered)
comm-service -> Kafka -> comm_db -> notification parent
audit-service -> audit_db <- traces corrélées de toutes les actions sensibles
```

## 6. Contraintes transverses

- Multi-tenant strict: aucune donnée cross-tenant n'est accessible.
- Tous les services journalisent en JSON avec `correlation_id`.
- Les opérations sensibles doivent être auditées avec `before` et `after`.
- Les lectures/écritures métier restent isolées par base dédiée.
- Les événements Kafka ne remplacent pas les transactions locales; ils complètent la propagation asynchrone.
