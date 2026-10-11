# 07 — Compliance & Legal

TooBrief is a **link-out RSS aggregator** — not a full-text republisher. Everyone on the team must understand these rules before shipping content or UI changes.

---

## Content licensing model

Each article has a `license` / Rights signal:

| Rights label | Sources (examples) | What we store & show |
|--------------|-------------------|----------------------|
| **RssTeaser** | Indic RSS, company blogs | RSS `<description>`/`<summary>` trimmed to **60 words** + headline + image URL + link. **Not a licence.** |
| **MetadataOnly** | Hacker News, OpenAI, missing description | **Headline + link only** — no teaser body |
| **PublicDomain** / **PublisherApi** | NASA (where applicable), paid APIs | Follow the written terms |
| **LicensedSummary** | Legacy API value only | Remap to RssTeaser in the client. Never show “Licensed” unless a contract file exists. |

Configured per feed in `backend/api/ingest.py` → `FeedSource.license` and `docs/feeds/source-registry.json`.

### Rules for developers

1. **Never** scrape or store full article HTML (`content:encoded` / Atom `content` as body). Card Briefs are capped at ~60 words (RSS teaser plus original TooBrief connective copy).
2. **Never** remove “read at source”, copyright line, or trust badges from the UI.
3. **Never** stamp `LicensedSummary` on client RSS. Default is `RssTeaser` or `MetadataOnly`.
4. **Never** spoof a browser User-Agent for RSS. Use `TooBrief/1.0 (+https://toobrief.com/bot)`.
5. New RSS sources: confirm Terms of Service; document `rights_basis` in the registry PR.
6. Images: RSS/enclosure URLs for in-app and share-card display with source attribution — not a permanent media library. Do not use protected national emblems as card art.

---

## Legal documents (source files)

| Document | Repository path | Public URL |
|----------|-----------------|------------|
| Privacy Policy | `docs/privacy-policy.html` | https://toobrief.com/privacy |
| Terms of Service | `docs/terms-of-service.html` | https://toobrief.com/terms |
| Copyright & takedown | `docs/copyright-and-takedown.html` | https://toobrief.com/copyright |
| Grievance officer | `docs/grievance-officer.html` | https://toobrief.com/grievance |
| Content guidelines | `docs/content-guidelines.html` | https://toobrief.com/content |
| Disclaimer | `docs/disclaimer.html` | https://toobrief.com/disclaimer |

### Deploy updates to the website

Canonical legal/marketing pages: [toobrief-website](https://github.com/Newscontent/toobrief-website).  
Do not use removed backend `sync-legal-pages.sh` paths from this Android repo.

### In-app links

Defined in `shared/.../feature/settings/SettingsScreen.kt`:

```kotlin
object LegalUrls {
    const val PRIVACY_POLICY = "https://toobrief.com/privacy"
    const val TERMS_OF_SERVICE = "https://toobrief.com/terms"
    const val COPYRIGHT_POLICY = "https://toobrief.com/copyright"
    const val GRIEVANCE_OFFICER = "https://toobrief.com/grievance"
    const val CONTENT_GUIDELINES = "https://toobrief.com/content"
    const val DISCLAIMER = "https://toobrief.com/disclaimer"
    const val CONTENT_TAKEDOWN = "mailto:legal@toobrief.com?subject=TooBrief%20takedown"
}
```

**Any URL change requires:** update Kotlin constants + hosted HTML + Play Console listing.

---

## Copyright & takedowns

**Contact:** `legal@toobrief.com`

Process:
1. Publisher requests removal → verify request
2. Remove feed or article from `FEED_SOURCES` / database
3. Redeploy backend
4. Reply to publisher within 48 h

Do not debate copyright in the app UI — escalate to founder/legal contact.

### Founder must still do (cannot be done in code)

1. Host every HTML file in PART B of [PLAY_STORE_LAUNCH.md](../PLAY_STORE_LAUNCH.md) on toobrief.com.
2. Create `legal@`, `privacy@`, and `grievance@` mailboxes and answer takedowns within 48 hours.
3. Put a real grievance officer **name and registered office address** on `docs/grievance-officer.html` before Play production.
4. Inshorts and Way2News use the same public policy pattern; they still receive complaints. Policy + 48h takedown is how aggregators operate — it is not a promise of zero legal notices.

---

## Play Store compliance

| Requirement | Where |
|-------------|-------|
| Privacy policy URL | Play Console → App content → Privacy policy |
| Data safety form | Declare: network, crash logs (if Crashlytics), on-device preferences |
| News app policies | Link-out + short RSS teaser; no “full article” or false “licensed RSS” claims |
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

**App code:** Proprietary — TooBrief (see root `README.md`).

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

## Client security model (mobile app)

| Topic | Rule |
|-------|------|
| `NEWS_API_KEY` in the APK/IPA | Treat as **public** — anyone can extract it. It identifies the app build, not a user. |
| Privileged actions (referrals, Mind Fuel rewards) | Must be verified **server-side** with Firebase ID tokens, not client UI gates alone. |
| User-visible errors | Generic messages only — never show API key setup text, stack traces, or internal paths. |
| Untrusted URLs (RSS, push, deep links) | Allow `https://` and `mailto:` only before opening or downloading. |
| App Links | Publish Digital Asset Links on `toobrief.com` so `android:autoVerify` actually binds the domain. |
| Dependency CVEs | Dependabot + PR dependency review in CI; fix high/critical before release. |
| Backend API (`toobrief-backend`) | Fail-closed `REQUIRE_API_KEY`; distinct `ADMIN_API_KEY`; referral rate limits + optional `REQUIRE_FIREBASE_FOR_REFERRALS`; SSRF guards on logo/ffmpeg; sanitized admin errors. |
| Referral Firebase tokens | Android sends `Authorization: Bearer <Firebase ID token>` on referral APIs when signed in. Enable `REQUIRE_FIREBASE_FOR_REFERRALS=true` on the API after that app build is live. |

See also: [04-development-workflow.md](04-development-workflow.md) (`USE_FAKE_NEWS` must stay `false` in production).

---

## Anthropic / OpenAI feeds

- **Anthropic:** unofficial community RSS mirror — **MetadataOnly**, link-out only.
- **OpenAI blog RSS:** **MetadataOnly** — headline + link.

Do not imply official partnership in UI copy.

---

## Checklist before adding a new publisher

- [ ] RSS feed is official or explicitly permitted; `rights_basis` set
- [ ] `license` is `RssTeaser` or `MetadataOnly` (never claim Licensed without a contract)
- [ ] Publisher name and home URL accurate
- [ ] Category added to `LaunchCatalog.kt` if new
- [ ] No full-text copying; teaser ≤ 60 words from description only
- [ ] PR reviewed with compliance note

---

## Related

- [02-architecture.md](02-architecture.md) — license in data model
- [08-adding-features.md](08-adding-features.md) — adding RSS sources
- [06-deployment-and-cicd.md](06-deployment-and-cicd.md) — deploy legal pages
