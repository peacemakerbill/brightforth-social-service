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

## MediaController

| Method | Path |
|---|---|
| `POST` | `/api/v1/media` |
| `GET` | `/api/v1/media/{id}` |

## SocialController

| Method | Path |
|---|---|
| `GET` | `/api/v1/profiles/{userId}` |
| `PUT` | `/api/v1/profiles/me` |
| `GET` | `/api/v1/feed` |
| `GET` | `/api/v1/users/{userId}/posts` |
| `GET` | `/api/v1/posts/{id}` |
| `POST` | `/api/v1/posts` |
| `POST` | `/api/v1/posts/{id}/repost` |
| `DELETE` | `/api/v1/posts/{id}/repost` |
| `PUT` | `/api/v1/posts/{id}` |
| `DELETE` | `/api/v1/posts/{id}` |
| `PUT` | `/api/v1/posts/{id}/like` |
| `PUT` | `/api/v1/posts/{id}/reaction/{type}` |
| `DELETE` | `/api/v1/posts/{id}/like` |
| `PUT` | `/api/v1/posts/{id}/bookmark` |
| `DELETE` | `/api/v1/posts/{id}/bookmark` |
| `GET` | `/api/v1/bookmarks` |
| `GET` | `/api/v1/posts/{id}/comments` |
| `GET` | `/api/v1/comments/{id}/replies` |
| `POST` | `/api/v1/posts/{id}/comments` |
| `PUT` | `/api/v1/comments/{id}` |
| `DELETE` | `/api/v1/posts/{id}/comments/{commentId}` |
| `PUT` | `/api/v1/comments/{id}/like` |
| `DELETE` | `/api/v1/comments/{id}/like` |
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
