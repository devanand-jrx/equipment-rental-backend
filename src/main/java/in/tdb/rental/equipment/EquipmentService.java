package in.tdb.rental.equipment;

import in.tdb.rental.common.ApiException;
import java.time.Clock;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EquipmentService {

    private final EquipmentRepository equipmentRepository;
    private final Clock clock;

    public EquipmentService(EquipmentRepository equipmentRepository, Clock clock) {
        this.equipmentRepository = equipmentRepository;
        this.clock = clock;
    }

    @Transactional
    public EquipmentResponse create(EquipmentRequest request) {
        String name = request.name().trim();
        if (equipmentRepository.existsByNameKey(Equipment.nameKey(name))) {
            throw nameTaken(name);
        }
        Equipment equipment = new Equipment(name, request.dailyRate(), request.totalQuantity(),
                request.activeOrDefault(), clock.instant());
        return EquipmentResponse.from(equipmentRepository.saveAndFlush(equipment));
    }

    @Transactional
    public EquipmentResponse update(long id, EquipmentRequest request) {
        Equipment equipment = find(id);
        String name = request.name().trim();
        if (equipmentRepository.existsByNameKeyAndIdNot(Equipment.nameKey(name), id)) {
            throw nameTaken(name);
        }
        equipment.update(name, request.dailyRate(), request.totalQuantity(), request.activeOrDefault());
        return EquipmentResponse.from(equipmentRepository.saveAndFlush(equipment));
    }

    @Transactional(readOnly = true)
    public EquipmentResponse get(long id) {
        return EquipmentResponse.from(find(id));
    }

    @Transactional(readOnly = true)
    public List<EquipmentResponse> list() {
        return equipmentRepository.findAllByOrderByIdAsc().stream().map(EquipmentResponse::from).toList();
    }

    private Equipment find(long id) {
        return equipmentRepository.findById(id).orElseThrow(() -> ApiException.notFound("Equipment", id));
    }

    private static ApiException nameTaken(String name) {
        return ApiException.conflict("EQUIPMENT_NAME_TAKEN", "Equipment named '" + name + "' already exists");
    }
}
