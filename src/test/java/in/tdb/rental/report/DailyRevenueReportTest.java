package in.tdb.rental.report;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import in.tdb.rental.support.IntegrationTest;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class DailyRevenueReportTest extends IntegrationTest {

    private static final LocalDate APR_01 = LocalDate.parse("2027-04-01");
    private static final LocalDate APR_03 = LocalDate.parse("2027-04-03");
    private static final LocalDate MAY_10 = LocalDate.parse("2027-05-10");
    private static final LocalDate JUN_20 = LocalDate.parse("2027-06-20");

    @Test
    void threeDayRentalOfTwoTripodsAt150PerDayContributes300ToEachIncludedDay() {
        long tripod = createEquipment("Tripod", "150.00", 10);
        rent(APR_01, APR_03, tripod, 2);

        for (LocalDate day = APR_01; !day.isAfter(APR_03); day = day.plusDays(1)) {
            JsonNode line = lineFor(report(day), tripod);
            assertThat(line.get("quantityReserved").asLong()).as(day.toString()).isEqualTo(2);
            assertThat(money(line.get("dailyRevenue"))).as(day.toString()).isEqualByComparingTo("300.00");
        }
        assertThat(lineFor(report(APR_03.plusDays(1)), tripod)).isNull();
        assertThat(lineFor(report(APR_01.minusDays(1)), tripod)).isNull();
    }

    @Test
    void cancellingAnUpcomingRentalRemovesItsContributionFromEveryDay() {
        long projector = createEquipment("Projector", "1200.00", 3);
        rent(MAY_10, MAY_10.plusDays(1), projector, 1);
        long cancel = rent(MAY_10, MAY_10.plusDays(1), projector, 2).getBody().get("id").asLong();
        assertThat(money(lineFor(report(MAY_10), projector).get("dailyRevenue"))).isEqualByComparingTo("3600.00");

        post("/api/rentals/" + cancel + "/cancel", null);

        for (LocalDate day : List.of(MAY_10, MAY_10.plusDays(1))) {
            JsonNode line = lineFor(report(day), projector);
            assertThat(line.get("quantityReserved").asLong()).isEqualTo(1);
            assertThat(money(line.get("dailyRevenue"))).isEqualByComparingTo("1200.00");
        }
    }

    @Test
    void grandTotalEqualsTheSumOfDailyEquipmentRevenue() {
        long tripod = createEquipment("Tripod", "150.00", 10);
        long projector = createEquipment("Projector", "1200.50", 3);
        long lens = createEquipment("Lens", "0.10", 10);
        rent(JUN_20, JUN_20.plusDays(2), tripod, 2);
        rent(JUN_20.minusDays(1), JUN_20, projector, 1);
        rent(JUN_20, JUN_20, lens, 3);

        JsonNode report = report(JUN_20);

        BigDecimal sumOfLines = BigDecimal.ZERO;
        for (JsonNode line : report.get("equipment")) {
            sumOfLines = sumOfLines.add(money(line.get("dailyRevenue")));
        }
        assertThat(money(report.get("totalDailyRevenue"))).isEqualByComparingTo(sumOfLines);
        assertThat(money(report.get("totalDailyRevenue"))).isEqualByComparingTo("1500.80");
    }

    @Test
    void reportUsesTheDailyRateCapturedAtReservation() {
        String name = uniqueName("Camera");
        long camera = post("/api/equipment", equipmentBody(name, "500.00", 5, true)).getBody().get("id").asLong();
        rent(APR_01, APR_01, camera, 1);
        put("/api/equipment/" + camera, equipmentBody(name, "999.00", 5, true));

        assertThat(money(lineFor(report(APR_01), camera).get("dailyRevenue"))).isEqualByComparingTo("500.00");
    }

    @Test
    void dayWithNoRentalsReportsZero() {
        JsonNode report = report(LocalDate.parse("2030-01-01"));

        assertThat(report.get("equipment")).isEmpty();
        assertThat(money(report.get("totalDailyRevenue"))).isEqualByComparingTo("0.00");
    }

    @Test
    void reportWithoutAValidDateIsRejected() {
        assertThat(get("/api/reports/daily-revenue").getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        ResponseEntity<JsonNode> bad = get("/api/reports/daily-revenue?date=01-04-2027");
        assertThat(bad.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(bad.getBody().get("code").asText()).isEqualTo("MALFORMED_REQUEST");
    }

    private JsonNode report(LocalDate day) {
        ResponseEntity<JsonNode> response = get("/api/reports/daily-revenue?date=" + day);
        assertThat(response.getStatusCode()).as(response.toString()).isEqualTo(HttpStatus.OK);
        return response.getBody();
    }

    private static JsonNode lineFor(JsonNode report, long equipmentId) {
        for (JsonNode line : report.get("equipment")) {
            if (line.get("equipmentId").asLong() == equipmentId) {
                return line;
            }
        }
        return null;
    }
}
