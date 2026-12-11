# Agents

Repo-local workflow skills live under `docs/skills/`.

## Security and JWT issuer validation

- `docs/skills/security/SKILL.md`
  Use for general Spring Security, IDAM/OIDC, and related regression-test work in this repo. For JWT issuer-validation work, use `docs/skills/security-jwt-issuer/SKILL.md`.
  Prompt cue: `Use docs/skills/security/SKILL.md`

- `docs/skills/security-jwt-issuer/SKILL.md`
  Use for JWT issuer validation, OIDC discovery versus enforced issuer configuration, pipeline issuer verification, and related regression-test work in this repo.
  Prompt cue: `Use docs/skills/security-jwt-issuer/SKILL.md`

## CaseTypeTab ListElementCode

Use `docs/skills/CaseTypeTab_ListElementCode/SKILL.md` when working on CCD-6251 CaseTypeTab `ListElementCode` support.

### Trigger Phrases

- "Use CaseTypeTab_ListElementCode"
- "Implement CaseTypeTab ListElementCode"
- "Test CaseTypeTab ListElementCode imports"

### Scope

- Add optional `CaseTypeTab.ListElementCode` parsing.
- Validate populated values only.
- Preserve whole-field behaviour when the column is missing or blank.
- Reject simple-field and collection subfield usage on `CaseTypeTab`.
- Keep Search/Workbasket `ListElementCode` behaviour unchanged.
- Run `F-146 CaseTypeTab ListElementCode` BEFTA import tests.

### Current Test Commands

```bash
./gradlew :aat:highLevelDataSetup --args=local --console=plain | tee /tmp/hlds.log
./gradlew functional -Ptags='@S-146.1 or @S-146.2'
```
