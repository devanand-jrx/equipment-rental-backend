package in.tdb.rental.rental;

import in.tdb.rental.common.ApiException;
import in.tdb.rental.equipment.Equipment;
import in.tdb.rental.equipment.EquipmentRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RentalService {

    private final RentalRepository rentalRepository;
    private final RentalSearchQuery rentalSearchQuery;
    private final RentalItemRepository rentalItemRepository;
    private final EquipmentRepository equipmentRepository;
    private final Clock clock;

    public RentalService(RentalRepository rentalRepository, RentalSearchQuery rentalSearchQuery,
                         RentalItemRepository rentalItemRepository, EquipmentRepository equipmentRepository,
                         Clock clock) {
        this.rentalRepository = rentalRepository;
        this.rentalSearchQuery = rentalSearchQuery;
        this.rentalItemRepository = rentalItemRepository;
        this.equipmentRepository = equipmentRepository;
        this.clock = clock;
    }

    @Transactional
    public RentalResponse create(CreateRentalRequest request) {
        requireValidDateRange(request.startDate(), request.endDate());
        Map<Long, Integer> requestedByEquipment = requestedQuantities(request.items());
        Map<Long, Equipment> equipmentById = lockRentableEquipmentInIdOrder(requestedByEquipment.keySet());
        List<ReservedSpan> reservedSpans = rentalItemRepository.findReservedSpans(equipmentById.keySet(),
                request.startDate(), request.endDate(), RentalStatus.CANCELLED);
        StockCheck.requireStockOnEveryDay(request.startDate(), request.endDate(), requestedByEquipment,
                equipmentById, reservedSpans);

        Rental rental = new Rental(request.customerName().trim(), request.customerPhone(),
                request.startDate(), request.endDate(), clock.instant());
        for (CreateRentalRequest.Item item : request.items()) {
            rental.addItem(equipmentById.get(item.equipmentId()), item.quantity());
        }
        return RentalResponse.from(rentalRepository.saveAndFlush(rental));
    }

    @Transactional
    public RentalResponse cancel(long id) {
        int cancelled = rentalRepository.cancelIfReservedAndNotStarted(id, LocalDate.now(clock), clock.instant(),
                RentalStatus.RESERVED, RentalStatus.CANCELLED);
        Rental rental = rentalRepository.findById(id).orElseThrow(() -> ApiException.notFound("Rental", id));
        boolean alreadyCancelled = rental.getStatus() == RentalStatus.CANCELLED;
        if (cancelled == 0 && !alreadyCancelled) {
            throw ApiException.conflict("RENTAL_STARTED",
                    "Rental " + id + " started on " + rental.getStartDate() + " and can no longer be cancelled");
        }
        return RentalResponse.from(rental);
    }

    @Transactional(readOnly = true)
    public RentalResponse get(long id) {
        return RentalResponse.from(rentalRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Rental", id)));
    }

    @Transactional(readOnly = true)
    public RentalPage search(RentalSearch search) {
        if (search.from() != null && search.to() != null && search.from().isAfter(search.to())) {
            throw invalidDateRange("from must be on or before to");
        }
        List<Rental> pagePlusOne = rentalSearchQuery.findPagePlusOne(search);
        boolean hasMore = pagePlusOne.size() > search.size();
        List<Rental> page = hasMore ? pagePlusOne.subList(0, search.size()) : pagePlusOne;
        String nextCursor = hasMore
                ? new RentalSearchCursor(page.get(page.size() - 1).getStartDate(), page.get(page.size() - 1).getId()).encode()
                : null;
        return new RentalPage(page.stream().map(RentalPage.Summary::from).toList(), nextCursor);
    }

    private void requireValidDateRange(LocalDate startDate, LocalDate endDate) {
        if (endDate.isBefore(startDate)) {
            throw invalidDateRange("endDate must be on or after startDate");
        }
        if (startDate.isBefore(LocalDate.now(clock))) {
            throw invalidDateRange("startDate must not be in the past");
        }
        if (Rental.rentalDays(startDate, endDate) > Rental.MAX_RENTAL_DAYS) {
            throw invalidDateRange("A rental can last at most " + Rental.MAX_RENTAL_DAYS + " days");
        }
    }

    private static Map<Long, Integer> requestedQuantities(List<CreateRentalRequest.Item> items) {
        Map<Long, Integer> requested = new LinkedHashMap<>();
        for (CreateRentalRequest.Item item : items) {
            if (requested.putIfAbsent(item.equipmentId(), item.quantity()) != null) {
                throw ApiException.badRequest("DUPLICATE_EQUIPMENT",
                        "Equipment " + item.equipmentId() + " appears more than once; combine the quantities");
            }
        }
        return requested;
    }

    private Map<Long, Equipment> lockRentableEquipmentInIdOrder(Collection<Long> equipmentIds) {
        Map<Long, Equipment> equipmentById = new HashMap<>();
        for (Long id : equipmentIds.stream().sorted().toList()) {
            Equipment equipment = equipmentRepository.lockById(id).orElseThrow(() ->
                    ApiException.unprocessable("EQUIPMENT_NOT_FOUND", "Equipment " + id + " does not exist"));
            if (!equipment.isActive()) {
                throw ApiException.unprocessable("EQUIPMENT_INACTIVE",
                        "Equipment " + id + " (" + equipment.getName() + ") is not available for rental");
            }
            equipmentById.put(id, equipment);
        }
        return equipmentById;
    }

    private static ApiException invalidDateRange(String message) {
        return ApiException.badRequest("INVALID_DATE_RANGE", message);
    }
}
