package in.tdb.rental.rental;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.JsonNode;
import in.tdb.rental.support.IntegrationTest;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

class RentalSearchTest extends IntegrationTest {

    private static final LocalDate JAN_13 = LocalDate.parse("2027-01-13");
    private static final LocalDate JAN_14 = LocalDate.parse("2027-01-14");

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void rentalFrom10To12JanuaryMatchesWindow12To14ButNot13To14() {
        String phone = uniquePhone();
        long tripod = createEquipment("Tripod", "150.00", 10);
        long rentalId = rent(phone, JAN_10, JAN_12, tripod, 1).getBody().get("id").asLong();

        assertThat(ids("/api/rentals?phone=" + phone + "&from=2027-01-12&to=2027-01-14")).containsExactly(rentalId);
        assertThat(ids("/api/rentals?phone=" + phone + "&from=2027-01-13&to=2027-01-14")).isEmpty();
    }

    @Test
    void windowMatchesWhenAnyRentalDayOverlapsIt() {
        String phone = uniquePhone();
        long tripod = createEquipment("Tripod", "150.00", 10);
        long endsOnTen = rent(phone, JAN_10.minusDays(2), JAN_10, tripod, 1).getBody().get("id").asLong();
        long startsOnFourteen = rent(phone, JAN_14, JAN_14.plusDays(3), tripod, 1).getBody().get("id").asLong();
        long coversTheWholeWindow = rent(phone, JAN_10.minusDays(1), JAN_14.plusDays(1), tripod, 1).getBody().get("id").asLong();
        rent(phone, JAN_14.plusDays(1), JAN_14.plusDays(2), tripod, 1);

        assertThat(ids("/api/rentals?phone=" + phone + "&from=2027-01-10&to=2027-01-14"))
                .containsExactlyInAnyOrder(endsOnTen, startsOnFourteen, coversTheWholeWindow);
    }

    @Test
    void nextPageOfAnUnchangedDatasetHasNoDuplicateOrMissingRentals() {
        String phone = uniquePhone();
        long tripod = createEquipment("Tripod", "150.00", 10);
        List<Long> created = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            LocalDate start = i < 4 ? JAN_10 : JAN_11;
            created.add(rent(phone, start, JAN_12, tripod, 1).getBody().get("id").asLong());
        }

        List<Long> seen = new ArrayList<>();
        String cursor = null;
        int pages = 0;
        do {
            String url = "/api/rentals?phone=" + phone + "&size=3" + (cursor == null ? "" : "&cursor=" + cursor);
            JsonNode page = get(url).getBody();
            page.get("items").forEach(item -> seen.add(item.get("id").asLong()));
            cursor = page.get("nextCursor").isNull() ? null : page.get("nextCursor").asText();
            pages++;
        } while (cursor != null);

        assertThat(pages).isEqualTo(3);
        assertThat(seen).containsExactlyElementsOf(created);
    }

    @Test
    void statusFilterReturnsOnlyRentalsInThatStatus() {
        String phone = uniquePhone();
        long tripod = createEquipment("Tripod", "150.00", 10);
        long reserved = rent(phone, JAN_10, JAN_12, tripod, 1).getBody().get("id").asLong();

        assertThat(ids("/api/rentals?phone=" + phone + "&status=RESERVED")).containsExactly(reserved);
        assertThat(ids("/api/rentals?phone=" + phone + "&status=CANCELLED")).isEmpty();
    }

    @Test
    void openEndedWindowsUseOnlyTheBoundGiven() {
        String phone = uniquePhone();
        long tripod = createEquipment("Tripod", "150.00", 10);
        long early = rent(phone, JAN_10, JAN_11, tripod, 1).getBody().get("id").asLong();
        long late = rent(phone, JAN_13, JAN_14, tripod, 1).getBody().get("id").asLong();

        assertThat(ids("/api/rentals?phone=" + phone + "&from=2027-01-12")).containsExactly(late);
        assertThat(ids("/api/rentals?phone=" + phone + "&to=2027-01-12")).containsExactly(early);
    }

    @Test
    void blankFiltersAreIgnored() {
        String phone = uniquePhone();
        long tripod = createEquipment("Tripod", "150.00", 10);
        long rentalId = rent(phone, JAN_10, JAN_12, tripod, 1).getBody().get("id").asLong();

        assertThat(ids("/api/rentals?phone=" + phone + "&status=&from=&to=&cursor=")).containsExactly(rentalId);
    }

    @Test
    void invalidSearchParametersAreRejected() {
        assertThat(code("/api/rentals?from=2027-01-14&to=2027-01-12")).isEqualTo("INVALID_DATE_RANGE");
        assertThat(code("/api/rentals?phone=12345")).isEqualTo("VALIDATION_FAILED");
        assertThat(code("/api/rentals?size=0")).isEqualTo("VALIDATION_FAILED");
        assertThat(code("/api/rentals?size=101")).isEqualTo("VALIDATION_FAILED");
        assertThat(code("/api/rentals?status=LOST")).isEqualTo("MALFORMED_REQUEST");
        assertThat(code("/api/rentals?from=12-01-2027")).isEqualTo("MALFORMED_REQUEST");
        assertThat(code("/api/rentals?cursor=not-a-cursor")).isEqualTo("INVALID_CURSOR");
    }

    @Test
    void phoneSearchUsesThePhoneIndex() {
        String plan = explain("SELECT id FROM rental WHERE customer_phone = '9847012345' ORDER BY start_date, id LIMIT 21");

        assertThat(plan).containsIgnoringCase("idx_rental_phone_start_id");
    }

    @Test
    void dateWindowSearchUsesTheStartDateIndex() {
        String plan = explain("SELECT id FROM rental WHERE end_date >= DATE '2027-01-12' "
                + "AND start_date >= DATE '2026-10-15' AND start_date <= DATE '2027-01-14' ORDER BY start_date, id LIMIT 21");

        assertThat(plan).containsIgnoringCase("idx_rental_start_id");
    }

    @Test
    void databaseRefusesRentalsLongerThanTheLengthTheWindowSearchReliesOn() {
        assertThat(insertRentalDirectly(JAN_10, JAN_10.plusDays(Rental.MAX_RENTAL_DAYS - 1L))).isEqualTo(1);

        assertThatThrownBy(() -> insertRentalDirectly(JAN_10, JAN_10.plusDays(Rental.MAX_RENTAL_DAYS)))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_rental_at_most_90_days");
    }

    private int insertRentalDirectly(LocalDate startDate, LocalDate endDate) {
        return jdbc.update("INSERT INTO rental (customer_name, customer_phone, start_date, end_date, status, total_charge, created_at) "
                + "VALUES ('Direct', ?, ?, ?, 'RESERVED', 0, CURRENT_TIMESTAMP)", uniquePhone(), startDate, endDate);
    }

    private List<Long> ids(String url) {
        ResponseEntity<JsonNode> response = get(url);
        assertThat(response.getStatusCode()).as(response.toString()).isEqualTo(HttpStatus.OK);
        List<Long> ids = new ArrayList<>();
        response.getBody().get("items").forEach(item -> ids.add(item.get("id").asLong()));
        return ids;
    }

    private String code(String url) {
        ResponseEntity<JsonNode> response = get(url);
        assertThat(response.getStatusCode()).as(response.toString()).isEqualTo(HttpStatus.BAD_REQUEST);
        return response.getBody().get("code").asText();
    }

    private String explain(String sql) {
        return jdbc.queryForObject("EXPLAIN " + sql, String.class);
    }
}
