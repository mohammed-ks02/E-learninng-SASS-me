# Event Catalog School SaaS

Ce document référence les topics Kafka et les événements métier de la plateforme.
Tous les événements utilisent un contrat commun et suivent les règles d'outbox et d'idempotence de la V1.
Les noms ci-dessous sont des contrats de domaine, indépendants de l'implémentation technique du producteur.

## 1. Contrat commun de tous les événements

Champs obligatoires présents sur chaque message:

| Champ | Type | Description |
| --- | --- | --- |
| `tenant_id` | ULID string | Tenant propriétaire de l'événement |
| `event_id` | ULID string | Identifiant unique de l'événement, stable pour l'idempotence |
| `actor_id` | ULID string ou identifiant utilisateur | Utilisateur ou système ayant déclenché l'action |
| `correlation_id` | ULID string | Identifiant de corrélation partagé sur tout le flux |
| `occurred_at` | ISO-8601 | Date/heure métier d'occurrence |
| `schemaVersion` | string | Version du schéma, exemple `1.0` |
| `eventType` | string | Nom métier de l'événement |

### Règles globales

1. `event_id` est unique globalement et n'est jamais réutilisé.
2. `tenant_id` est obligatoire même pour les événements internes.
3. `occurred_at` est exprimé en UTC ISO-8601.
4. Aucune lecture seule de type GET ne publie d'événement.
5. Les événements décrivent un fait métier déjà commité, jamais une intention non validée.

## 2. Vue d'ensemble des topics

| Topic | Producteurs principaux | Domaine |
| --- | --- | --- |
| `tenant-events` | `tenant-service` | Cycle de vie tenant et structure académique |
| `people-events` | `people-service` | Profils, liens familiaux, affectations enseignants |
| `sis-events` | `sis-service` | Admissions, élèves, présence, alertes scolaires |
| `learning-events` | `learning-service` | Évaluations, notes, bulletins |
| `finance-events` | `finance-service` | Factures, paiements, impayés |
| `audit-events` | `audit-service` optionnel | Traçabilité transverse ou republishing d'audit |

## 3. Catalogue par topic

### Topic `tenant-events`

Tous les messages de ce topic portent les champs communs ci-dessus.

| Event | Producteur | Consommateurs | Champs spécifiques |
| --- | --- | --- | --- |
| `TenantCreated` | `tenant-service` | `people-service`, `sis-service`, `learning-service`, `finance-service`, `comm-service`, `audit-service` | `tenant_name`, `status`, `default_locale`, `timezone`, `owner_admin_id` |
| `TenantStatusChanged` | `tenant-service` | `gateway`, tous services métier, `audit-service` | `tenant_status_before`, `tenant_status_after`, `reason`, `effective_from` |
| `AcademicStructureUpdated` | `tenant-service` | `people-service`, `sis-service`, `learning-service`, `comm-service`, `audit-service` | `academic_year_id`, `levels`, `classes`, `subjects`, `change_summary` |

### Topic `people-events`

Tous les messages de ce topic portent les champs communs ci-dessus.

| Event | Producteur | Consommateurs | Champs spécifiques |
| --- | --- | --- | --- |
| `ProfileCreated` | `people-service` | `sis-service`, `learning-service`, `finance-service`, `comm-service`, `audit-service` | `profile_id`, `profile_type`, `first_name`, `last_name`, `contact_summary`, `status` |
| `ProfileUpdated` | `people-service` | `sis-service`, `learning-service`, `finance-service`, `comm-service`, `audit-service` | `profile_id`, `profile_type`, `changed_fields`, `status` |
| `TeacherAssigned` | `people-service` | `sis-service`, `learning-service`, `comm-service`, `audit-service` | `teacher_id`, `class_id`, `subject_id`, `academic_year_id`, `assignment_status` |
| `ParentLinkedToStudent` | `people-service` | `sis-service`, `finance-service`, `comm-service`, `audit-service` | `parent_id`, `student_id`, `relationship_type`, `is_primary_contact` |

### Topic `sis-events`

Tous les messages de ce topic portent les champs communs ci-dessus.

| Event | Producteur | Consommateurs | Champs spécifiques |
| --- | --- | --- | --- |
| `AdmissionSubmitted` | `sis-service` | `people-service`, `comm-service`, `audit-service` | `admission_id`, `candidate_profile_id`, `submitted_documents`, `grade_target`, `submitted_by_parent_id` |
| `AdmissionStatusChanged` | `sis-service` | `people-service`, `finance-service`, `comm-service`, `audit-service` | `admission_id`, `status_before`, `status_after`, `decision_reason`, `reviewed_by` |
| `StudentCreated` | `sis-service` | `people-service`, `learning-service`, `finance-service`, `comm-service`, `audit-service` | `student_id`, `admission_id`, `class_id`, `academic_year_id`, `student_status` |
| `AttendanceSessionCreated` | `sis-service` | `comm-service`, `audit-service` | `attendance_session_id`, `class_id`, `subject_id`, `session_date`, `teacher_id` |
| `AttendanceMarked` | `sis-service` | `comm-service`, `learning-service`, `audit-service` | `attendance_session_id`, `present_count`, `absent_count`, `late_count`, `marked_by` |
| `AttendanceAlertTriggered` | `sis-service` | `comm-service`, `audit-service` | `student_id`, `alert_level`, `absence_count`, `window_start`, `window_end` |

### Topic `learning-events`

Tous les messages de ce topic portent les champs communs ci-dessus.

| Event | Producteur | Consommateurs | Champs spécifiques |
| --- | --- | --- | --- |
| `AssessmentCreated` | `learning-service` | `comm-service`, `audit-service` | `assessment_id`, `class_id`, `subject_id`, `term_id`, `assessment_type`, `max_score` |
| `GradeAssigned` | `learning-service` | `comm-service`, `audit-service` | `assessment_id`, `student_id`, `grade_id`, `score`, `graded_by` |
| `GradePublished` | `learning-service` | `comm-service`, `audit-service` | `assessment_id`, `student_id`, `grade_id`, `published_at`, `published_by` |
| `ReportCardGenerated` | `learning-service` | `comm-service`, `finance-service`, `audit-service` | `report_card_id`, `student_id`, `term_id`, `file_key`, `generated_by` |

### Topic `finance-events`

Tous les messages de ce topic portent les champs communs ci-dessus.

| Event | Producteur | Consommateurs | Champs spécifiques |
| --- | --- | --- | --- |
| `InvoiceIssued` | `finance-service` | `comm-service`, `audit-service` | `invoice_id`, `student_id`, `amount`, `currency`, `due_date`, `invoice_number` |
| `PaymentReceived` | `finance-service` | `comm-service`, `audit-service` | `payment_id`, `invoice_id`, `amount`, `currency`, `received_at`, `payment_method` |
| `PaymentOverdue` | `finance-service` | `comm-service`, `audit-service` | `invoice_id`, `student_id`, `amount_due`, `currency`, `days_overdue` |

### Topic `audit-events`

L'usage de ce topic est optionnel en V1.
Il peut être activé si `audit-service` consomme des événements d'audit dédiés ou republie les traces consolidées.

| Event | Producteur | Consommateurs | Champs spécifiques |
| --- | --- | --- | --- |
| `AuditRecordCreated` | `audit-service` ou producteur métier | `audit-service`, SIEM, outillage d'observabilité | `audit_id`, `service_name`, `action`, `entity_type`, `entity_id`, `before`, `after` |

## 4. Règles outbox

### Outbox pattern obligatoire

1. Le service écrit sa donnée métier et une ligne `outbox_event` dans la même transaction SQL.
2. L'insertion `outbox_event` contient au minimum `event_id`, `topic`, `event_type`, `payload`, `tenant_id`, `occurred_at`, `status`.
3. Un publisher séparé lit `outbox_event`, publie sur Kafka puis marque la ligne comme publiée.
4. En cas d'échec Kafka, la donnée métier reste valide et l'outbox permet la reprise.
5. Aucune publication directe au milieu d'une transaction métier n'est autorisée.

### Table minimale recommandée `outbox_event`

| Colonne | Usage |
| --- | --- |
| `id` | ULID technique de la ligne outbox |
| `event_id` | ULID métier unique du message |
| `tenant_id` | Partition logique du message |
| `topic` | Topic cible |
| `event_type` | Type métier |
| `payload` | JSON sérialisé |
| `published_at` | Horodatage de publication |
| `status` | `PENDING`, `PUBLISHED`, `FAILED` |

## 5. Règles d'idempotence consommateur

1. Chaque consommateur enregistre `event_id` dans une table `event_processed`.
2. Si `event_id` est déjà présent pour le consumer concerné, le message est ignoré sans erreur.
3. Les handlers doivent être rejouables sans effet secondaire dupliqué.
4. Les notifications, écritures d'audit et mises à jour de projection doivent être conçues comme idempotentes.

### Table minimale recommandée `event_processed`

| Colonne | Usage |
| --- | --- |
| `consumer_name` | Nom logique du consommateur |
| `event_id` | ULID du message déjà traité |
| `processed_at` | Date de traitement |
| `tenant_id` | Portée tenant du traitement |

## 6. Ce qui ne publie pas

- Les GET et lectures seules.
- Les opérations de consultation de référentiel sans effet métier.
- Les appels techniques de santé, diagnostics ou observabilité.
- Les CRUD triviaux n'apportant aucun changement métier significatif.
