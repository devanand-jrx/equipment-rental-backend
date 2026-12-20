package in.tdb.rental.equipment;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import in.tdb.rental.support.IntegrationTest;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class EquipmentTest extends IntegrationTest {

    @Test
    void equipmentIsCreatedUpdatedAndReadBack() {
        String name = uniqueName("Projector");
        ResponseEntity<JsonNode> created = post("/api/equipment", equipmentBody(name, "1200.00", 3, true));
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        long id = created.getBody().get("id").asLong();

        ResponseEntity<JsonNode> updated = put("/api/equipment/" + id, equipmentBody(name, "1100.50", 4, false));

        assertThat(updated.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode read = get("/api/equipment/" + id).getBody();
        assertThat(money(read.get("dailyRate"))).isEqualByComparingTo("1100.50");
        assertThat(read.get("totalQuantity").asInt()).isEqualTo(4);
        assertThat(read.get("active").asBoolean()).isFalse();
    }

    @Test
    void equipmentNameMustBeUniqueIgnoringCase() {
        String name = uniqueName("Camera");
        post("/api/equipment", equipmentBody(name, "500.00", 5, true));

        ResponseEntity<JsonNode> duplicate = post("/api/equipment", equipmentBody(name.toUpperCase(), "500.00", 5, true));

        assertThat(duplicate.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(duplicate.getBody().get("code").asText()).isEqualTo("EQUIPMENT_NAME_TAKEN");
    }

    @Test
    void simultaneousCreatesOfTheSameNameInDifferentCaseCreateOnlyOne() throws Exception {
        String name = uniqueName("Tripod");

        List<ResponseEntity<JsonNode>> responses = simultaneously(10, n -> post("/api/equipment",
                equipmentBody(n % 2 == 0 ? name.toLowerCase() : name.toUpperCase(), "150.00", 5, true)));

        long created = responses.stream().filter(r -> r.getStatusCode() == HttpStatus.CREATED).count();
        assertThat(created).as(responses.toString()).isEqualTo(1);
        assertThat(responses).allSatisfy(r -> assertThat(r.getStatusCode()).as(r.toString())
                .isIn(HttpStatus.CREATED, HttpStatus.CONFLICT));
        long stored = get("/api/equipment").getBody().findValuesAsText("name").stream()
                .filter(n -> n.equalsIgnoreCase(name)).count();
        assertThat(stored).isEqualTo(1);
    }

    @Test
    void nonPositiveRateAndNegativeQuantityAreRejected() {
        ResponseEntity<JsonNode> response = post("/api/equipment", equipmentBody(uniqueName("Tripod"), "0.00", -1, true));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().get("fieldErrors").findValuesAsText("field"))
                .contains("dailyRate", "totalQuantity");
    }

    @Test
    void rateWithMoreThanTwoDecimalsIsRejected() {
        ResponseEntity<JsonNode> response = post("/api/equipment", equipmentBody(uniqueName("Tripod"), "150.005", 1, true));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().get("fieldErrors").findValuesAsText("field")).contains("dailyRate");
    }

    @Test
    void unknownEquipmentIsNotFound() {
        assertThat(get("/api/equipment/999999").getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
