# brightforth-social-service

Profiles, feed, posts, likes, comments, followers, reviews and reports.

Part of [Brightforth](https://github.com/peacemakerbill/brightforth). Java 21, Spring Boot 4.2.0, MongoDB.

## Run

1. Start MongoDB from the `brightforth` repo: `docker compose up -d`
2. `cp .env.example .env` and fill it in (the install script already does this)
3. `./mvnw spring-boot:run`

Health check: `http://localhost:9102/health`

## Console, Postman and deployment

- **Console:** start the service and open http://localhost:9102/console
- **Postman:** import `postman/Brightforth-Social.postman_collection.json`
- **Deploy:** see [`deploy/README.md`](deploy/README.md)
