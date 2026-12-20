package in.tdb.rental.rental;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import in.tdb.rental.support.IntegrationTest;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class CreateRentalTest extends IntegrationTest {

    @Test
    void twoTripodsAt150PerDayForThreeDaysCost900() {
        long tripod = createEquipment("Tripod", "150.00", 10);

        ResponseEntity<JsonNode> created = rent(JAN_10, JAN_12, tripod, 2);

        assertThat(created.getStatusCode()).as(created.toString()).isEqualTo(HttpStatus.CREATED);
        assertThat(money(created.getBody().get("totalCharge"))).isEqualByComparingTo("900.00");
        assertThat(created.getBody().get("rentalDays").asLong()).isEqualTo(3);
        assertThat(created.getBody().get("status").asText()).isEqualTo("RESERVED");

        ResponseEntity<JsonNode> fetched = get("/api/rentals/" + created.getBody().get("id").asLong());
        assertThat(fetched.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(money(fetched.getBody().get("totalCharge"))).isEqualByComparingTo("900.00");
        JsonNode line = fetched.getBody().get("items").get(0);
        assertThat(line.get("quantity").asInt()).isEqualTo(2);
        assertThat(money(line.get("dailyRate"))).isEqualByComparingTo("150.00");
        assertThat(money(line.get("lineCharge"))).isEqualByComparingTo("900.00");
    }

    @Test
    void rentalEndingBeforeItStartsIsRejected() {
        long tripod = createEquipment("Tripod", "150.00", 10);

        ResponseEntity<JsonNode> response = rent(JAN_12, JAN_10, tripod, 1);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().get("code").asText()).isEqualTo("INVALID_DATE_RANGE");
    }

    @Test
    void oneDayRentalStartingAndEndingTheSameDayChargesOneDay() {
        long camera = createEquipment("Camera", "999.99", 3);

        ResponseEntity<JsonNode> response = rent(JAN_11, JAN_11, camera, 3);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(money(response.getBody().get("totalCharge"))).isEqualByComparingTo("2999.97");
    }

    @Test
    void chargeAddsUpEveryLineOfAMultiItemRental() {
        long tripod = createEquipment("Tripod", "150.00", 10);
        long projector = createEquipment("Projector", "1200.50", 2);

        ResponseEntity<JsonNode> response = post("/api/rentals",
                rentalBody("9847012345", JAN_10, JAN_11, List.of(line(tripod, 2), line(projector, 1))));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(money(response.getBody().get("totalCharge"))).isEqualByComparingTo("3001.00");
    }

    @Test
    void rentalKeepsTheRateCapturedAtReservationAfterThePriceChanges() {
        String name = uniqueName("Tripod");
        long tripod = post("/api/equipment", equipmentBody(name, "150.00", 10, true)).getBody().get("id").asLong();
        long rentalId = rent(JAN_10, JAN_12, tripod, 2).getBody().get("id").asLong();

        put("/api/equipment/" + tripod, equipmentBody(name, "200.00", 10, true));

        JsonNode rental = get("/api/rentals/" + rentalId).getBody();
        assertThat(money(rental.get("totalCharge"))).isEqualByComparingTo("900.00");
        assertThat(money(rental.get("items").get(0).get("dailyRate"))).isEqualByComparingTo("150.00");
    }

    @Test
    void inactiveEquipmentCannotBeRented() {
        long tripod = post("/api/equipment", equipmentBody(uniqueName("Tripod"), "150.00", 10, false))
                .getBody().get("id").asLong();

        ResponseEntity<JsonNode> response = rent(JAN_10, JAN_12, tripod, 1);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(response.getBody().get("code").asText()).isEqualTo("EQUIPMENT_INACTIVE");
    }

    @Test
    void unknownEquipmentIsRejected() {
        ResponseEntity<JsonNode> response = rent(JAN_10, JAN_12, 999_999L, 1);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(response.getBody().get("code").asText()).isEqualTo("EQUIPMENT_NOT_FOUND");
    }

    @Test
    void rentalStartingBeforeTodayInIstIsRejected() {
        long tripod = createEquipment("Tripod", "150.00", 10);
        LocalDate yesterday = NOW.toLocalDate().minusDays(1);

        ResponseEntity<JsonNode> response = rent(yesterday, JAN_10, tripod, 1);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().get("code").asText()).isEqualTo("INVALID_DATE_RANGE");
    }

    @Test
    void rentalLongerThanNinetyDaysIsRejected() {
        long tripod = createEquipment("Tripod", "150.00", 10);

        ResponseEntity<JsonNode> response = rent(JAN_10, JAN_10.plusDays(90), tripod, 1);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().get("code").asText()).isEqualTo("INVALID_DATE_RANGE");
    }

    @Test
    void sameEquipmentTwiceInOneRentalIsRejected() {
        long tripod = createEquipment("Tripod", "150.00", 10);

        ResponseEntity<JsonNode> response = post("/api/rentals",
                rentalBody("9847012345", JAN_10, JAN_12, List.of(line(tripod, 1), line(tripod, 2))));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().get("code").asText()).isEqualTo("DUPLICATE_EQUIPMENT");
    }

    @Test
    void malformedRentalReturnsFieldErrorsInTheCommonFormat() {
        long tripod = createEquipment("Tripod", "150.00", 10);
        Map<String, Object> body = rentalBody("12345", JAN_10, JAN_12, List.of(line(tripod, 0)));
        body.put("customerName", " ");

        ResponseEntity<JsonNode> response = post("/api/rentals", body);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().get("code").asText()).isEqualTo("VALIDATION_FAILED");
        assertThat(response.getBody().get("fieldErrors").findValuesAsText("field"))
                .contains("customerName", "customerPhone", "items[0].quantity");
    }

    @Test
    void rentalWithoutItemsIsRejected() {
        ResponseEntity<JsonNode> response = post("/api/rentals", rentalBody("9847012345", JAN_10, JAN_12, List.of()));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().get("fieldErrors").findValuesAsText("field")).contains("items");
    }

    @Test
    void unparseableDateIsAMalformedRequest() {
        Map<String, Object> body = rentalBody("9847012345", JAN_10, JAN_12, List.of(line(1, 1)));
        body.put("startDate", "10-01-2027");

        ResponseEntity<JsonNode> response = post("/api/rentals", body);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().get("code").asText()).isEqualTo("MALFORMED_REQUEST");
    }

    @Test
    void unknownRentalIsNotFound() {
        ResponseEntity<JsonNode> response = get("/api/rentals/999999");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody().get("code").asText()).isEqualTo("NOT_FOUND");
    }

    @Test
    void chargeIsKeptToThePaisa() {
        long lens = createEquipment("Lens", "0.10", 5);

        ResponseEntity<JsonNode> response = rent(JAN_10, JAN_12, lens, 3);

        assertThat(money(response.getBody().get("totalCharge"))).isEqualByComparingTo("0.90");
    }
}
