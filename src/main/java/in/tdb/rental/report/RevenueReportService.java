package in.tdb.rental.report;

import in.tdb.rental.rental.Rental;
import in.tdb.rental.rental.RentalStatus;
import java.time.LocalDate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RevenueReportService {

    private final RevenueQueries revenueQueries;

    public RevenueReportService(RevenueQueries revenueQueries) {
        this.revenueQueries = revenueQueries;
    }

    @Transactional(readOnly = true)
    public DailyRevenueReport dailyRevenue(LocalDate day) {
        LocalDate earliestStartCoveringDay = day.minusDays(Rental.MAX_RENTAL_DAYS - 1L);
        return DailyRevenueReport.of(day, revenueQueries.revenueOnDay(day, earliestStartCoveringDay, RentalStatus.CANCELLED));
    }
}
