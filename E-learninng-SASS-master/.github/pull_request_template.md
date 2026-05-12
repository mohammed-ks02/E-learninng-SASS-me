## Description
<!-- Decrire les changements -->

## Type de changement
- [ ] Bug fix
- [ ] Nouvelle feature
- [ ] Refactoring
- [ ] CI/infra

## Checklist Scorpion
- [ ] Tests passent (mvn verify)
- [ ] tenant_id present sur toutes les nouvelles tables
- [ ] Audit produit pour chaque action sensible
- [ ] RBAC teste (403 attendus verifies)
- [ ] OpenAPI springdoc a jour si nouveaux endpoints
- [ ] Aucun secret dans le code
- [ ] Pas de cross-tenant possible (teste)
