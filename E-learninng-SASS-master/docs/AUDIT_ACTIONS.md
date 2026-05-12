# Audit Actions Catalog

Ce document recense les actions sensibles devant produire une trace d'audit.
Il complète les règles de sécurité et de multi-tenant de la plateforme.
Chaque entrée d'audit doit être horodatée, corrélée et rattachée à un tenant.

## 1. Contrat minimal d'une trace d'audit

Champs systématiquement présents:

| Champ | Description |
| --- | --- |
| `audit_id` | ULID de la trace |
| `tenant_id` | Tenant concerné |
| `actor_id` | Utilisateur ou système initiateur |
| `action` | Nom métier de l'action |
| `entity_type` | Type d'entité touchée |
| `entity_id` | ULID de l'entité touchée |
| `correlation_id` | Corrélation transverse du flux |
| `occurred_at` | Date ISO-8601 UTC |
| `before` | Snapshot JSON avant changement ou avant accès |
| `after` | Snapshot JSON après changement ou après accès |

### Règles transverses

1. Toute action sensible produit une trace d'audit.
2. Toute consultation de données médicales d'un élève est auditée, même sans modification.
3. Les snapshots `before` et `after` doivent être suffisamment riches pour justifier la décision.
4. Les données d'audit sont en lecture très restreinte.

## 2. Catalogue des actions à auditer

| Service | Action | Déclencheur | Champs `before` obligatoires | Champs `after` obligatoires |
| --- | --- | --- | --- | --- |
| tenant-service | `TENANT_CREATED` | Création d'un nouveau tenant par `SUPER_ADMIN` | `status=null`, `tenant_id=null`, `settings=null` | `tenant_id`, `status`, `tenant_name`, `settings_summary` |
| tenant-service | `TENANT_STATUS_CHANGED` | Suspension, activation ou archivage d'un tenant | `tenant_id`, `status`, `reason` | `tenant_id`, `status`, `reason`, `effective_from` |
| tenant-service | `SETTINGS_UPDATED` | Modification des paramètres d'école | `tenant_id`, `locale`, `timezone`, `branding`, `contact_info` | `tenant_id`, `locale`, `timezone`, `branding`, `contact_info` |
| tenant-service | `ACADEMIC_STRUCTURE_UPDATED` | Changement d'année, niveaux, classes ou matières | `academic_year_id`, `levels`, `classes`, `subjects` | `academic_year_id`, `levels`, `classes`, `subjects`, `change_summary` |
| people-service | `PROFILE_CREATED` | Création d'un profil personne | `profile_id=null`, `profile_type=null` | `profile_id`, `profile_type`, `identity`, `status` |
| people-service | `PROFILE_UPDATED` | Modification d'un profil personne | `profile_id`, `changed_fields_before`, `status` | `profile_id`, `changed_fields_after`, `status` |
| people-service | `TEACHER_ASSIGNED` | Affectation enseignant à classe/matière | `teacher_id`, `previous_assignment_state` | `teacher_id`, `class_id`, `subject_id`, `assignment_state` |
| people-service | `PARENT_LINKED_TO_STUDENT` | Création ou mise à jour du lien parent-enfant | `parent_id`, `student_id`, `relationship_state_before` | `parent_id`, `student_id`, `relationship_type`, `is_primary_contact` |
| sis-service | `ADMISSION_SUBMITTED` | Soumission du dossier d'admission par parent | `admission_id=null`, `status=null` | `admission_id`, `status=SUBMITTED`, `documents`, `candidate_profile_id` |
| sis-service | `ADMISSION_APPROVED` | Validation du dossier par admin ou direction | `admission_id`, `status_before`, `review_notes` | `admission_id`, `status_after`, `approved_by`, `decision_reason` |
| sis-service | `ADMISSION_REJECTED` | Refus du dossier par admin ou direction | `admission_id`, `status_before`, `review_notes` | `admission_id`, `status_after`, `rejected_by`, `decision_reason` |
| sis-service | `STUDENT_CREATED` | Création d'un élève actif après admission | `student_id=null`, `admission_id`, `status_before` | `student_id`, `admission_id`, `class_id`, `status_after` |
| sis-service | `ATTENDANCE_EDITED_AFTER_CLOSE` | Modification d'une présence après fermeture de session | `attendance_session_id`, `attendance_rows_before`, `closed_at` | `attendance_session_id`, `attendance_rows_after`, `edited_by`, `edit_reason` |
| sis-service | `MEDICAL_DATA_ACCESSED` | Consultation d'une donnée médicale élève | `student_id`, `medical_record_id`, `access_scope` | `student_id`, `medical_record_id`, `access_scope`, `access_purpose` |
| learning-service | `GRADE_PUBLISHED` | Publication visible aux familles | `grade_id`, `publication_state_before`, `score` | `grade_id`, `publication_state_after`, `published_by`, `published_at` |
| learning-service | `GRADE_UPDATED_AFTER_PUBLISH` | Changement d'une note déjà publiée | `grade_id`, `score_before`, `comment_before` | `grade_id`, `score_after`, `comment_after`, `change_reason` |
| learning-service | `REPORT_CARD_GENERATED` | Génération d'un bulletin | `report_card_id=null`, `student_id`, `term_id` | `report_card_id`, `student_id`, `term_id`, `file_key`, `generated_by` |
| finance-service | `INVOICE_ISSUED` | Émission d'une facture | `invoice_id=null`, `amount_before=null` | `invoice_id`, `student_id`, `amount`, `currency`, `due_date` |
| finance-service | `PAYMENT_RECORDED` | Enregistrement d'un paiement | `invoice_id`, `balance_before`, `payment_id=null` | `invoice_id`, `payment_id`, `amount`, `balance_after`, `payment_method` |
| finance-service | `PAYMENT_VOIDED` | Annulation d'un paiement déjà saisi | `payment_id`, `status_before`, `amount` | `payment_id`, `status_after`, `void_reason`, `invoice_balance_after` |
| finance-service | `RECEIPT_GENERATED` | Génération d'un reçu de paiement | `receipt_id=null`, `payment_id`, `file_key_before=null` | `receipt_id`, `payment_id`, `file_key_after`, `generated_by` |
| comm-service | `MEDIA_UPLOADED` | Upload d'un document ou média | `media_id=null`, `storage_key_before=null` | `media_id`, `storage_key`, `content_type`, `size`, `uploaded_by` |
| comm-service | `ANNOUNCEMENT_PUBLISHED` | Publication d'une annonce visible aux destinataires | `announcement_id`, `status_before`, `audience_before` | `announcement_id`, `status_after`, `audience_after`, `published_at` |
| auth | `LOGIN_FAILED` | Échec de connexion répété, seuil 3+ | `attempt_count_before`, `subject_identifier`, `ip_address` | `attempt_count_after`, `subject_identifier`, `ip_address`, `lock_decision` |
| auth | `ROLE_CHANGED` | Changement de rôle ou de mapping de permissions | `user_id`, `roles_before`, `scope_before` | `user_id`, `roles_after`, `scope_after`, `changed_by` |

## 3. Exigences sur les snapshots

### `before`

- Représente l'état immédiatement antérieur à l'action.
- Peut être `null` pour une création stricte.
- Doit contenir les champs nécessaires pour comprendre la décision.

### `after`

- Représente l'état après validation métier.
- Peut être partiel pour un accès en lecture sensible, mais doit préciser l'objet consulté.
- Doit permettre une analyse forensique sans requête métier complémentaire.

## 4. Actions de lecture obligatoirement auditées

Les lectures suivantes sont explicitement sensibles:

1. Consultation de données médicales élève.
2. Consultation d'audit logs.
3. Consultation opérateur transverse par `SUPER_ADMIN`.
4. Consultation d'informations de paiement ou d'identité lorsqu'une politique locale l'impose.

## 5. Bonnes pratiques d'implémentation

1. L'audit est écrit dans la même transaction que l'action métier sensible quand c'est possible.
2. Si l'écriture est déléguée, elle passe par une outbox fiable.
3. Le `correlation_id` doit être identique entre log applicatif, audit et éventuel événement Kafka.
4. Les changements de rôle et les accès médicaux sont prioritaires pour la conformité RGPD/local compliance.
