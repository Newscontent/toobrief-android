# EyeNewz — Team Onboarding Hub

Welcome to **EyeNewz** (package `com.prod.contentnews`). This folder is the single entry point for a 4-person team to understand, build, test, deploy, and ship the product.

**Repository:** https://github.com/Newscontent/trusted-news  
**Production API:** https://api.eyenewz.com  
**Legal site:** https://eyenewz.com/privacy · https://eyenewz.com/terms

---

## New teammate checklist (Day 1)

Complete these in order:

- [ ] Get **GitHub** access to org `Newscontent`, repo `trusted-news` (Write or Maintain)
- [ ] Read [01-getting-started.md](01-getting-started.md) — clone, tools, first run
- [ ] Read [02-architecture.md](02-architecture.md) — how data flows end-to-end
- [ ] Skim [03-repository-map.md](03-repository-map.md) — where every important file lives
- [ ] Run tests locally per [05-testing.md](05-testing.md)
- [ ] Read [09-roles-and-responsibilities.md](09-roles-and-responsibilities.md) — who owns what
- [ ] Bookmark [CHEATSHEET.md](CHEATSHEET.md) — daily commands
- [ ] Skim [../intern-plans/README.md](../intern-plans/README.md) — product/engineering plans archive for interns

**Day 2–3:** [04-development-workflow.md](04-development-workflow.md) + [08-adding-features.md](08-adding-features.md)  
**Before any release:** [06-deployment-and-cicd.md](06-deployment-and-cicd.md) + [07-compliance-and-legal.md](07-compliance-and-legal.md)

---

## Document index

| Doc | Audience | Contents |
|-----|----------|----------|
| [01-getting-started.md](01-getting-started.md) | Everyone | Clone, prerequisites, Android Studio, backend Docker |
| [02-architecture.md](02-architecture.md) | Everyone | System design, layers, data flow, diagrams |
| [03-repository-map.md](03-repository-map.md) | Everyone | Folder tree, config files, secrets, storage |
| [04-development-workflow.md](04-development-workflow.md) | Devs | Branches, PRs, local API, debugging |
| [05-testing.md](05-testing.md) | Devs / QA | Unit tests, lint, manual QA checklist |
| [06-deployment-and-cicd.md](06-deployment-and-cicd.md) | DevOps / lead | GitHub Actions, VPS, manual deploy fallback |
| [07-compliance-and-legal.md](07-compliance-and-legal.md) | Everyone | RSS licensing, legal pages, Play Store, takedowns |
| [08-adding-features.md](08-adding-features.md) | Android / backend devs | Step-by-step: new screen, RSS source, API field |
| [09-roles-and-responsibilities.md](09-roles-and-responsibilities.md) | 4-person team | Suggested roles, RACI, escalation |
| [10-data-and-scheduling.md](10-data-and-scheduling.md) | Everyone | Cron/ingest timing, PostgreSQL + Room storage, push V2 plan |
| [11-product-lanes-phase2.md](11-product-lanes-phase2.md) | Product / eng | Mind Fuel lanes, explain mode, streaks |
| [12-viral-briefs-phase3.md](12-viral-briefs-phase3.md) | Product | Reddit/YouTube viral briefs (no IG scrape) |
| [13-hindi-exam-lane.md](13-hindi-exam-lane.md) | Product / content | Gated Hindi Exam & Current Affairs plan |
| [14-ad-ops-checklist.md](14-ad-ops-checklist.md) | Growth / eng | Native ads gate + Ad Ops checklist |
| [CHEATSHEET.md](CHEATSHEET.md) | Everyone | Copy-paste commands |

**Related docs (repo root):**

| Path | Purpose |
|------|---------|
| [../GROWTH_AND_ROI.md](../GROWTH_AND_ROI.md) | Growth playbook, Inshorts steal/skip, monetization |
| [../SETUP.md](../SETUP.md) | Founder setup: org, VPS, DNS, Play Store |
| [../GITHUB_SECRETS.md](../GITHUB_SECRETS.md) | CI/CD secrets reference |
| [../intern-plans/README.md](../intern-plans/README.md) | Copies of Cursor product/engineering plans for interns |
| [../../README.md](../../README.md) | Project overview |

---

## Product in one paragraph

EyeNewz is an **English-only Android news reader** (Kotlin Multiplatform) that aggregates **licensed RSS headlines + 60-word briefs** from ~24 trusted tech publishers, caches them offline in Room, and links out to original articles. A **self-hosted FastAPI backend** on a VPS ingests RSS **every 10 minutes**, enriches summaries/images, and serves `/v1/feed`. GitHub Actions builds the Android app and auto-deploys backend changes on push to `main`.

---

## Support channels (fill in for your team)

| Channel | Use for |
|---------|---------|
| GitHub Issues | Bugs, tasks, feature requests |
| GitHub PRs | All code changes |
| `legal@eyenewz.com` | Copyright / takedown (see compliance doc) |

---

*Last updated: team onboarding pack v1.0 — matches commit on `main`.*
