package in.tdb.rental.rental;

import in.tdb.rental.common.ApiException;
import in.tdb.rental.equipment.Equipment;
import in.tdb.rental.equipment.EquipmentRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RentalService {

    static final int MAX_RENTAL_DAYS = 90;

    private final RentalRepository rentalRepository;
    private final EquipmentRepository equipmentRepository;
    private final Clock clock;

    public RentalService(RentalRepository rentalRepository, EquipmentRepository equipmentRepository, Clock clock) {
        this.rentalRepository = rentalRepository;
        this.equipmentRepository = equipmentRepository;
        this.clock = clock;
    }

    @Transactional
    public RentalResponse create(CreateRentalRequest request) {
        requireValidDateRange(request.startDate(), request.endDate());
        List<Long> equipmentIds = distinctEquipmentIds(request.items());
        Map<Long, Equipment> equipmentById = rentableEquipment(equipmentIds);

        Rental rental = new Rental(request.customerName().trim(), request.customerPhone(),
                request.startDate(), request.endDate(), clock.instant());
        for (CreateRentalRequest.Item item : request.items()) {
            rental.addItem(equipmentById.get(item.equipmentId()), item.quantity());
        }
        return RentalResponse.from(rentalRepository.saveAndFlush(rental));
    }

    @Transactional(readOnly = true)
    public RentalResponse get(long id) {
        return RentalResponse.from(rentalRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Rental", id)));
    }

    private void requireValidDateRange(LocalDate startDate, LocalDate endDate) {
        if (endDate.isBefore(startDate)) {
            throw invalidDateRange("endDate must be on or after startDate");
        }
        if (startDate.isBefore(LocalDate.now(clock))) {
            throw invalidDateRange("startDate must not be in the past");
        }
        if (Rental.rentalDays(startDate, endDate) > MAX_RENTAL_DAYS) {
            throw invalidDateRange("A rental can last at most " + MAX_RENTAL_DAYS + " days");
        }
    }

    private static List<Long> distinctEquipmentIds(List<CreateRentalRequest.Item> items) {
        Set<Long> seen = new HashSet<>();
        for (CreateRentalRequest.Item item : items) {
            if (!seen.add(item.equipmentId())) {
                throw ApiException.badRequest("DUPLICATE_EQUIPMENT",
                        "Equipment " + item.equipmentId() + " appears more than once; combine the quantities");
            }
        }
        return seen.stream().sorted().toList();
    }

    private Map<Long, Equipment> rentableEquipment(List<Long> equipmentIds) {
        Map<Long, Equipment> equipmentById = equipmentRepository.findAllById(equipmentIds).stream()
                .collect(Collectors.toMap(Equipment::getId, Function.identity()));
        for (Long id : equipmentIds) {
            Equipment equipment = equipmentById.get(id);
            if (equipment == null) {
                throw ApiException.unprocessable("EQUIPMENT_NOT_FOUND", "Equipment " + id + " does not exist");
            }
            if (!equipment.isActive()) {
                throw ApiException.unprocessable("EQUIPMENT_INACTIVE",
                        "Equipment " + id + " (" + equipment.getName() + ") is not available for rental");
            }
        }
        return equipmentById;
    }

    private static ApiException invalidDateRange(String message) {
        return ApiException.badRequest("INVALID_DATE_RANGE", message);
    }
}
