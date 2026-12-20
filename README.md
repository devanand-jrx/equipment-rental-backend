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

## API

| Method | Path | What |
|---|---|---|
| `POST` | `/api/equipment` | Create an equipment type: `name`, `dailyRate`, `totalQuantity`, `active` |
| `PUT` | `/api/equipment/{id}` | Update an equipment type |
| `GET` | `/api/equipment`, `/api/equipment/{id}` | List or read equipment types |
| `POST` | `/api/rentals` | Reserve equipment: `customerName`, `customerPhone`, `startDate`, `endDate` (both inclusive), `items[{equipmentId, quantity}]`. Rejected whole with 409 `INSUFFICIENT_STOCK` if any item would exceed its stock on any day |
| `GET` | `/api/rentals?status=&phone=&from=&to=&size=&cursor=` | Search rentals; every filter is optional. A rental matches `from`–`to` if any rental day falls in it. Ordered by start date, then id; pass `nextCursor` back as `cursor` for the next page |
| `GET` | `/api/rentals/{id}` | Read a rental with its lines and charge |
| `POST` | `/api/rentals/{id}/cancel` | Cancel before the start date (IST). Frees its stock on every rental day; repeating it changes nothing. 409 `RENTAL_STARTED` once the start date has begun |
| `GET` | `/api/reports/daily-revenue?date=YYYY-MM-DD` | Quantity reserved and revenue per equipment type for one rental day, plus the total; cancelled rentals excluded, captured daily rates used |

Dates are calendar dates in Indian Standard Time (`2027-01-10`). Money is exact to the paisa.

```bash
curl -X POST localhost:8080/api/equipment -H 'Content-Type: application/json' \
  -d '{"name":"Tripod","dailyRate":150.00,"totalQuantity":10,"active":true}'
curl -X POST localhost:8080/api/rentals -H 'Content-Type: application/json' \
  -d '{"customerName":"Meera","customerPhone":"9847012345","startDate":"2027-01-10","endDate":"2027-01-12","items":[{"equipmentId":1,"quantity":2}]}'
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
| 1 | Equipment and Rental API | [#1](../../pull/1) |
| 2 | Rental Search | [#2](../../pull/2) |
| 3 | Overlapping Reservation Limits | [#3](../../pull/3) |
| 4 | Cancellation and Rental Revenue Report | [#4](../../pull/4) |
