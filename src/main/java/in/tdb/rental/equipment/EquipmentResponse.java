package in.tdb.rental.equipment;

import java.math.BigDecimal;

public record EquipmentResponse(Long id, String name, BigDecimal dailyRate, int totalQuantity, boolean active) {

    static EquipmentResponse from(Equipment equipment) {
        return new EquipmentResponse(equipment.getId(), equipment.getName(), equipment.getDailyRate(),
                equipment.getTotalQuantity(), equipment.isActive());
    }
}
