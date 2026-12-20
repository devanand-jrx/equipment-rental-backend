package in.tdb.rental.rental;

import java.time.LocalDate;

public record ReservedSpan(Long equipmentId, LocalDate startDate, LocalDate endDate, int quantity) {
}
