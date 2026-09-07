---
name: TooBrief Landing Page
overview: Build an Inshorts-inspired static marketing site for TooBrief at toobrief.com using HTML/CSS in this repo, served by the existing nginx setup with a simple deploy script (same pattern as legal pages).
todos:
  - id: scaffold-website
    content: Create docs/website/ with index.html, styles.css, logo SVG, and Google Play badge asset
    status: completed
  - id: hero-mockup
    content: Build CSS phone mockup with sample 60-word tech article matching app feed styling
    status: completed
  - id: responsive-css
    content: Add responsive breakpoints (desktop two-column, mobile stacked) and header/footer nav
    status: completed
  - id: nginx-deploy
    content: Update nginx-toobrief.conf.example and add backend/sync-website.sh deploy script
    status: completed
  - id: docs-update
    content: Document website deploy in SETUP.md and compliance doc; add Play Store URL placeholder note
    status: completed
isProject: false
---

# TooBrief Inshorts-Style Landing Page

## Can we do it?

**Yes.** Your app already matches the Inshorts value prop (60-word summaries, vertical swipe feed, dark canvas). The screenshot layout maps cleanly to a **static HTML/CSS** page — no new framework or build pipeline needed.

```mermaid
flowchart LR
  subgraph repo [Repo]
    website["docs/website/"]
    legal["docs/privacy + terms"]
  end
  subgraph vps [VPS nginx]
    root["/var/www/toobrief/"]
    legalDir["/var/www/toobrief-legal/"]
  end
  website -->|"sync-website.sh"| root
  legal -->|"sync-legal-pages.sh"| legalDir
  root -->|"toobrief.com/"| users[Visitors]
  legalDir -->|"/privacy /terms"| users
```

---

## Target layout (Inshorts → TooBrief)

| Section | Inshorts reference | TooBrief adaptation |
|---------|-------------------|-------------------|
| Header | Logo + tagline + nav | TooBrief logo SVG + **"News that matters — fast."** + links: **Download** (anchor to CTA), **Privacy**, **Terms** |
| Hero left | Phone with article card | CSS phone frame showing a sample tech article (mirrors [`FeedScreen.kt`](trusted-news/shared/src/commonMain/kotlin/com/prod/contentnews/feature/feed/FeedScreen.kt): dark background, white card, blue tap bar) |
| Hero right | "Stay informed in 60 words." | Same headline (fits your product) + short copy about **trusted tech news in 60 words** |
| CTA | App Store + Play badges | **Google Play badge only** (per your choice); link stored in one config constant until store goes live |
| Footer | Minimal | Privacy · Terms · support@toobrief.com |

**Brand colors** from [`Color.kt`](trusted-news/shared/src/commonMain/kotlin/com/prod/contentnews/ui/theme/Color.kt):
- Accent headline: `#2196F3` (`FeedAccent`)
- Page background: `#FFFFFF` (like Inshorts)
- Body text: `#6B7280` / `#111111`

---

## Files to add

```
trusted-news/docs/website/
├── index.html          # Semantic sections: header, hero, footer
├── css/
│   └── styles.css      # Layout, typography, responsive breakpoints
└── assets/
    ├── logo.svg        # Simple TooBrief mark (blue accent, no external deps)
    ├── google-play-badge.svg   # Official Google Play badge
    └── hero-article.jpg        # Optional: one tech news photo for phone mockup
```

**Phone mockup approach:** Build with pure CSS (rounded phone shell + inner article card) rather than relying on a PNG frame — fewer assets, easier to maintain, scales on mobile.

**Copy draft (editable in `index.html`):**
- Headline: *Stay informed in 60 words.*
- Body: *Trusted tech news, trimmed to the point. Read summaries, open sources, finish in minutes — built for the mobile generation.*
- Tap bar inside mockup: *Tap to read original*

---

## Files to update

### 1. Nginx config — [`backend/nginx-toobrief.conf.example`](trusted-news/backend/nginx-toobrief.conf.example)

Replace the inline `return 200 '...'` stub with static file serving:

```nginx
root /var/www/toobrief;
index index.html;

location = /privacy { alias /var/www/toobrief-legal/privacy.html; }
location = /terms    { alias /var/www/toobrief-legal/terms.html; }

location / {
    try_files $uri $uri/ /index.html;
}
```

### 2. Deploy script — new [`backend/sync-website.sh`](trusted-news/backend/sync-website.sh)

Mirror [`backend/sync-legal-pages.sh`](trusted-news/backend/sync-legal-pages.sh):

```bash
rsync -a --delete docs/website/ /var/www/toobrief/
chmod -R 644 /var/www/toobrief/
```

Run on VPS after pull: `./backend/sync-website.sh && nginx -t && systemctl reload nginx`

### 3. Docs

- [`docs/SETUP.md`](trusted-news/docs/SETUP.md) — add website deploy step after legal pages
- [`docs/team/07-compliance-and-legal.md`](trusted-news/docs/team/07-compliance-and-legal.md) — note landing page path

---

## Responsive behavior

- **Desktop (≥1024px):** Two-column hero — phone left, copy + Play badge right (matches screenshot)
- **Tablet (768–1023px):** Narrower columns, smaller phone
- **Mobile (<768px):** Stack vertically — phone mockup on top, copy and CTA below; header collapses to logo + hamburger or simplified nav

Use `clamp()` for headline sizing and `flexbox`/`grid` for the hero — no JS required.

---

## Play Store link (placeholder until launch)

In `index.html`, use a single placeholder at the top of the file or a small `config` comment block:

```html
<!-- PLAY_STORE_URL: replace when live -->
<a href="#" id="play-store-link" ...>
```

When Play Console listing is live, update to the real URL (documented in [`docs/PLAY_STORE_LAUNCH.md`](trusted-news/docs/PLAY_STORE_LAUNCH.md)). Optionally hide the badge with `aria-disabled` until URL is set.

---

## What you will need to provide later (not blockers for v1)

| Item | v1 workaround |
|------|----------------|
| Custom brand logo | Simple SVG wordmark + icon in repo |
| Real app screenshot | CSS mockup with sample article |
| Live Play Store URL | `#` placeholder + note in deploy docs |
| Blog page | Omit nav link for v1 (Inshorts has it; not required now) |

---

## Verification checklist

1. Open `docs/website/index.html` locally in browser — layout matches Inshorts structure
2. Resize to mobile — columns stack cleanly
3. Privacy/Terms links work (relative or absolute `toobrief.com` paths)
4. On VPS: `sync-website.sh` → `curl -I https://toobrief.com` returns 200
5. Lighthouse: basic SEO meta tags (`title`, `description`, `og:image` optional)

---

## Estimated effort

~2–4 hours for a polished v1: HTML structure, CSS (including phone mockup), nginx + deploy script, doc updates. No new dependencies.
