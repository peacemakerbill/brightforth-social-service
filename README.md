<img src="docs/assets/banner.svg" width="100%" alt="Brightforth Social Service">

# <img src="docs/assets/icons/target.svg" width="28" height="28" alt="">&nbsp;Brightforth Social Service

[![CI](https://github.com/peacemakerbill/brightforth-social-service/actions/workflows/ci.yml/badge.svg)](https://github.com/peacemakerbill/brightforth-social-service/actions/workflows/ci.yml) ![Java 21](https://img.shields.io/badge/Java-21-FF5A36?labelColor=101014) ![Spring Boot 4.2](https://img.shields.io/badge/Spring%20Boot-4.2-1F7A4D?labelColor=101014) ![MongoDB database](https://img.shields.io/badge/MongoDB-database-1F7A4D?labelColor=101014) ![Port 9102](https://img.shields.io/badge/Port-9102-4B4B57?labelColor=101014)

This service holds the public side of Brightforth: profiles, the feed, comments, likes, follows, reviews and content reports. It has no outbound integrations, which makes it the easiest service to run on its own.

Java 21, Spring Boot 4.2, MongoDB. Runs on port `9102`.

## <img src="docs/assets/icons/bolt.svg" width="22" height="22" alt="">&nbsp;Contents

- [What it does](#what-it-does)
- [How it works](#how-it-works)
- [Getting started](#getting-started)
- [Configuration](#configuration)
- [API](#api)
- [The console and Postman](#the-console-and-postman)
- [Project layout](#project-layout)
- [Testing](#testing)
- [Deployment](#deployment)
- [Troubleshooting](#troubleshooting)

## <img src="docs/assets/icons/target.svg" width="22" height="22" alt="">&nbsp;What it does

<img src="docs/assets/flow.svg" width="100%" alt="How the Social Service works">

- Public profiles with follower and following counts
- Paginated feed with likes and comments
- Follow and unfollow
- Star reviews between members
- Reports for moderators
- Per-user data export

<img src="docs/assets/divider.svg" width="100%" alt="">

## <img src="docs/assets/icons/map.svg" width="22" height="22" alt="">&nbsp;How it works

The social service keeps what people say and who they follow. It never stores accounts. It checks each token with the public key from the auth service, so a request costs no extra network call.

### Publishing and reading the feed

<img src="docs/assets/seq-feed.svg" width="100%" alt="Sequence: publish a post and read the feed">

The feed is newest first and arrives 20 posts at a time. Each post comes with its like and comment counts and a `liked` flag for the person asking, so the app can draw the heart without a second call.

### Likes, comments, follows and reviews

<img src="docs/assets/seq-engage.svg" width="100%" alt="Sequence: like, comment and follow">

Likes are idempotent: liking the same post twice counts once, and unliking is a `DELETE` on the same address. Reviews are 1 to 5 stars with an optional note. A person can review another person once. Sending `POST /api/v1/reviews/{userId}` again edits the earlier review instead of adding a second one, so a review can be changed but never doubled. Nobody can follow or review themselves.

### People, cards and cover photos

`GET /api/v1/people/suggested` returns people to follow, the closest first (same city, then region, then country). `GET /api/v1/people/cards?ids=a,b,c` returns the card for up to 60 people at once, with name, headline, profile picture, cover photo and whether you follow them, which is what the app draws in discover lists and floating profiles. `GET /api/v1/profiles/avatars` resolves profile pictures in bulk. `PUT /api/v1/profiles/me/cover` uploads your cover photo as a file. Pictures live in the auth service, so these routes ask it and fall back to the most followed and newest authors if it cannot answer.

### Posts, reposts and quotes

A post can hold words, up to four pictures or GIFs, or one video, and any of those on its own. A post that is only words, up to 300 characters, can be set on one of 14 backgrounds. Each background is a gradient with a fine pattern, and the app picks a text colour that reads well on it.

Sharing another post comes in two kinds. A plain repost (`POST /api/v1/posts/{id}/repost`) adds the post to your page as it is, once per person; reposting a repost shares the first post. A quote is a new post with your own words, pictures or video and the shared post inside it (`repostOf` in `POST /api/v1/posts`). If the author deletes the original, plain reposts of it go with it and quotes stay, showing that the post was removed.

### Reactions and saved posts

A person leaves one reaction on a post: `LIKE`, `LOVE`, `CELEBRATE`, `SUPPORT`, `INSIGHT` or `LAUGH`. Choosing another replaces the first. `PUT /api/v1/posts/{id}/like` is still there and means `LIKE`. Posts can be saved and read back newest saved first from `GET /api/v1/bookmarks`.

### Comments and replies

Comments form threads. A reply names the comment it answers with `parentId`; every comment in a thread also stores the first comment as `rootId`, so a whole thread comes back in one query, oldest first, from `GET /api/v1/comments/{id}/replies`. The first comments on a post come from `GET /api/v1/posts/{id}/comments?sort=top|new|old` with reply and like counts. A comment can carry one picture or GIF. The author of a comment or of the post can delete it, and the replies below it go too.

### Pictures, GIFs and video

`POST /api/v1/media` takes JPEG, PNG, GIF and WebP pictures up to 5 MB and MP4, MOV and WebM videos up to 60 MB. The type comes from the first bytes of the file, not from its name. Videos are stored as they were uploaded and streamed back with range support, so they can be skipped through. They are stored as they arrive.

The video editor is separate. `POST /api/v1/media/video/open` reads a video and returns still frames for the app to edit on. `POST /api/v1/media/video/render` then applies the trim, speed, sound, crop, colours and drawings with `ffmpeg` and returns the finished MP4, which the app uploads like any other video. It also opens animated GIFs, shows drawings for chosen times, and joins clips with `POST /api/v1/media/video/assemble`. The server needs `ffmpeg` and `ffprobe` installed.

The largest file that can be posted is set by an administrator on the dashboard (Settings) and is read from the auth service. `POST /api/v1/media/compress` makes a video, picture, sound or GIF about half the size or less, and zips other files. PDFs are reduced with Ghostscript (`gs`) when it is installed. Searching for GIFs from a provider is not part of this service; people upload their own.

### Reports and moderation

<img src="docs/assets/seq-report.svg" width="100%" alt="Sequence: report a post and take it down">

Taking a post down also removes its likes and comments, so nothing is left pointing at it.

### What is stored

```mermaid
erDiagram
    PROFILE ||--o{ POST : writes
    POST ||--o{ COMMENT : has
    POST ||--o{ LIKE : receives
    PROFILE ||--o{ FOLLOW : follows
    PROFILE ||--o{ REVIEW : receives
    POST ||--o{ REPORT : reported
```

| Collection | Holds | Rules |
|---|---|---|
| `profiles` | The details of a person's public profile | One per person |
| `posts` | Words, pictures or video, a background, and `kind`: `UPDATE`, `REPOST` or `QUOTE` | Newest first, 20 a page |
| `comments` | Text and an optional picture, with `parentId` and `rootId` for replies | 20 a page, replies per thread |
| `likes` | One reaction per person and post | Choosing again replaces it |
| `comment_likes` | One per person and comment | Idempotent |
| `bookmarks` | A saved post | One per person and post |
| `follows` | Who follows whom | Nobody can follow themselves |
| `reviews` | A rating from 1 to 5 stars | Nobody can review themselves |
| `reports` | A post and a reason | Staff dismiss them or remove the post |

## <img src="docs/assets/icons/rocket.svg" width="22" height="22" alt="">&nbsp;Getting started

To run the whole platform at once, start with the [root repository](https://github.com/peacemakerbill/brightforth). The steps below run this service by itself.

### 1. Install the requirements

- JDK 21 (`java -version` should say 21)
- MongoDB 7 or 8, as a replica set
- Git

Maven is not needed. The wrapper (`./mvnw`) downloads it.

### 2. Start MongoDB

Brightforth needs MongoDB running as a replica set (a single node is fine). If you do not have one, Docker is the quickest way:

```bash
docker run -d --name brightforth-mongo -p 27017:27017 -v brightforth-mongo:/data/db mongo:8 --replSet rs0
sleep 5
docker exec brightforth-mongo mongosh --quiet --eval 'rs.initiate()'
```

If you already run `mongod` yourself, add `replication: { replSetName: rs0 }` to `/etc/mongod.conf`, restart it and run `mongosh --eval 'rs.initiate()'` once.

### 3. Create the keys

```bash
git clone https://github.com/peacemakerbill/brightforth-social-service.git
cd brightforth-social-service
cp .env.example .env
```

Copy `JWT_PUBLIC_KEY` and `INTERNAL_API_KEY` from the auth service's `.env`. They must be identical. If you have not created them yet, the commands are in the [auth service setup](https://github.com/peacemakerbill/brightforth-auth-service#3-create-the-keys).

### 4. Point it at your database

In `.env`, set `JWT_PUBLIC_KEY` and `INTERNAL_API_KEY` as above. `MONGODB_URI` already points at the MongoDB from step 2:

```
MONGODB_URI=mongodb://localhost:27017/brightforth_social?replicaSet=rs0&directConnection=true
```

### 5. Run it

```bash
./mvnw spring-boot:run
```

On Windows use `mvnw.cmd spring-boot:run`. Check that it is up:

```bash
curl http://localhost:9102/health
```

Then open **http://localhost:9102/console** to try the API from the browser. The same page is also served on its own at **http://localhost:9202** by `./dev.sh start` (Python's `http.server` on the console folder).

## <img src="docs/assets/icons/sliders.svg" width="22" height="22" alt="">&nbsp;Configuration

Settings are read from environment variables, or from `.env` in the project root. `.env` is git-ignored.

| Variable | Required | Default | Description |
|---|---|---|---|
| `MONGODB_URI` | yes | `mongodb://localhost:27017/brightforth_social?replicaSet=rs0&directConnection=true` | MongoDB connection string. Must be a replica set |
| `JWT_PUBLIC_KEY` | yes |  | RSA public key that verifies tokens. Base64 DER. Same value in all six services |
| `INTERNAL_API_KEY` | yes |  | Key for service-to-service calls. At least 32 characters. Same value in all six services |
| `SERVER_PORT` | no | `9102` | HTTP port |
| `ALLOWED_ORIGINS` | production | `http://localhost:*,http://127.0.0.1:*` | Origins allowed by CORS, comma separated |
| `CONSOLE_ENABLED` | no | `true` | Serves the test console at `/console`. **Set to `false` in production** |
| `AUTH_SERVICE_URL` | production | `http://localhost:9101` | Base URL of the auth service, polled for logged-out sessions |

### File storage

Files are kept in a folder you choose, and the same settings work in every Brightforth service. Each service adds its own folder name, so with the defaults this service writes to `~/MyProjects/file-storage/BrightForth/social`. To use a NAS, mount the share on the machine first, then set `STORAGE_MODE=NETWORK` and the mount path. The service never mounts anything itself, and with `STORAGE_NETWORK_REQUIRE_MOUNT=true` it refuses to write when the share is not mounted, so a dropped share cannot quietly fill the local disk.

| Variable | Required | Default | Description |
|---|---|---|---|
| `STORAGE_MODE` | no | `LOCAL` | `LOCAL` for a folder on this machine, `NETWORK` for a mounted share |
| `STORAGE_ROOT` | no | `~/MyProjects/file-storage/BrightForth` | The shared folder in `LOCAL` mode |
| `STORAGE_NETWORK_MOUNT_PATH` | in `NETWORK` mode |  | Where the share is mounted, for example `/mnt/nas` |
| `STORAGE_NETWORK_DIRECTORY` | no | `BrightForth` | The folder inside the share |
| `STORAGE_NETWORK_REQUIRE_MOUNT` | no | `true` | Refuse to write unless the mount path really is a network share |
| `STORAGE_NETWORK_PROTOCOL` | no | `SMB` | Only used in the message shown when the share is missing |
| `STORAGE_ALLOWED_ROOTS` | no | the two folders above | Folders an administrator may choose in the console, separated by commas |

An administrator can also change the folder from the **Storage** tab of the console. The tab has a folder picker and a Test button that creates the folder and writes a small file before anything is saved. A folder chosen there wins over `.env` until **Reset to .env** is pressed. Files saved in an earlier folder are still found after a change, so moving storage never loses a file.


## <img src="docs/assets/icons/route.svg" width="22" height="22" alt="">&nbsp;API

All `/api/v1` endpoints expect `Authorization: Bearer <access token>` unless they are part of signing in. `/internal` endpoints are for other Brightforth services and must not be exposed to the internet.

The endpoints you will use most:

| Method | Path | Purpose |
|---|---|---|
| `GET` | `/api/v1/feed` | Latest posts, 20 per page |
| `POST` | `/api/v1/posts` | Publish a post, or a quote of one |
| `POST` | `/api/v1/posts/{id}/repost` | Repost as it is |
| `PUT` | `/api/v1/posts/{id}/reaction/{type}` | React to a post |
| `PUT` | `/api/v1/posts/{id}/bookmark` | Save a post |
| `GET` | `/api/v1/posts/{id}/comments` | The first comments, `sort=top`, `new` or `old` |
| `POST` | `/api/v1/posts/{id}/comments` | Comment, or reply with `parentId` |
| `POST` | `/api/v1/media` | Upload a picture, GIF or video |
| `GET` | `/api/v1/profiles/{userId}` | Read a profile |
| `PUT` | `/api/v1/follows/{userId}` | Follow someone |

All 49 routes are in [docs/api.md](docs/api.md), with who may call each one and the fields of its request body. Each can also be tried from the **All endpoints** tab of the [console](#the-console-and-postman), and a Postman collection with a request for every route is in [`postman/`](postman/).

## <img src="docs/assets/icons/monitor.svg" width="22" height="22" alt="">&nbsp;The console and Postman

There are two ways to try this service without the app.

### The console

The console is a small web page that talks to the service the way the app does. `./dev.sh start` serves it on its own at **http://localhost:9202**, and the service serves the same files at **http://localhost:9102/console** unless `CONSOLE_ENABLED=false`. It is for development only. Do not publish it.

**Signing in and signing up.** Every step is its own page with its own address, the same steps as the app: sign in (`#/signin`), create account in two steps (`#/signup`, then `#/signup/details`), check your email (`#/sent`), forgot password (`#/forgot`), set a new password with the 6 digit code (`#/reset`), resend the activation link (`#/resend`) and the second step for accounts that use an authenticator app, an OTP or a prompt (`#/verify`). The sign in page also offers a passkey. Google, GitHub and Facebook appear under sign in and under create account with their own logos, which follow the light or dark look. A provider works when its client ID and secret are in the auth service `.env` and the administrator has switched it on. Until then pressing it explains what is missing. Signing in with a provider for the first time creates the account, so it is also the way to sign up. If the auth service on port 9101 is not running, the page says so.

**Appearance.** The palette button in the top bar opens the same choices as the app: light, dark or the device setting, four styles (Gallery, Ledger, Stream and Network, each with a light and a dark version), eight fonts and four text sizes. The change applies at once and is remembered by the browser for that console's address, so each console on its own port keeps its own choice. Fonts are loaded from Google Fonts when chosen; without a connection a system font is used.

**Tabs.** Feed, My public profile, People, Reviews, Bookmarks, Suggested people and Report. Moderators and administrators also see Reports and Storage.

**All endpoints.** The last tab, under the Developer heading, lists every route of this service (49 in all), grouped by area and searchable. Each route shows who may call it, then a form with its path values, query parameters, a sample JSON body or a file picker, and a Send button. The answer appears under the form and in the traffic panel on the right. Deleting and money-moving routes ask first. Routes that need the internal API key have a field for it. Nothing is saved in the page; the list is generated from the controllers when the console is built.

### Postman

[`postman/Brightforth-Social.postman_collection.json`](postman/Brightforth-Social.postman_collection.json) holds a request for every route of the service, in folders that follow the paths. Import it, then:

1. Open the collection variables. Set `email` and `password` to an account that exists. `baseUrl` is `http://localhost:9102` and `authUrl` is `http://localhost:9101`.
2. Run **Login (run this first)**. Its test script stores `token` and `userId` for the other requests.
3. Call anything. A request's description says who may call it. Admin requests need an account with that role.

Path values such as `{{postId}}` are collection variables too: fill them in from earlier answers. Keep `internalApiKey` in your own copy of the collection and never commit it.

## <img src="docs/assets/icons/folder.svg" width="22" height="22" alt="">&nbsp;Project layout

```text
src/main/java/com/brightforth/social/
├── controllers/     HTTP endpoints
├── services/        business logic
├── models/          MongoDB documents, with enums in models/enums/
├── repositories/    database access
├── dto/             request and response types
├── clients/         calls to other services
├── config/          Spring configuration
├── security/        token checks and access rules
├── exceptions/      error types and handlers
├── events/          application events
└── utils/           stateless helpers
```

A package appears only when the service has something to put in it.

- Write operations take the user ID from the verified token. It is never read from the request body.

## <img src="docs/assets/icons/flask.svg" width="22" height="22" alt="">&nbsp;Testing

```bash
./mvnw verify
```

This is the same command CI runs on every push and pull request. This service has no automated tests yet, so the build verifies compilation and packaging.

## <img src="docs/assets/icons/cloud.svg" width="22" height="22" alt="">&nbsp;Deployment

### Docker

```bash
docker build -t brightforth-social-service .
cp deploy/env/production.env.example production.env   # fill this in, do not commit it
docker run -d --name brightforth-social-service --restart unless-stopped \
  --env-file production.env -p 127.0.0.1:9102:9102 brightforth-social-service
```

The port is bound to `127.0.0.1` on purpose. Put a reverse proxy with TLS in front of it. The [root repository](https://github.com/peacemakerbill/brightforth#deploying-to-a-server) has a complete walkthrough for running all services on one server.

### Hosting platforms

Starting configurations are included. They have not all been exercised against the live platforms, so read them before you rely on them.

| Platform | File | Command or step |
|---|---|---|
| Render | [`deploy/render.yaml`](deploy/render.yaml) | New Blueprint, with blueprint path `deploy/render.yaml` |
| Fly.io | [`deploy/fly.toml`](deploy/fly.toml) | `fly deploy -c deploy/fly.toml` |
| Railway | [`deploy/railway.json`](deploy/railway.json) | Set the config file path to `deploy/railway.json` |
| Coolify or a VPS | [`deploy/docker-compose.coolify.yml`](deploy/docker-compose.coolify.yml) | Fill in `deploy/env/production.env`, then `docker compose -f deploy/docker-compose.coolify.yml up -d --build` |

### Before going live

- [ ] New keys and secrets, none reused from development
- [ ] `ALLOWED_ORIGINS` set to your real frontend address
- [ ] `CONSOLE_ENABLED=false`
- [ ] `/internal/**` blocked at the proxy
- [ ] MongoDB has authentication enabled and is backed up

## <img src="docs/assets/icons/bug.svg" width="22" height="22" alt="">&nbsp;Troubleshooting

| Problem | What to check |
|---|---|
| `401` on every request | The token has expired, or `JWT_PUBLIC_KEY` does not match the key pair the auth service signs with |
| CORS error in the browser | Add the frontend origin to `ALLOWED_ORIGINS` and restart |
| Port 9102 already in use | Find the process with `lsof -i :9102`, or set `SERVER_PORT` |

## <img src="docs/assets/icons/link.svg" width="22" height="22" alt="">&nbsp;Other repositories

| Repository | Contents |
|---|---|
| [brightforth](https://github.com/peacemakerbill/brightforth) | Start here: architecture, local setup, production deployment |
| [brightforth-auth-service](https://github.com/peacemakerbill/brightforth-auth-service) | Accounts, sign-in, 2FA, passkeys, KYC, roles |
| **brightforth-social-service** (this repository) | Profiles, feed, follows, reviews, reports |
| [brightforth-messenger-service](https://github.com/peacemakerbill/brightforth-messenger-service) | Chats, groups, statuses, files, voice and video calls |
| [brightforth-funding-service](https://github.com/peacemakerbill/brightforth-funding-service) | Campaigns, contributions, milestone releases, refunds |
| [brightforth-wallet-service](https://github.com/peacemakerbill/brightforth-wallet-service) | Double-entry ledger, M-Pesa deposits, withdrawals |
| [brightforth-ai-service](https://github.com/peacemakerbill/brightforth-ai-service) | Campaign coach, translation, scam screening |
| [brightforth-flutter-frontend](https://github.com/peacemakerbill/brightforth-flutter-frontend) | The app, for web, Android, iOS and desktop |

---

Built in Nairobi by [Bill Graham Peacemaker](https://github.com/peacemakerbill).
