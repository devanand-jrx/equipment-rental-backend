package in.tdb.rental.rental;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import in.tdb.rental.support.IntegrationTest;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

class ReservationLimitTest extends IntegrationTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private TransactionTemplate transactions;

    @Test
    void withTwoOfThreeProjectorsReservedOn11JanuaryTwoMoreFor10To12FailButOneSucceeds() {
        long projector = createEquipment("Projector", "1200.00", 3);
        assertThat(rent(JAN_11, JAN_11, projector, 2).getStatusCode()).isEqualTo(HttpStatus.CREATED);

        ResponseEntity<JsonNode> two = rent(JAN_10, JAN_12, projector, 2);
        ResponseEntity<JsonNode> one = rent(JAN_10, JAN_12, projector, 1);

        assertThat(two.getStatusCode()).as(two.toString()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(two.getBody().get("code").asText()).isEqualTo("INSUFFICIENT_STOCK");
        assertThat(two.getBody().get("message").asText()).contains("2027-01-11");
        assertThat(one.getStatusCode()).as(one.toString()).isEqualTo(HttpStatus.CREATED);
    }

    @Test
    void twentySimultaneousOneCameraRentalsForTheSameDatesWithStockFiveExactlyFiveSucceed() throws Exception {
        long camera = createEquipment("Camera", "800.00", 5);

        List<ResponseEntity<JsonNode>> responses = simultaneously(20, n -> rent(uniquePhone(), JAN_10, JAN_12, camera, 1));

        assertThat(responses).allSatisfy(r -> assertThat(r.getStatusCode()).as(r.toString())
                .isIn(HttpStatus.CREATED, HttpStatus.CONFLICT));
        assertThat(responses.stream().filter(r -> r.getStatusCode() == HttpStatus.CREATED)).hasSize(5);
        assertThat(responses.stream().filter(r -> r.getStatusCode() == HttpStatus.CONFLICT))
                .allSatisfy(r -> assertThat(r.getBody().get("code").asText()).isEqualTo("INSUFFICIENT_STOCK"))
                .hasSize(15);
        assertThat(reservedQuantity(camera)).isEqualTo(5);
    }

    @Test
    void aRentalOverStockOnAnyLineIsRejectedWholeWithNothingSaved() {
        long tripod = createEquipment("Tripod", "150.00", 4);
        long projector = createEquipment("Projector", "1200.00", 1);
        rent(JAN_12, JAN_12, projector, 1);

        ResponseEntity<JsonNode> response = post("/api/rentals",
                rentalBody(uniquePhone(), JAN_10, JAN_12, List.of(line(tripod, 4), line(projector, 1))));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(reservedQuantity(tripod)).isZero();
        assertThat(rent(JAN_10, JAN_12, tripod, 4).getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }

    @Test
    void requestingMoreThanTheTotalStockIsRejected() {
        long camera = createEquipment("Camera", "800.00", 2);

        ResponseEntity<JsonNode> response = rent(JAN_10, JAN_10, camera, 3);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody().get("code").asText()).isEqualTo("INSUFFICIENT_STOCK");
    }

    @Test
    void rentalsOnOtherDaysDoNotUseStock() {
        long camera = createEquipment("Camera", "800.00", 1);
        rent(JAN_10, JAN_10, camera, 1);
        rent(JAN_12, JAN_12, camera, 1);

        assertThat(rent(JAN_11, JAN_11, camera, 1).getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }

    @Test
    void cancelledRentalsDoNotReserveStock() {
        long camera = createEquipment("Camera", "800.00", 1);
        long rentalId = rent(JAN_10, JAN_12, camera, 1).getBody().get("id").asLong();
        jdbc.update("UPDATE rental SET status = 'CANCELLED' WHERE id = ?", rentalId);

        assertThat(rent(JAN_11, JAN_11, camera, 1).getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }

    @Test
    void rentalThatCannotGetTheStockLockInTimeIsToldToRetryNotGivenA500() throws Exception {
        long camera = createEquipment("Camera", "800.00", 5);
        CountDownLatch locked = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        ExecutorService holder = Executors.newSingleThreadExecutor();
        try {
            Future<?> holding = holder.submit(() -> transactions.executeWithoutResult(status -> {
                jdbc.queryForList("SELECT id FROM equipment WHERE id = ? FOR UPDATE", camera);
                locked.countDown();
                awaitQuietly(release);
            }));
            assertThat(locked.await(5, TimeUnit.SECONDS)).isTrue();

            ResponseEntity<JsonNode> response = rent(JAN_10, JAN_12, camera, 1);

            release.countDown();
            holding.get(5, TimeUnit.SECONDS);
            assertThat(response.getStatusCode()).as(response.toString()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
            assertThat(response.getBody().get("code").asText()).isEqualTo("BUSY_TRY_AGAIN");
            assertThat(response.getHeaders().getFirst(HttpHeaders.RETRY_AFTER)).isEqualTo("1");
            assertThat(reservedQuantity(camera)).isZero();
        } finally {
            release.countDown();
            holder.shutdownNow();
        }
    }

    private static void awaitQuietly(CountDownLatch latch) {
        try {
            latch.await(30, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private int reservedQuantity(long equipmentId) {
        return jdbc.queryForObject("SELECT COALESCE(SUM(i.quantity), 0) FROM rental_item i JOIN rental r ON r.id = i.rental_id "
                + "WHERE i.equipment_id = ? AND r.status <> 'CANCELLED'", Integer.class, equipmentId);
    }
}
