# Android notification image fix — 14 October 2026

Notification photos were being fetched but could fail before decoding. The image downsampling loop divided by `BitmapFactory.Options.inSampleSize` without first initializing it to a positive value. The caught exception returned a null bitmap, so the tray fell back to text and retries repeated the same failure.

The decoder now obtains a positive power-of-two sample size starting at one from a small tested helper. Normal images use one; large images are bounded to approximately 1,200 pixels per edge. Existing download size limits, JPEG/hosted fallbacks, BigPicture display, large-icon thumbnails, retry work and dismiss/open behavior are preserved.

Three recent stored notification image URLs returned HTTP 200, image content types and nonempty image bytes. The server's FCM data envelope includes the photo URL. No test notification was sent to users, and no backend behavior was changed.

Regression cases cover normal pictures, large landscape/portrait pictures, extreme dimensions without overflow or zero divisors, and invalid image bounds. Android update version is **1.6.20 (30)**. Existing Play installations need the corrected signed app update; a server restart cannot replace their decoder. Physical-phone background and expanded-notification checks remain required before rollout.

Android reference: [BitmapFactory.Options](https://developer.android.com/reference/android/graphics/BitmapFactory.Options#inSampleSize).

Verification completed: **4 notification sizing regression tests passed**, and `:androidApp:assembleDebug` succeeded for 1.6.20 (30). This turn built a debug APK only, not a signed Play release bundle. Build/sign the release with the existing upload key and verify notification photos on a physical phone before shipping.
