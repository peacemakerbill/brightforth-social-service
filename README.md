<a id="top"></a>
<p align="center">
  <img src="docs/assets/banner.svg" width="100%" alt="Brightforth Social Service"/>
</p>

<div align="center">

![Java 21](https://img.shields.io/badge/Java-21-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white) ![Spring Boot 4.2](https://img.shields.io/badge/Spring_Boot-4.2-6DB33F?style=for-the-badge&logo=springboot&logoColor=white) ![MongoDB 8](https://img.shields.io/badge/MongoDB-8-47A248?style=for-the-badge&logo=mongodb&logoColor=white) ![Docker ready](https://img.shields.io/badge/Docker-ready-2496ED?style=for-the-badge&logo=docker&logoColor=white)

![Port 9102](https://img.shields.io/badge/Port-9102-FF5A36?style=flat-square) ![Console built in](https://img.shields.io/badge/Console-built_in-101014?style=flat-square) ![Postman collection](https://img.shields.io/badge/Postman-collection-FF6C37?style=flat-square&logo=postman&logoColor=white) ![Auth JWT](https://img.shields.io/badge/Auth-JWT-2A2A33?style=flat-square&logo=jsonwebtokens&logoColor=white)

[Quick start](#quick-start)  ·  [Console](#console)  ·  [API reference](#api-reference)  ·  [Configuration](#configuration)  ·  [Deployment](#deployment)

</div>

<img src="docs/assets/divider.svg" width="100%" alt=""/>

## Project structure

The code follows MVC, under `src/main/java/com/brightforth/social/`:

| Package | What goes in it |
|---|---|
| `controllers` | HTTP endpoints. They read the request, call a service or model and return the response |
| `models` | Data stored in MongoDB |
| `config` | Spring configuration |
| `security` | Authentication, tokens and access checks |

## <img src="docs/assets/icons/target.svg" width="30" height="30" align="top" alt=""/> At a glance

The community layer. People share ideas and progress, follow each other, react, comment, leave reviews and flag anything that looks wrong.

|  |  |
|---|---|
| **Port** | `9102` |
| **Console** | `http://localhost:9102/console` |
| **Health** | `http://localhost:9102/health` |
| **Database** | MongoDB, database `brightforth_social` |
| **Stack** | Java 21, Spring Boot 4.2, Spring Security, jjwt 0.12.6 |


<img src="docs/assets/divider.svg" width="100%" alt=""/>

## <img src="docs/assets/icons/bolt.svg" width="30" height="30" align="top" alt=""/> Features

| Feature | Details |
|---|---|
| **Posts** | Updates, ideas, milestones and thank-you notes, up to 10,000 characters |
| **Likes** | One per person per post, enforced by a unique index |
| **Comments** | Threaded under each post, oldest first |
| **Follows** | Follow and unfollow, with follower and following counts |
| **Reviews** | One to five stars, one review per author and subject, no self reviews |
| **Public profiles** | Headline, bio, location, avatar link and skills |
| **Reports** | Users flag content, admins read the queue |


<img src="docs/assets/divider.svg" width="100%" alt=""/>

## <img src="docs/assets/icons/route.svg" width="30" height="30" align="top" alt=""/> How it works

<img src="docs/assets/flow.svg" width="100%" alt="The life of a post"/>

```mermaid
erDiagram
    USER ||--o{ POST : writes
    POST ||--o{ LIKE : receives
    POST ||--o{ COMMENT : receives
    USER ||--o{ FOLLOW : makes
    USER ||--o{ REVIEW : receives
    USER ||--o{ REPORT : files
```

<img src="docs/assets/divider.svg" width="100%" alt=""/>

## <img src="docs/assets/icons/layers.svg" width="30" height="30" align="top" alt=""/> Architecture

This service is the highlighted node.

<img src="docs/assets/platform.svg" width="100%" alt="The Brightforth platform with the Social Service highlighted"/>

<img src="docs/assets/divider.svg" width="100%" alt=""/>

## <img src="docs/assets/icons/rocket.svg" width="30" height="30" align="top" alt=""/> Quick start

**You need:** Java 21, MongoDB on your machine running as a replica set on port 27017, and the [brightforth](https://github.com/peacemakerbill/brightforth) repository cloned next to this one. LiveKit for calls runs in Docker from that repository.

```bash
# 1. Clone
git clone git@github.com:peacemakerbill/brightforth-social-service.git
cd brightforth-social-service

# 2. Make sure MongoDB is running
sudo systemctl start mongod

# 3. Create your .env and fill it in
cp .env.example .env

# 4. Run
./mvnw spring-boot:run
```

To start all six services together instead:

```bash
cd ../brightforth && ./dev.sh start && ./dev.sh status
```

<img src="docs/assets/divider.svg" width="100%" alt=""/>

## <img src="docs/assets/icons/monitor.svg" width="30" height="30" align="top" alt=""/> Console

Every Brightforth service ships with its own browser console. Start the service and open **http://localhost:9102/console**. It does what the app does for this service, and shows each API request and response as it happens.

<img src="docs/assets/console.png" width="100%" alt="The Social Service console, shown with sample data"/>

<p align="center"><sub>The social console, shown with sample data.</sub></p>

<img src="docs/assets/divider.svg" width="100%" alt=""/>

## <img src="docs/assets/icons/sliders.svg" width="30" height="30" align="top" alt=""/> Configuration

Values are read from the environment or from a `.env` file in the project root. `.env` is git-ignored.

| Variable | Purpose |
|---|---|
| `SERVER_PORT` | HTTP port of the service |
| `MONGODB_URI` | MongoDB connection string. Must point at a replica set |
| `JWT_PUBLIC_KEY` | RSA public key that verifies tokens (Base64 DER). Identical in all six services |
| `INTERNAL_API_KEY` | Key for service to service calls, 32+ characters. Identical in all six services |
| `ALLOWED_ORIGINS` | Browser origins allowed by CORS, comma separated |
| `CONSOLE_ENABLED` | Serves the browser console at `/console`. Defaults to `true`, set `false` in production |


<img src="docs/assets/divider.svg" width="100%" alt=""/>

## <img src="docs/assets/icons/route.svg" width="30" height="30" align="top" alt=""/> API reference

| Method | Path | What it does | Access |
|---|---|---|---|
| `GET` | `/health` | Health check | Public |
| `GET` | `/api/v1/feed?page=0` | Feed | Signed in |
| `POST` | `/api/v1/posts` | Create post | Signed in |
| `PUT` | `/api/v1/posts/{postId}/like` | Like post | Signed in |
| `DELETE` | `/api/v1/posts/{postId}/like` | Unlike post | Signed in |
| `GET` | `/api/v1/posts/{postId}/comments` | List comments | Signed in |
| `POST` | `/api/v1/posts/{postId}/comments` | Add comment | Signed in |
| `DELETE` | `/api/v1/posts/{postId}` | Delete post | Signed in |
| `GET` | `/api/v1/profiles/{userId}` | Get a profile | Signed in |
| `PUT` | `/api/v1/profiles/me` | Update my public profile | Signed in |
| `PUT` | `/api/v1/follows/{otherUserId}` | Follow | Signed in |
| `DELETE` | `/api/v1/follows/{otherUserId}` | Unfollow | Signed in |
| `GET` | `/api/v1/reviews/{otherUserId}` | Reviews of a user | Signed in |
| `POST` | `/api/v1/reviews/{otherUserId}` | Review a user | Signed in |
| `POST` | `/api/v1/reports` | Report | Signed in |
| `GET` | `/api/v1/admin/reports` | reports | Admin |

Example:

```bash
curl -X POST "http://localhost:9102/api/v1/posts" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{"text": "Hello Brightforth", "kind": "UPDATE", "media": []}'
```

Errors come back as JSON with a readable message:

```json
{ "message": "What went wrong" }
```

<img src="docs/assets/divider.svg" width="100%" alt=""/>

## <img src="docs/assets/icons/flask.svg" width="30" height="30" align="top" alt=""/> Testing with Postman

1. Import `postman/Brightforth-Social.postman_collection.json`
2. Set the `email` and `password` collection variables
3. Run **Login (run this first)**. The token is stored for every other request
4. Admin requests need you to log in with an admin account

<img src="docs/assets/divider.svg" width="100%" alt=""/>

## <img src="docs/assets/icons/database.svg" width="30" height="30" align="top" alt=""/> Data model

| Collection | Contents |
|---|---|
| `profiles` | Public profile, keyed by user id |
| `posts` | Text, kind, media links, author |
| `likes` | Unique on post and user |
| `comments` | Text, post, author |
| `follows` | Unique on follower and followee |
| `reviews` | Unique on author and subject |
| `reports` | Target, reason, reporter |


<img src="docs/assets/divider.svg" width="100%" alt=""/>

## <img src="docs/assets/icons/shield.svg" width="30" height="30" align="top" alt=""/> Security

- The author of every write is taken from the verified JWT, never from the request body.
- Only the author can delete a post.
- The reports queue is admin only.

<img src="docs/assets/divider.svg" width="100%" alt=""/>

## <img src="docs/assets/icons/cloud.svg" width="30" height="30" align="top" alt=""/> Deployment

A `Dockerfile` is in the root and platform configs are in [`deploy/`](deploy/README.md) for Render, Fly.io, Railway and Coolify. They are starting points and have not been run against those platforms yet.

```bash
docker build -t brightforth-social-service .
docker run --rm -p 9102:9102 --env-file .env --network host brightforth-social-service
```

<img src="docs/assets/divider.svg" width="100%" alt=""/>

## <img src="docs/assets/icons/folder.svg" width="30" height="30" align="top" alt=""/> Project structure

```text
brightforth-social-service
├── src/main/java/com/brightforth/social
│   ├── config/          security, JWT filter, errors, console endpoint
│   └── ...              controllers, documents and domain logic
├── src/main/resources
│   └── application.yml
├── console/             browser console (HTML, CSS, JS)
├── postman/             Postman collection
├── deploy/              Render, Fly.io, Railway, Coolify
├── docs/assets/         images used by this README
├── Dockerfile
├── .env.example
└── pom.xml
```

<img src="docs/assets/divider.svg" width="100%" alt=""/>

## <img src="docs/assets/icons/bug.svg" width="30" height="30" align="top" alt=""/> Troubleshooting

| Symptom | What to check |
|---|---|
| Service exits on startup | `.env` exists and `JWT_PUBLIC_KEY` and `INTERNAL_API_KEY` are filled in. Read the last lines of the log |
| Cannot connect to MongoDB | `systemctl status mongod` shows it running, and `mongosh --eval "rs.status().ok"` prints `1` |
| 401 on every request | The token expired (15 minutes, clients refresh it), or `JWT_PUBLIC_KEY` differs from the auth service |
| CORS error in the browser | Your frontend origin is listed in `ALLOWED_ORIGINS` |
| Port already in use | Find the process with `lsof -i :9102`, or set `SERVER_PORT` |


<img src="docs/assets/divider.svg" width="100%" alt=""/>

## <img src="docs/assets/icons/map.svg" width="30" height="30" align="top" alt=""/> Roadmap

Brightforth is an early version. Not built yet in this service:

- [ ] Ranked feed
- [ ] Stories and reels
- [ ] Media uploads
- [ ] Notifications
- [ ] Blocking and muting

<img src="docs/assets/divider.svg" width="100%" alt=""/>

## <img src="docs/assets/icons/link.svg" width="30" height="30" align="top" alt=""/> The Brightforth family

| Repository | What lives there |
|---|---|
| [brightforth](https://github.com/peacemakerbill/brightforth) | Docs, Docker Compose and the dev script |
| [brightforth-auth-service](https://github.com/peacemakerbill/brightforth-auth-service) | Accounts, profiles, KYC |
| **brightforth-social-service** (you are here) | Feed, follows, reviews |
| [brightforth-messenger-service](https://github.com/peacemakerbill/brightforth-messenger-service) | Chat, calls, meetings |
| [brightforth-funding-service](https://github.com/peacemakerbill/brightforth-funding-service) | Campaigns, escrow, milestones |
| [brightforth-wallet-service](https://github.com/peacemakerbill/brightforth-wallet-service) | Ledger, M-Pesa, withdrawals |
| [brightforth-ai-service](https://github.com/peacemakerbill/brightforth-ai-service) | Coach, translation, scam check |
| [brightforth-flutter-frontend](https://github.com/peacemakerbill/brightforth-flutter-frontend) | The Flutter app |


<img src="docs/assets/divider.svg" width="100%" alt=""/>

<div align="center">

**Brightforth**: your future doesn't have to look like your past.

Built in Nairobi by [Bill Graham Peacemaker](https://github.com/peacemakerbill)

[Back to top](#top)

</div>
