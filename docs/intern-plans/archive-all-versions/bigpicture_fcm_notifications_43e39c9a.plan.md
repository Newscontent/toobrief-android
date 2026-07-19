---
name: BigPicture FCM notifications
overview: Wire your existing FCM pipeline so the app renders TOI-style BigPicture news alerts and opens the matching article on tap. Backend will send data-only pushes with an image URL; Android will build the rich notification.
todos:
  - id: backend-data-only
    content: Switch FCM to data-only payload with title/body/imageUrl/articleId
    status: completed
  - id: android-bigpicture
    content: Add notification channel + BigPictureStyle helper; show from onMessageReceived
    status: completed
  - id: deeplink-article
    content: Wire MainActivity intent articleId into ContentApp ArticleRoute overlay
    status: completed
  - id: verify-flow
    content: Document/test send via breaking or admin endpoint and confirm tray + tap
    status: completed
isProject: false
---

# BigPicture-style news notifications (FCM)

You already have FCM token registration, topic subscribe, and backend topic sends. Today [`ContentNewsMessagingService`](androidApp/src/main/kotlin/com/prod/contentnews/push/ContentNewsMessagingService.kt) only logs payloads, and the backend sends a system `notification` block — so Android shows a plain alert and your app never builds the big image.

```mermaid
sequenceDiagram
  participant Backend
  participant FCM
  participant App as ContentNewsMessagingService
  participant Tray as SystemTray
  participant Main as MainActivity

  Backend->>FCM: data-only payload
  FCM->>App: onMessageReceived
  App->>App: download imageUrl bitmap
  App->>Tray: BigPictureStyle notification
  Tray->>Main: tap with articleId
  Main->>Main: show ArticleRoute
```

## Approach

**Data-only FCM** (no top-level `notification` key) so the app always owns the UI: channel, BigPicture, and PendingIntent. Include `title`, `body`, `imageUrl`, `articleId` in `data`.

v1 scope: rich image + open article on tap (no Bookmark / Fewer actions).

## 1. Backend payload

Update [`backend/api/notification_service.py`](backend/api/notification_service.py):

- Remove the `notification` block from the FCM payload (send `data` only).
- Put display fields in `data`: `title`, `body`, `imageUrl`, `articleId` (all string values — FCM data requires strings).

Update [`backend/api/breaking_news.py`](backend/api/breaking_news.py) to pass `imageUrl` from `article.image_url` (same for admin send if it uses this helper).

Keep topic `breaking` (and existing topic prefs) unchanged.

## 2. Android: channel + BigPicture display

Add a small helper (e.g. `androidApp/.../push/NewsNotificationHelper.kt`):

- Create channel `breaking_news` (importance HIGH) once.
- Build `NotificationCompat.Builder` with `BigPictureStyle().bigPicture(bitmap).setSummaryText(body)`.
- If image download fails, still show title/body (no crash).
- `PendingIntent` → `MainActivity` with extra `articleId` (and `FLAG_UPDATE_CURRENT | FLAG_IMMUTABLE`).
- Request/runtime: `POST_NOTIFICATIONS` already in manifest; ensure you request it if not already done at app start/settings.

Update [`ContentNewsMessagingService.onMessageReceived`](androidApp/src/main/kotlin/com/prod/contentnews/push/ContentNewsMessagingService.kt) to parse `message.data`, download `imageUrl` on IO, and call the helper.

## 3. Tap opens article in-app

[`ArticleRoute`](shared/src/commonMain/kotlin/com/prod/contentnews/feature/article/ArticleScreen.kt) already exists but is not wired into [`ContentApp`](shared/src/commonMain/kotlin/com/prod/contentnews/ContentApp.kt).

- [`MainActivity`](androidApp/src/main/kotlin/com/prod/contentnews/MainActivity.kt): read `intent` extra `articleId` and also handle `onNewIntent`.
- Pass `deepLinkArticleId` into `App` / `ContentApp`.
- When set, show `ArticleRoute` as an overlay; clear on back/dismiss.

## 4. How you send / verify

Prereqs (already in project): `google-services.json`, `FCM_SERVER_KEY` on backend, user opted into notifications and subscribed to `breaking` (Settings).

Test path:

1. Build/install release or debug with Firebase enabled.
2. Trigger breaking path or admin `POST .../notifications/send` with title/body/`articleId`/`imageUrl`.
3. Expand the tray notification — should show large hero image like TOI.
4. Tap → app opens that article.

## Files to touch

| Area | File |
|------|------|
| FCM payload | [`backend/api/notification_service.py`](backend/api/notification_service.py), [`backend/api/breaking_news.py`](backend/api/breaking_news.py) |
| Show notification | [`ContentNewsMessagingService.kt`](androidApp/src/main/kotlin/com/prod/contentnews/push/ContentNewsMessagingService.kt) + new helper |
| Deep link | [`MainActivity.kt`](androidApp/src/main/kotlin/com/prod/contentnews/MainActivity.kt), [`ContentApp.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/ContentApp.kt) |

No new third-party deps (use AndroidX NotificationCompat + existing Firebase Messaging).
