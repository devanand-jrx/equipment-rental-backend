package in.tdb.rental.report;

import java.math.BigDecimal;
import java.math.RoundingMode;

public record EquipmentDayRevenue(Long equipmentId, String equipmentName, Long quantityReserved, BigDecimal dailyRevenue) {

    public EquipmentDayRevenue {
        dailyRevenue = dailyRevenue.setScale(2, RoundingMode.UNNECESSARY);
    }
}
