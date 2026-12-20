package in.tdb.rental.rental;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import in.tdb.rental.support.IntegrationTest;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class CancelRentalTest extends IntegrationTest {

    private static final LocalDate MAR_01 = LocalDate.parse("2027-03-01");
    private static final LocalDate MAR_03 = LocalDate.parse("2027-03-03");

    @Test
    void cancellingAnUpcomingRentalFreesCapacityForItsEntireDateRange() {
        long camera = createEquipment("Camera", "800.00", 1);
        long rentalId = rent(MAR_01, MAR_03, camera, 1).getBody().get("id").asLong();
        assertThat(rent(MAR_03, MAR_03, camera, 1).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        ResponseEntity<JsonNode> cancelled = cancel(rentalId);

        assertThat(cancelled.getStatusCode()).as(cancelled.toString()).isEqualTo(HttpStatus.OK);
        assertThat(cancelled.getBody().get("status").asText()).isEqualTo("CANCELLED");
        assertThat(rent(MAR_01, MAR_03, camera, 1).getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }

    @Test
    void repeatedCancellationHasNoAdditionalEffect() {
        long camera = createEquipment("Camera", "800.00", 2);
        long rentalId = rent(MAR_01, MAR_03, camera, 1).getBody().get("id").asLong();
        Instant firstCancel = Instant.parse(cancel(rentalId).getBody().get("cancelledAt").asText());
        rent(MAR_01, MAR_03, camera, 1);
        clock.set(NOW.plusHours(2).toInstant());

        ResponseEntity<JsonNode> again = cancel(rentalId);

        assertThat(again.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(again.getBody().get("status").asText()).isEqualTo("CANCELLED");
        assertThat(Instant.parse(again.getBody().get("cancelledAt").asText())).isEqualTo(firstCancel);
        assertThat(rent(MAR_01, MAR_03, camera, 2).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void rentalCanBeCancelledUntilTheLastMinuteBeforeItsStartDateInIst() {
        long camera = createEquipment("Camera", "800.00", 2);
        long rentalId = rent(MAR_01, MAR_03, camera, 1).getBody().get("id").asLong();
        clock.set(Instant.parse("2027-02-28T18:29:59Z"));

        assertThat(cancel(rentalId).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void rentalCannotBeCancelledOnceItsStartDateHasBegunInIst() {
        long camera = createEquipment("Camera", "800.00", 2);
        long rentalId = rent(MAR_01, MAR_03, camera, 1).getBody().get("id").asLong();
        clock.set(Instant.parse("2027-02-28T18:30:00Z"));

        ResponseEntity<JsonNode> response = cancel(rentalId);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody().get("code").asText()).isEqualTo("RENTAL_STARTED");
        assertThat(get("/api/rentals/" + rentalId).getBody().get("status").asText()).isEqualTo("RESERVED");
    }

    @Test
    void cancellingAnUnknownRentalIsNotFound() {
        assertThat(cancel(999_999L).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    private ResponseEntity<JsonNode> cancel(long rentalId) {
        return post("/api/rentals/" + rentalId + "/cancel", null);
    }
}
