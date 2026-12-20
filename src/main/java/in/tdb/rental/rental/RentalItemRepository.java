package in.tdb.rental.rental;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RentalItemRepository extends JpaRepository<RentalItem, Long> {

    @Query("""
            select new in.tdb.rental.rental.ReservedSpan(i.equipment.id, r.startDate, r.endDate, i.quantity)
            from RentalItem i join i.rental r
            where i.equipment.id in :equipmentIds
              and r.status <> :cancelled
              and r.startDate <= :endDate
              and r.endDate >= :startDate
            """)
    List<ReservedSpan> findReservedSpans(@Param("equipmentIds") Collection<Long> equipmentIds,
                                         @Param("startDate") LocalDate startDate,
                                         @Param("endDate") LocalDate endDate,
                                         @Param("cancelled") RentalStatus cancelled);
}
