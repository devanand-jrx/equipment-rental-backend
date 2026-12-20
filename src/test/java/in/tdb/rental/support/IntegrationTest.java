package in.tdb.rental.support;

import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntFunction;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(IntegrationTest.ClockConfig.class)
public abstract class IntegrationTest {

    protected static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    protected static final OffsetDateTime NOW = OffsetDateTime.parse("2027-01-05T10:00:00+05:30");
    protected static final LocalDate JAN_10 = LocalDate.parse("2027-01-10");
    protected static final LocalDate JAN_11 = LocalDate.parse("2027-01-11");
    protected static final LocalDate JAN_12 = LocalDate.parse("2027-01-12");

    private static final AtomicInteger EQUIPMENT_NAMES = new AtomicInteger();
    private static final AtomicInteger PHONES = new AtomicInteger();

    @Autowired
    protected TestRestTemplate http;

    @Autowired
    protected MutableClock clock;

    @TestConfiguration
    static class ClockConfig {
        @Bean
        @Primary
        MutableClock testClock() {
            return new MutableClock(NOW.toInstant(), IST);
        }
    }

    @BeforeEach
    void resetClock() {
        clock.set(NOW.toInstant());
    }

    protected ResponseEntity<JsonNode> post(String path, Object body) {
        return http.postForEntity(path, body, JsonNode.class);
    }

    protected ResponseEntity<JsonNode> put(String path, Object body) {
        return http.exchange(path, HttpMethod.PUT, new HttpEntity<>(body), JsonNode.class);
    }

    protected ResponseEntity<JsonNode> get(String path) {
        return http.exchange(path, HttpMethod.GET, null, JsonNode.class);
    }

    protected static String uniqueName(String kind) {
        return kind + "-" + EQUIPMENT_NAMES.incrementAndGet();
    }

    protected static Map<String, Object> equipmentBody(String name, String dailyRate, int totalQuantity, boolean active) {
        Map<String, Object> body = new HashMap<>();
        body.put("name", name);
        body.put("dailyRate", new BigDecimal(dailyRate));
        body.put("totalQuantity", totalQuantity);
        body.put("active", active);
        return body;
    }

    protected long createEquipment(String kind, String dailyRate, int totalQuantity) {
        ResponseEntity<JsonNode> response = post("/api/equipment", equipmentBody(uniqueName(kind), dailyRate, totalQuantity, true));
        return response.getBody().get("id").asLong();
    }

    protected static String uniquePhone() {
        return "9" + String.format("%09d", PHONES.incrementAndGet());
    }

    protected ResponseEntity<JsonNode> rent(String phone, LocalDate startDate, LocalDate endDate, long equipmentId, int quantity) {
        return post("/api/rentals", rentalBody(phone, startDate, endDate, List.of(line(equipmentId, quantity))));
    }

    protected static Map<String, Object> line(long equipmentId, int quantity) {
        return Map.of("equipmentId", equipmentId, "quantity", quantity);
    }

    protected static Map<String, Object> rentalBody(String phone, LocalDate startDate, LocalDate endDate, List<Map<String, Object>> items) {
        Map<String, Object> body = new HashMap<>();
        body.put("customerName", "Meera");
        body.put("customerPhone", phone);
        body.put("startDate", startDate.toString());
        body.put("endDate", endDate.toString());
        body.put("items", items);
        return body;
    }

    protected ResponseEntity<JsonNode> rent(LocalDate startDate, LocalDate endDate, long equipmentId, int quantity) {
        return rent("9847012345", startDate, endDate, equipmentId, quantity);
    }

    protected List<ResponseEntity<JsonNode>> simultaneously(int requests, IntFunction<ResponseEntity<JsonNode>> call) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(requests);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<ResponseEntity<JsonNode>>> futures = new ArrayList<>();
            for (int i = 0; i < requests; i++) {
                int n = i;
                futures.add(pool.submit(() -> {
                    start.await();
                    return call.apply(n);
                }));
            }
            start.countDown();
            List<ResponseEntity<JsonNode>> responses = new ArrayList<>();
            for (Future<ResponseEntity<JsonNode>> f : futures) {
                responses.add(f.get(30, TimeUnit.SECONDS));
            }
            return responses;
        } finally {
            pool.shutdownNow();
        }
    }

    protected static BigDecimal money(JsonNode node) {
        return new BigDecimal(node.asText());
    }
}
