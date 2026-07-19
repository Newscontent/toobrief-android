---
name: TOI-style FCM notifications
overview: "Wire your existing FCM pipeline so pushes render like TOI News: BigPicture image, title/body, and Bookmark + Open actions. The app already receives FCM but only logs; the missing piece is building a real Android notification (and sending image/deep-link data from the backend)."
todos:
  - id: backend-data-payload
    content: Switch FCM send to data-only payload including imageUrl/articleId/title/body
    status: pending
  - id: android-bigpicture
    content: Add channel + BigPicture NotificationCompat publisher and wire ContentNewsMessagingService
    status: pending
  - id: android-actions
    content: Add Bookmark BroadcastReceiver + Open/tap PendingIntents with articleId
    status: pending
  - id: permission-deeplink
    content: Request POST_NOTIFICATIONS when enabling notifications; open article from MainActivity intent
    status: pending
isProject: false
---

# TOI-style BigPicture push notifications

## What TOI is doing

That shade UI is a standard Android expanded notification:

- **BigPictureStyle** — large hero image under the text
- **Content intent** — tap opens the story
- **Action buttons** — e.g. Bookmark / Open (we will use these)

Your app already has FCM wiring; it does **not** yet show anything:

```30:32:androidApp/src/main/kotlin/com/prod/contentnews/push/ContentNewsMessagingService.kt
    override fun onMessageReceived(message: RemoteMessage) {
        Log.d(TAG, "Push received from=${message.from} data=${message.data}")
    }
```

Backend already sends topic pushes with `articleId` ([`backend/api/breaking_news.py`](backend/api/breaking_news.py), [`backend/api/notification_service.py`](backend/api/notification_service.py)).

```mermaid
sequenceDiagram
    participant Backend
    participant FCM
    participant MessagingService
    participant Notifier
    participant User

    Backend->>FCM: data-only push articleId imageUrl title body
    FCM->>MessagingService: onMessageReceived
    MessagingService->>Notifier: download image build BigPicture
    Notifier->>User: expanded notification
    User->>Notifier: Bookmark or Open
    Notifier->>Notifier: save article or open MainActivity
```

## Chosen approach

- **Delivery:** FCM topic push (already used: `breaking` + preference topics)
- **Payload:** **data-only** messages (no top-level `notification` block) so `onMessageReceived` always runs in foreground and background — required for custom BigPicture + actions
- **Actions:** **Bookmark** + **Open article**

## 1. Backend: include image + keep title/body in data

Update [`backend/api/notification_service.py`](backend/api/notification_service.py) `send_fcm_to_topic`:

- Send **data-only** payload (`title`, `body`, `articleId`, `imageUrl`, `clusterId`) so the client builds the UI
- Optionally keep a small `android.priority: high` for timely delivery
- Do not rely on FCM’s default system tray UI (that cannot do custom actions/BigPicture reliably when app is killed)

Update call sites ([`breaking_news.py`](backend/api/breaking_news.py), admin send if any) to pass `imageUrl` from `article.image_url` / thumbnail.

## 2. Android: notification channel + BigPicture builder

Add a small notifier under `androidApp/.../push/`:

- Create channel once (e.g. `breaking_news`, importance HIGH)
- From FCM data: read `title`, `body`, `articleId`, `imageUrl`
- Download bitmap (Coil or `BitmapFactory` via URL) on a background thread
- Build with `NotificationCompat.Builder` + `BigPictureStyle().bigPicture(bitmap).setSummaryText(body)`
- Set large icon / app icon consistently with existing launcher assets
- Tap → `PendingIntent` to `MainActivity` with `articleId` extra
- Actions:
  - **Open** → same open intent
  - **Bookmark** → `BroadcastReceiver` that marks the article saved via Room/`ArticleDao.setSaved`

Register the receiver in [`AndroidManifest.xml`](androidApp/src/main/AndroidManifest.xml).

Wire this from `ContentNewsMessagingService.onMessageReceived` instead of only logging.

## 3. Permission + deep open

- Runtime request for `POST_NOTIFICATIONS` on Android 13+ (permission already declared). Best place: after onboarding / when user enables notifications in [`NotificationSettingsScreen`](shared/src/commonMain/kotlin/com/prod/contentnews/feature/settings/NotificationSettingsScreen.kt) (Android actual).
- Handle `articleId` on cold/warm start in [`MainActivity`](androidApp/src/main/kotlin/com/prod/contentnews/MainActivity.kt) so Open/tap lands on that article (or at least opens the app focused on feed with that id once navigation support exists; minimal: pass intent extra and consume it).

## 4. Prerequisites you must have for Play Store

- Real `androidApp/google-services.json` (Firebase project with Cloud Messaging)
- Backend env `FCM_SERVER_KEY` set (already in `.env.example`)
- Users subscribed to topics via existing [`FcmTopicManager`](shared/src/androidMain/kotlin/com/prod/contentnews/push/FcmTopicManager.android.kt) when notifications are enabled

## Out of scope for this plan

- “Fewer like this” preference learning
- Per-device token fanout (topics are enough for v1)
- iOS rich notifications
- Migrating to FCM HTTP v1 OAuth (current legacy key path already works if `FCM_SERVER_KEY` is set)

## Files to touch

- [`androidApp/.../push/ContentNewsMessagingService.kt`](androidApp/src/main/kotlin/com/prod/contentnews/push/ContentNewsMessagingService.kt) — call notifier
- New: `NewsNotificationPublisher.kt`, `NotificationActionReceiver.kt` (bookmark)
- [`androidApp/src/main/AndroidManifest.xml`](androidApp/src/main/AndroidManifest.xml) — receiver
- [`MainActivity.kt`](androidApp/src/main/kotlin/com/prod/contentnews/MainActivity.kt) — consume `articleId`
- [`backend/api/notification_service.py`](backend/api/notification_service.py) + [`breaking_news.py`](backend/api/breaking_news.py) — data-only + `imageUrl`
- Light glue for POST_NOTIFICATIONS when enabling notifications in settings