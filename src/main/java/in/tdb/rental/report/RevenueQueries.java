package in.tdb.rental.report;

import in.tdb.rental.rental.RentalItem;
import in.tdb.rental.rental.RentalStatus;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

public interface RevenueQueries extends Repository<RentalItem, Long> {

    @Query("""
            select new in.tdb.rental.report.EquipmentDayRevenue(e.id, e.name, sum(i.quantity), sum(i.dailyRate * i.quantity))
            from RentalItem i join i.rental r join i.equipment e
            where r.status <> :cancelled
              and r.startDate <= :day
              and r.startDate >= :earliestStartCoveringDay
              and r.endDate >= :day
            group by e.id, e.name
            order by e.id
            """)
    List<EquipmentDayRevenue> revenueOnDay(@Param("day") LocalDate day,
                                           @Param("earliestStartCoveringDay") LocalDate earliestStartCoveringDay,
                                           @Param("cancelled") RentalStatus cancelled);
}
