package in.tdb.rental.rental;

import in.tdb.rental.common.ApiException;
import in.tdb.rental.equipment.Equipment;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

final class StockCheck {

    private StockCheck() {
    }

    static void requireStockOnEveryDay(LocalDate startDate, LocalDate endDate, Map<Long, Integer> requestedByEquipment,
                                       Map<Long, Equipment> equipmentById, List<ReservedSpan> reservedSpans) {
        int days = (int) Rental.rentalDays(startDate, endDate);
        for (Map.Entry<Long, Integer> request : requestedByEquipment.entrySet()) {
            Equipment equipment = equipmentById.get(request.getKey());
            int[] reservedPerDay = reservedPerDay(equipment.getId(), startDate, days, reservedSpans);
            for (int day = 0; day < days; day++) {
                if (reservedPerDay[day] + request.getValue() > equipment.getTotalQuantity()) {
                    throw insufficientStock(equipment, startDate.plusDays(day), reservedPerDay[day], request.getValue());
                }
            }
        }
    }

    private static int[] reservedPerDay(long equipmentId, LocalDate startDate, int days, List<ReservedSpan> reservedSpans) {
        int[] reserved = new int[days];
        LocalDate endDate = startDate.plusDays(days - 1L);
        for (ReservedSpan span : reservedSpans) {
            if (span.equipmentId() != equipmentId) {
                continue;
            }
            LocalDate from = span.startDate().isAfter(startDate) ? span.startDate() : startDate;
            LocalDate to = span.endDate().isBefore(endDate) ? span.endDate() : endDate;
            for (LocalDate day = from; !day.isAfter(to); day = day.plusDays(1)) {
                reserved[(int) (day.toEpochDay() - startDate.toEpochDay())] += span.quantity();
            }
        }
        return reserved;
    }

    private static ApiException insufficientStock(Equipment equipment, LocalDate day, int reserved, int requested) {
        int available = Math.max(0, equipment.getTotalQuantity() - reserved);
        return ApiException.conflict("INSUFFICIENT_STOCK", "Only " + available + " of " + equipment.getName()
                + " available on " + day + "; requested " + requested);
    }
}
