# 09 — Roles & Responsibilities (4-person team)

Suggested structure for a startup team shipping Trusted News V1. Adjust names and titles to match your group.

---

## Suggested roles

| # | Role | Primary focus | Key repos paths |
|---|------|---------------|-----------------|
| 1 | **Tech Lead / Founder** | Architecture, releases, VPS, Play Console, secrets | All; owns `docs/SETUP.md`, GitHub org |
| 2 | **Android Developer** | Compose UI, ViewModels, Room, WorkManager | `shared/`, `androidApp/` |
| 3 | **Backend / DevOps** | FastAPI, ingest, Docker, CI/CD, monitoring | `backend/`, `.github/workflows/` |
| 4 | **QA / Product** | Test plans, Play listing, compliance copy, RSS source research | `docs/team/05-testing.md`, `docs/`, store assets |

One person may wear two hats in a 4-person team — document who owns what in your team chat.

---

## RACI matrix

| Activity | Lead | Android | Backend | QA/Product |
|----------|------|---------|---------|------------|
| Merge to `main` | A | C | C | I |
| VPS / secrets | A/R | I | R | I |
| New RSS source | C | I | R | C (compliance check) |
| New app screen | C | R | I | C |
| Play Store release | A | C | I | R |
| Legal page updates | A | I | R (deploy) | C |
| Incident / API down | A | I | R | I |

**R** = Responsible · **A** = Accountable · **C** = Consulted · **I** = Informed

---

## Onboarding timeline

### Week 1 — Everyone

| Day | Task |
|-----|------|
| 1 | Clone, build app, read [01](01-getting-started.md) + [02](02-architecture.md) |
| 2 | Run tests; complete manual QA checklist once |
| 3 | Shadow PR review; read [07-compliance-and-legal.md](07-compliance-and-legal.md) |
| 4–5 | Pick a “good first issue” from GitHub Issues |

### Week 2 — Role-specific

| Role | Task |
|------|------|
| Android | Small UI fix or Settings improvement |
| Backend | Add one RSS feed end-to-end |
| QA | Document test results template; verify legal URLs live |
| Lead | Review branch protection + secrets rotation |

---

## Escalation

| Severity | Example | Action |
|----------|---------|--------|
| **P0** | API down, app crash on launch | Backend on-call fixes; Lead notified immediately |
| **P1** | Feed empty, images all broken | Backend + Android pair; hotfix PR |
| **P2** | UI bug, single source wrong | Normal PR cycle |
| **P3** | Copy tweak, nice-to-have | Backlog |

**On-call (V1):** Backend dev + Tech Lead rotation — define phone/Slack in your team channel.

---

## Meetings (lightweight)

| Cadence | Duration | Agenda |
|---------|----------|--------|
| Daily standup | 15 min | Yesterday / today / blockers |
| Weekly planning | 30 min | Priorities, RSS sources, release date |
| Pre-release | 1 h | QA sign-off, Play Store checklist |

---

## Access matrix

| System | Who needs access |
|--------|------------------|
| GitHub `Newscontent` org | All devs (Write); Lead (Admin) |
| GitHub Actions secrets | Lead + Backend only |
| VPS SSH | Lead + Backend only |
| Play Console | Lead + QA/Product |
| Firebase | Lead + Android |
| Domain/DNS (cubicalrants.cloud) | Lead only |

Never share `VPS_SSH_KEY` or keystore passwords in chat — use GitHub Secrets or password manager.

---

## Definition of Done (team standard)

- [ ] Code reviewed by 1+ teammate
- [ ] `./gradlew :shared:testAndroidHostTest` passes
- [ ] Manual smoke test on device (for UI changes)
- [ ] Compliance considered for content changes
- [ ] Docs updated if behavior/architecture changed
- [ ] Backend auto-deploy green (for `backend/**` merges)

---

## Related

- [README.md](README.md) — onboarding hub
- [04-development-workflow.md](04-development-workflow.md)
- [06-deployment-and-cicd.md](06-deployment-and-cicd.md)
