package in.tdb.rental.equipment;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import in.tdb.rental.support.IntegrationTest;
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
