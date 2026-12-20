package in.tdb.rental.report;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record DailyRevenueReport(LocalDate date, List<EquipmentDayRevenue> equipment, BigDecimal totalDailyRevenue) {

    static DailyRevenueReport of(LocalDate date, List<EquipmentDayRevenue> equipment) {
        BigDecimal total = equipment.stream()
                .map(EquipmentDayRevenue::dailyRevenue)
                .reduce(new BigDecimal("0.00"), BigDecimal::add);
        return new DailyRevenueReport(date, equipment, total);
    }
}
