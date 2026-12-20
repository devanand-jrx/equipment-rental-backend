package in.tdb.rental.rental;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record RentalPage(List<Summary> items, String nextCursor) {

    public record Summary(Long id, String customerName, String customerPhone, LocalDate startDate,
                          LocalDate endDate, RentalStatus status, BigDecimal totalCharge) {

        static Summary from(Rental rental) {
            return new Summary(rental.getId(), rental.getCustomerName(), rental.getCustomerPhone(),
                    rental.getStartDate(), rental.getEndDate(), rental.getStatus(), rental.getTotalCharge());
        }
    }
}
