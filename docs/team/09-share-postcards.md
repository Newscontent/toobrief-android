# Share postcards (ops)

Inshorts-style in-feed creatives: design outside the app, upload in Admin → **Postcards**, enable, and the Android feed inserts them every N stories.

## Workflow

1. Design a tall feed card (~9:16). Bake quote/illustration into the image. Leave bottom space for the real **Share App** button (do not draw a fake button).
2. Export PNG or WebP ≤ 2MB.
3. Open Admin → **Postcards** → upload image → set share caption / CTA / insert every N → enable.
4. Pull to refresh in the app. After every N stories, the postcard appears. Share sends caption + `https://toobrief.com/?utm_source=toobrief_app&utm_medium=postcard&utm_campaign=share_app&utm_content={id}`.

## APIs

- Admin: `GET/POST /api/v1/admin/postcards`, `POST .../upload`, `PATCH/DELETE .../{id}`
- App: `GET /v1/postcards/active`
- Events: `POST /api/v1/events/postcard` `{ postcardId, action: view|share, deviceId }`

No referral codes. Track views/shares in Admin list and UTM clicks on the website.
