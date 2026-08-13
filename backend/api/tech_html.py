"""Server-rendered HTML for crawlable tech story and model pages."""

from __future__ import annotations

from html import escape
from typing import Optional

from tech_service import TECH_ORIGIN, PLAY_STORE_URL, article_to_card, model_to_dict

_OG_IMAGE = "https://eyenewz.com/assets/og-image.png?v=20260813"


def _chrome(
    *,
    title: str,
    description: str,
    canonical: str,
    active: str,
    body: str,
    json_ld: str = "",
    extra_meta: str = "",
) -> str:
    nav = [
        ("/", "Home", "home"),
        ("/news", "News", "news"),
        ("/blogs", "Blogs", "blogs"),
        ("/models", "AI Models", "models"),
        ("/videos", "Videos", "videos"),
        ("/space", "Space", "space"),
        ("/gadgets", "Gadgets", "gadgets"),
        ("/get", "Get the app", "get"),
    ]
    links = []
    for href, label, key in nav:
        cls = ' class="is-active"' if key == active else ""
        links.append(f'<a href="{href}"{cls}>{escape(label)}</a>')
    ld_block = (
        f'<script type="application/ld+json">{json_ld}</script>' if json_ld else ""
    )
    return f"""<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1" />
  <title>{escape(title)}</title>
  <meta name="description" content="{escape(description)}" />
  <link rel="canonical" href="{escape(canonical)}" />
  <meta name="robots" content="index, follow" />
  <meta property="og:title" content="{escape(title)}" />
  <meta property="og:description" content="{escape(description)}" />
  <meta property="og:type" content="article" />
  <meta property="og:url" content="{escape(canonical)}" />
  <meta property="og:site_name" content="EyeNewz Tech" />
  <meta property="og:image" content="{_OG_IMAGE}" />
  <meta name="twitter:card" content="summary_large_image" />
  <meta name="twitter:title" content="{escape(title)}" />
  <meta name="twitter:description" content="{escape(description)}" />
  <meta name="twitter:image" content="{_OG_IMAGE}" />
  {extra_meta}
  {ld_block}
  <link rel="preconnect" href="https://fonts.googleapis.com" />
  <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin />
  <link href="https://fonts.googleapis.com/css2?family=DM+Sans:ital,opsz,wght@0,9..40,400;0,9..40,500;0,9..40,600;0,9..40,700&display=swap" rel="stylesheet" />
  <link rel="stylesheet" href="/css/tech.css" />
  <link rel="icon" href="/assets/logo.svg" type="image/svg+xml" />
  <link rel="apple-touch-icon" href="/assets/logo.png" />
</head>
<body class="tech-app">
  <header class="tech-header">
    <div class="tech-header-inner">
      <a class="tech-brand" href="/">
        <img src="/assets/logo.svg" alt="" width="32" height="32" />
        <span>EyeNewz <em>Tech</em></span>
      </a>
      <nav class="tech-nav" aria-label="EyeNewz Tech">{''.join(links)}</nav>
      <a class="tech-cta" href="/get">Get the app</a>
    </div>
  </header>
  <main class="tech-main">{body}</main>
  <footer class="tech-footer">
    <p>Briefs with a path back to the original publisher. No full-article scrape.</p>
    <p>
      <a href="https://eyenewz.com/">EyeNewz</a> ·
      <a href="{PLAY_STORE_URL}">Google Play</a> ·
      <a href="https://eyenewz.com/privacy">Privacy</a> ·
      <a href="https://eyenewz.com/terms">Terms</a>
    </p>
  </footer>
</body>
</html>
"""


def render_story_html(article) -> str:
    card = article_to_card(article)
    headline = card["headline"]
    summary = card["summary"] or ""
    desc = summary[:180].rsplit(" ", 1)[0] + "…" if len(summary) > 180 else summary
    image = card.get("imageUrl") or _OG_IMAGE
    takeaways = "".join(
        f"<li>{escape(item)}</li>" for item in (card.get("takeaways") or [])
    )
    why = card.get("whyItMatters") or ""
    img_block = (
        f'<img class="story-hero" src="{escape(image)}" alt="" />'
        if card.get("imageUrl")
        else ""
    )
    why_block = (
        f'<p class="story-why"><strong>Why it matters.</strong> {escape(why)}</p>'
        if why
        else ""
    )
    takes_block = (
        f'<ul class="story-takes">{takeaways}</ul>' if takeaways else ""
    )
    body = f"""
    <article class="story-page">
      {img_block}
      <p class="kicker">{escape(card.get("publisherName") or "")} · {escape(card.get("category") or "")}</p>
      <h1>{escape(headline)}</h1>
      <p class="lede">{escape(summary)}</p>
      {why_block}
      {takes_block}
      <p class="story-actions">
        <a class="btn-primary" href="{escape(card.get("originalUrl") or "#")}" rel="noopener noreferrer">Read original</a>
        <a class="btn-secondary" href="{escape(card.get("appUrl") or PLAY_STORE_URL)}">Open in app</a>
      </p>
      <p class="tiny muted">Licensed summary · {escape(card.get("license") or "LicensedSummary")}</p>
    </article>
    """
    extra = f'<meta property="og:image" content="{escape(image)}" />'
    ld = (
        '{"@context":"https://schema.org","@type":"NewsArticle",'
        f'"headline":"{escape(headline)}",'
        f'"description":"{escape(desc)}",'
        f'"url":"{escape(card["storyUrl"])}",'
        f'"image":"{escape(image)}",'
        f'"publisher":{{"@type":"Organization","name":"EyeNewz Tech"}}'
        "}"
    )
    return _chrome(
        title=f"{headline} — EyeNewz Tech",
        description=desc or "Tech brief from EyeNewz.",
        canonical=card["storyUrl"],
        active="news",
        body=body,
        json_ld=ld,
        extra_meta=extra,
    )


def render_model_html(model, related: Optional[list] = None) -> str:
    card = model_to_dict(model)
    related = related or []
    items = "".join(
        f'<li><a href="{escape(article_to_card(row)["storyUrl"])}">{escape(row.headline)}</a></li>'
        for row in related
    )
    related_block = (
        f'<section><h2>Related news</h2><ul class="related-list">{items}</ul></section>'
        if items
        else ""
    )
    mods = ", ".join(card.get("modalities") or []) or "text"
    body = f"""
    <article class="model-page">
      <p class="kicker">{escape(card["vendor"])} · {escape(card["status"])} · {escape(card["pricing"])}</p>
      <h1>{escape(card["name"])}</h1>
      <p class="lede">{escape(card.get("simpleTake") or "")}</p>
      <dl class="spec-grid">
        <div><dt>Best for</dt><dd>{escape(card.get("bestFor") or "—")}</dd></div>
        <div><dt>Context</dt><dd>{escape(card.get("contextWindow") or "—")}</dd></div>
        <div><dt>Modalities</dt><dd>{escape(mods)}</dd></div>
        <div><dt>Released</dt><dd>{escape(card.get("releasedAt") or "—")}</dd></div>
      </dl>
      <h2>Pro take</h2>
      <p>{escape(card.get("proTake") or "")}</p>
      <p class="story-actions">
        <a class="btn-primary" href="{escape(card.get("websiteUrl") or "#")}" rel="noopener noreferrer">Official site</a>
        <a class="btn-secondary" href="/get">Get EyeNewz</a>
      </p>
      {related_block}
    </article>
    """
    desc = card.get("simpleTake") or f"{card['name']} — what it is, who it is for."
    ld = (
        '{"@context":"https://schema.org","@type":"TechArticle",'
        f'"headline":"{escape(card["name"])}",'
        f'"description":"{escape(desc)}",'
        f'"url":"{escape(card["pageUrl"])}"'
        "}"
    )
    return _chrome(
        title=f"{card['name']} — EyeNewz Tech ModelWatch",
        description=desc,
        canonical=card["pageUrl"],
        active="models",
        body=body,
        json_ld=ld,
    )


def render_not_found(kind: str = "Page") -> str:
    body = f"""
    <section class="empty-page">
      <h1>{escape(kind)} not found</h1>
      <p>That {escape(kind.lower())} is not on EyeNewz Tech.</p>
      <p><a class="btn-primary" href="/">Back home</a></p>
    </section>
    """
    return _chrome(
        title=f"{kind} not found — EyeNewz Tech",
        description="Missing EyeNewz Tech page.",
        canonical=f"{TECH_ORIGIN}/",
        active="home",
        body=body,
    )
