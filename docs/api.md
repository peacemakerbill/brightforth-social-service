# Social Service: all routes

Generated from the controllers. Request and response bodies are in the Postman collection and the source.

## ConsoleController

| Method | Path |
|---|---|
| `GET` | `/console` |
| `GET` | `/console/` |
| `GET` | `/console/{name}` |

## DataExportController

| Method | Path |
|---|---|
| `GET` | `/api/v1/privacy/export` |

## SocialController

| Method | Path |
|---|---|
| `GET` | `/api/v1/profiles/{userId}` |
| `PUT` | `/api/v1/profiles/me` |
| `GET` | `/api/v1/feed` |
| `POST` | `/api/v1/posts` |
| `DELETE` | `/api/v1/posts/{id}` |
| `PUT` | `/api/v1/posts/{id}/like` |
| `DELETE` | `/api/v1/posts/{id}/like` |
| `GET` | `/api/v1/posts/{id}/comments` |
| `POST` | `/api/v1/posts/{id}/comments` |
| `GET` | `/api/v1/follows/me/following` |
| `GET` | `/api/v1/follows/me/followers` |
| `GET` | `/api/v1/follows/{userId}/status` |
| `PUT` | `/api/v1/follows/{userId}` |
| `DELETE` | `/api/v1/follows/{userId}` |
| `GET` | `/api/v1/reviews/{userId}` |
| `POST` | `/api/v1/reviews/{userId}` |
| `POST` | `/api/v1/reports` |
| `GET` | `/api/v1/admin/reports` |
| `DELETE` | `/api/v1/admin/reports/{id}` |
| `DELETE` | `/api/v1/admin/posts/{id}` |

## WebConfig

| Method | Path |
|---|---|
| `GET` | `/health` |
