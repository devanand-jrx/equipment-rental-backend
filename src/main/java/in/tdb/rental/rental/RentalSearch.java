package in.tdb.rental.rental;

import java.time.LocalDate;

public record RentalSearch(RentalStatus status, String phone, LocalDate from, LocalDate to,
                           RentalSearchCursor after, int size) {
}
