# Merge gating (required CI)

Private repos on **GitHub Free** cannot use classic branch protection or repository rulesets
(`HTTP 403: Upgrade to GitHub Pro`). Until the org is on **Team** (or the repo is public),
GitHub cannot hard-block the Merge button.

## What we enforce in Actions

Workflow [`.github/workflows/ci.yml`](../workflows/ci.yml) exposes a single aggregate check:

- **`CI passed`** — green only when Android and iOS builds succeed
- **Dependency review** — best-effort (`continue-on-error`); does not block on Free/private without GHAS

## When GitHub Team (or public repo) is available

1. Repo → **Settings** → **Rules** → **Rulesets** → New branch ruleset  
2. Target: `main`  
3. Enable **Require status checks to pass**  
4. Add required check: **`CI passed`** (exact name)  
5. Enable **Require a pull request before merging** (optional but recommended)  
6. Enable **Block force pushes**

Or via CLI (needs `admin:org` / repo admin on a paid plan):

```bash
gh api -X POST repos/Newscontent/toobrief-android/rulesets \
  --input - <<'EOF'
{
  "name": "main-requires-ci",
  "target": "branch",
  "enforcement": "active",
  "conditions": {
    "ref_name": { "include": ["refs/heads/main"], "exclude": [] }
  },
  "rules": [
    {
      "type": "required_status_checks",
      "parameters": {
        "strict": true,
        "required_status_checks": [
          { "context": "CI passed" }
        ]
      }
    },
    { "type": "pull_request", "parameters": {
        "required_approving_review_count": 0,
        "dismiss_stale_reviews": true,
        "required_review_thread_resolution": false,
        "require_code_owner_review": false,
        "require_last_push_approval": false
    }}
  ]
}
EOF
```

Until then: treat a red **CI passed** check as do-not-merge, and do not merge PRs that conflict with `main`.
