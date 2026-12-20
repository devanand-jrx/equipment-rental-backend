package in.tdb.rental.rental;

import java.time.Instant;
import java.time.LocalDate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RentalRepository extends JpaRepository<Rental, Long> {

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Rental r set r.status = :cancelled, r.cancelledAt = :now
            where r.id = :id and r.status = :reserved and r.startDate > :today
            """)
    int cancelIfReservedAndNotStarted(@Param("id") long id, @Param("today") LocalDate today, @Param("now") Instant now,
                                      @Param("reserved") RentalStatus reserved, @Param("cancelled") RentalStatus cancelled);
}
