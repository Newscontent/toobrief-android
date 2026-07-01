# 07 — Compliance & Legal

Trusted News is a **link-out RSS aggregator** — not a full-text republisher. Everyone on the team must understand these rules before shipping content or UI changes.

---

## Content licensing model

Each article has a `license` field from the backend:

| License | Sources (examples) | What we store & show |
|---------|-------------------|----------------------|
| **LicensedSummary** | TechCrunch, BBC, NVIDIA, Microsoft DevBlogs | RSS excerpt trimmed to **60 words** + headline + link |
| **MetadataOnly** | Hacker News, OpenAI, Anthropic mirror | **Headline + link only** — no summary body in app |

Configured per feed in `backend/api/ingest.py` → `FeedSource.license`.

### Rules for developers

1. **Never** scrape and store full article HTML in our database.
2. **Never** remove “read at source” / trust badges from the UI.
3. **MetadataOnly** feeds must not display fabricated summaries.
4. New RSS sources: confirm Terms of Service allow RSS aggregation + excerpt; document in PR.
5. Images: prefer RSS/OG metadata; proxy via our API for display only — not permanent republication.

---

## Legal documents (source files)

| Document | Repository path | Public URL |
|----------|-----------------|------------|
| Privacy Policy | `docs/privacy-policy.html` | https://cubicalrants.cloud/privacy |
| Terms of Service | `docs/terms-of-service.html` | https://cubicalrants.cloud/terms |

### Deploy updates to the website

```bash
cd backend
./sync-legal-pages.sh
```

Target on VPS: `/var/www/trusted-news-legal/` (see script for exact paths).

### In-app links

Defined in `shared/.../feature/settings/SettingsScreen.kt`:

```kotlin
object LegalUrls {
    const val PRIVACY_POLICY = "https://cubicalrants.cloud/privacy"
    const val TERMS_OF_SERVICE = "https://cubicalrants.cloud/terms"
    const val CONTENT_TAKEDOWN = "mailto:legal@cubicalrants.cloud?subject=Trusted%20News%20takedown"
}
```

**Any URL change requires:** update Kotlin constants + hosted HTML + Play Console listing.

---

## Copyright & takedowns

**Contact:** `legal@cubicalrants.cloud`

Process:
1. Publisher requests removal → verify request
2. Remove feed or article from `FEED_SOURCES` / database
3. Redeploy backend
4. Reply to publisher within 48 h

Do not debate copyright in the app UI — escalate to founder/legal contact.

---

## Play Store compliance

| Requirement | Where |
|-------------|-------|
| Privacy policy URL | Play Console → App content → Privacy policy |
| Data safety form | Declare: network, crash logs (if Crashlytics), on-device preferences |
| News app policies | Link-out model; no misleading “full article” claims |
| Target audience | General; English only (V1) |

Full checklist: [../SETUP.md](../SETUP.md) section 6.

---

## Third-party licenses (software)

| Component | License |
|-----------|---------|
| Kotlin, Compose, AndroidX | Apache 2.0 |
| Ktor | Apache 2.0 |
| Room | Apache 2.0 |
| FastAPI | MIT |
| PostgreSQL | PostgreSQL License |

**App code:** Proprietary — CubicalRants / Trusted News (see root `README.md`).

Maintain license notices for dependencies in Play Store “third-party licenses” if required.

---

## User data we handle

| Data | Stored where | Sent to server? |
|------|--------------|-----------------|
| Cached articles | Room (on device) | No (only fetched from API) |
| Saved/read flags | Room | No (`POST /v1/sync` is V1 stub) |
| Category/publisher blocks | DataStore | No |
| Crash reports | Firebase Crashlytics (optional) | Yes, if enabled |

Privacy policy HTML describes this in user-facing language — keep in sync when adding analytics.

---

## Anthropic / OpenAI feeds

- **Anthropic:** unofficial community RSS mirror — **MetadataOnly**, link-out only.
- **OpenAI blog RSS:** **MetadataOnly** — headline + link.

Do not imply official partnership in UI copy.

---

## Checklist before adding a new publisher

- [ ] RSS feed is official or explicitly permitted
- [ ] `license` set correctly in `ingest.py`
- [ ] Publisher name and home URL accurate
- [ ] Category added to `LaunchCatalog.kt` if new
- [ ] No full-text copying beyond 60-word excerpt
- [ ] PR reviewed with compliance note

---

## Related

- [02-architecture.md](02-architecture.md) — license in data model
- [08-adding-features.md](08-adding-features.md) — adding RSS sources
- [06-deployment-and-cicd.md](06-deployment-and-cicd.md) — deploy legal pages
