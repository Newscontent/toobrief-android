# Gold brief eval set (starter)

Use these rubrics when comparing RSS trim vs BART Lumen Brief. Expand to ~50 rows offline.

| id | source_hint | pass_if |
|----|-------------|---------|
| g01 | product launch | names product + company + one concrete change |
| g02 | regulatory | names agency + action + who is affected |
| g03 | research | names institution + finding without invented numbers |
| g04 | outage | names service + scope + status |
| g05 | funding | names company + round size only if in source |
| g06 | policy | no partisan flourish; facts only |
| g07 | sports | score/result present only if in source |
| g08 | health | no medical advice; study framing preserved |
| g09 | security | CVE/vendor named only if in source |
| g10 | climate | metric units match source |

## Scoring (per brief)

- **Faithfulness** (0–2): no invented entities/numbers
- **Clarity** (0–2): readable in under 20 seconds
- **Length** (0–1): 55–75 words for feed `summary`
- **Lumen** (0–1): lede + why/takeaways useful

Ship BART to users only when mean score beats RSS baseline on a 50-item set.
