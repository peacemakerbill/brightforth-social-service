# Social Service: all routes

49 routes, read from the controllers of this service. The same list is in the Postman collection in [`postman/`](../postman/) and, with a request form for each route, in the **All endpoints** tab of the console at `http://localhost:9102/console`.

How to read the tables:

- **Access** says who may call the route. *Public* needs no sign-in. *Signed in* needs a bearer token from the auth service. A role name (for example `ADMIN` or `MODERATOR`) needs a token that carries it. *Internal* is for other Brightforth services and needs the `X-Internal-Api-Key` header.
- **Body** lists the top-level fields of a JSON request. Routes that take a file use `multipart/form-data` and say so.
- A path part in braces, such as `{userId}`, is replaced by an id. A query parameter shows its default in brackets, and optional ones say so.

## Contents

- [Admin posts](#admin-posts) (1)
- [Admin reports](#admin-reports) (2)
- [Admin storage settings](#admin-storage-settings) (6)
- [Bookmarks](#bookmarks) (1)
- [Comments](#comments) (4)
- [Feed](#feed) (1)
- [Follows](#follows) (5)
- [Health](#health) (1)
- [Internal (service to service)](#internal-service-to-service) (1)
- [Media](#media) (8)
- [People](#people) (2)
- [Posts](#posts) (14)
- [Privacy](#privacy) (1)
- [Profiles](#profiles) (4)
- [Reports](#reports) (1)
- [Reviews](#reviews) (2)
- [Users](#users) (1)

## Admin posts

| Method | Path | Access | What it does | Body |
|---|---|---|---|---|
| `DELETE` | `/api/v1/admin/posts/{id}` | MODERATOR or ADMIN | Take down. |  |

## Admin reports

| Method | Path | Access | What it does | Body |
|---|---|---|---|---|
| `GET` | `/api/v1/admin/reports` | MODERATOR or ADMIN | Reports. |  |
| `DELETE` | `/api/v1/admin/reports/{id}` | MODERATOR or ADMIN | Dismiss report. |  |

## Admin storage settings

| Method | Path | Access | What it does | Body |
|---|---|---|---|---|
| `GET` | `/api/v1/admin/storage-settings` | ADMIN | View. |  |
| `DELETE` | `/api/v1/admin/storage-settings/attachments` | ADMIN | Reset. |  |
| `PUT` | `/api/v1/admin/storage-settings/attachments` | ADMIN | Save. |  |
| `POST` | `/api/v1/admin/storage-settings/attachments/check` | ADMIN | Tries the settings without saving them. |  |
| `GET` | `/api/v1/admin/storage-settings/browse` | ADMIN | The folders inside path. Query `path` (optional). |  |
| `POST` | `/api/v1/admin/storage-settings/folders` | ADMIN | Makes a folder from the picker and returns it, ready to open. |  |

## Bookmarks

| Method | Path | Access | What it does | Body |
|---|---|---|---|---|
| `GET` | `/api/v1/bookmarks` | signed in | The posts this person saved, the most recently saved first. Query `page` [0] (optional). |  |

## Comments

| Method | Path | Access | What it does | Body |
|---|---|---|---|---|
| `PUT` | `/api/v1/comments/{id}` | signed in | Edit comment. | `text` |
| `DELETE` | `/api/v1/comments/{id}/like` | signed in | Unlike comment. |  |
| `PUT` | `/api/v1/comments/{id}/like` | signed in | Like comment. |  |
| `GET` | `/api/v1/comments/{id}/replies` | signed in | Every reply in the thread that starts at this comment, oldest first. |  |

## Feed

| Method | Path | Access | What it does | Body |
|---|---|---|---|---|
| `GET` | `/api/v1/feed` | signed in | Everyone's posts, or with scope=following only the posts of people you follow and your own. Query `page` [0] (optional). Query `scope` [all] (optional). |  |

## Follows

| Method | Path | Access | What it does | Body |
|---|---|---|---|---|
| `GET` | `/api/v1/follows/me/followers` | signed in | My followers. |  |
| `GET` | `/api/v1/follows/me/following` | signed in | My following. |  |
| `DELETE` | `/api/v1/follows/{userId}` | signed in | Unfollow. |  |
| `PUT` | `/api/v1/follows/{userId}` | signed in | Follow. |  |
| `GET` | `/api/v1/follows/{userId}/status` | signed in | Follow status. |  |

## Health

| Method | Path | Access | What it does | Body |
|---|---|---|---|---|
| `GET` | `/health` | public | Health. |  |

## Internal (service to service)

| Method | Path | Access | What it does | Body |
|---|---|---|---|---|
| `POST` | `/internal/profiles/pictures` | internal | Takes {"ids": [...]}. | `ids` |

## Media

| Method | Path | Access | What it does | Body |
|---|---|---|---|---|
| `POST` | `/api/v1/media` | signed in | Upload. | multipart: `file` |
| `GET` | `/api/v1/media/{id}` | public | View. |  |
| `POST` | `/api/v1/media/compress` | signed in | Make a file smaller. | multipart: `file`, `target` |
| `POST` | `/api/v1/media/video/assemble` | signed in | Join or cut opened videos. | multipart: `parts` as `job:start:end;...` |
| `GET` | `/api/v1/media/video/{job}/sound` | public | Preview sound of an opened video. | `backwards` |
| `GET`, `POST` | `/api/v1/media/video/{job}/music` | read public, upload signed in | Preview music. | multipart: `file` |
| `POST` | `/api/v1/media/video/open` | signed in | Read a video for editing. | multipart: `file` |
| `POST` | `/api/v1/media/video/render` | signed in | Render the edited video. | multipart: `job`, `start`, `end`, `speed`, `overlay`, `music`, `layers`, `times`, `gif` |

## People

| Method | Path | Access | What it does | Body |
|---|---|---|---|---|
| `GET` | `/api/v1/people/cards` | signed in | The name, username, pictures, headline and follower count of up to 60 people, for lists the app already has ids for. Query `ids`. |  |
| `GET` | `/api/v1/people/suggested` | signed in | People on Brightforth: everyone except you, the people closest to you first (same city, then region, then country). Query `limit` [12] (optional). Query `offset` [0] (optional). |  |

## Posts

| Method | Path | Access | What it does | Body |
|---|---|---|---|---|
| `POST` | `/api/v1/posts` | signed in | A new post, a share of another post (repostOf with no words or pictures), or a share with words added (a quote). | `text`, `media`, `background`, `repostOf` |
| `DELETE` | `/api/v1/posts/{id}` | signed in | Delete. |  |
| `GET` | `/api/v1/posts/{id}` | signed in | One. |  |
| `PUT` | `/api/v1/posts/{id}` | signed in | Edit. | `text` |
| `DELETE` | `/api/v1/posts/{id}/bookmark` | signed in | Unbookmark. |  |
| `PUT` | `/api/v1/posts/{id}/bookmark` | signed in | Bookmark. |  |
| `GET` | `/api/v1/posts/{id}/comments` | signed in | The first comments on a post. Query `sort` [top] (optional). Query `page` [0] (optional). |  |
| `POST` | `/api/v1/posts/{id}/comments` | signed in | Add comment. | `text`, `parentId`, `media` |
| `DELETE` | `/api/v1/posts/{id}/comments/{commentId}` | signed in | The person who wrote the comment, or the author of the post it is on, can remove it. |  |
| `DELETE` | `/api/v1/posts/{id}/like` | signed in | Unlike. |  |
| `PUT` | `/api/v1/posts/{id}/like` | signed in | Like. |  |
| `PUT` | `/api/v1/posts/{id}/reaction/{type}` | signed in | Reaction. |  |
| `DELETE` | `/api/v1/posts/{id}/repost` | signed in | Undo repost. |  |
| `POST` | `/api/v1/posts/{id}/repost` | signed in | Shares a post as it is. |  |

## Privacy

| Method | Path | Access | What it does | Body |
|---|---|---|---|---|
| `GET` | `/api/v1/privacy/export` | signed in | Export. |  |

## Profiles

| Method | Path | Access | What it does | Body |
|---|---|---|---|---|
| `GET` | `/api/v1/profiles/avatars` | signed in | The picture each of these people uses, for the ones who have set one. Query `ids`. |  |
| `PUT` | `/api/v1/profiles/me` | signed in | Save profile. | `headline`, `bio`, `location`, `avatarUrl`, `skills` |
| `PUT` | `/api/v1/profiles/me/cover` | signed in | Sets or clears the wide picture across the top of the caller's profile. | `coverUrl` |
| `GET` | `/api/v1/profiles/{userId}` | signed in | Profile. |  |

## Reports

| Method | Path | Access | What it does | Body |
|---|---|---|---|---|
| `POST` | `/api/v1/reports` | signed in | Report. | `targetType`, `targetId`, `reason` |

## Reviews

| Method | Path | Access | What it does | Body |
|---|---|---|---|---|
| `GET` | `/api/v1/reviews/{userId}` | signed in | Reviews. |  |
| `POST` | `/api/v1/reviews/{userId}` | signed in | Review. | `stars`, `text` |

## Users

| Method | Path | Access | What it does | Body |
|---|---|---|---|---|
| `GET` | `/api/v1/users/{userId}/posts` | signed in | Posts of. Query `page` [0] (optional). |  |
