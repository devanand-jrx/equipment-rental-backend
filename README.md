# equipment-rental-backend

Backend for a local equipment rental business: customers reserve quantities of cameras, tripods, projectors and other equipment for a range of dates.

Spring Boot 3.4.0 · Java 21 · H2 (in-memory, PostgreSQL mode) · Flyway

## Run

```bash
mvn spring-boot:run          # http://localhost:8080
```

## Test

```bash
mvn test
```

## Error format

Every error response has the same JSON shape:

```json
{ "timestamp": "...", "status": 400, "code": "VALIDATION_FAILED", "message": "...", "path": "/...",
  "fieldErrors": [ { "field": "phone", "message": "must be 10 digits" } ] }
```

## Pull requests

| # | Problem | PR |
|---|---------|----|
| 1 | Equipment and Rental API | |
| 2 | Rental Search | |
| 3 | Overlapping Reservation Limits | |
| 4 | Cancellation and Rental Revenue Report | |
