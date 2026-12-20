package in.tdb.rental.rental;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record RentalResponse(Long id, String customerName, String customerPhone, LocalDate startDate,
                             LocalDate endDate, long rentalDays, RentalStatus status, BigDecimal totalCharge,
                             Instant cancelledAt, List<Line> items) {

    public record Line(Long equipmentId, String equipmentName, int quantity, BigDecimal dailyRate,
                       BigDecimal lineCharge) {
    }

    static RentalResponse from(Rental rental) {
        List<Line> lines = rental.getItems().stream()
                .map(item -> new Line(item.getEquipment().getId(), item.getEquipment().getName(),
                        item.getQuantity(), item.getDailyRate(), item.getLineCharge()))
                .toList();
        return new RentalResponse(rental.getId(), rental.getCustomerName(), rental.getCustomerPhone(),
                rental.getStartDate(), rental.getEndDate(), rental.rentalDays(), rental.getStatus(),
                rental.getTotalCharge(), rental.getCancelledAt(), lines);
    }
}
