package pl.grupanet.eakademik.reservation.services;

import org.commons.DormitoryId;
import org.commons.RoomNumber;
import org.commons.SlotNumber;
import org.commons.users.ResidentId;
import org.commons.users.StaffId;
import pl.grupanet.eakademik.dormitory.slots.SlotsCalculator;
import pl.grupanet.eakademik.dormitory.slots.SlotsRoomSpecification;
import pl.grupanet.eakademik.reservation.ReservationId;
import pl.grupanet.eakademik.reservation.dto.ReservationStatus;
import pl.grupanet.eakademik.reservation.dto.TermSnapshot;
import pl.grupanet.eakademik.reservation.services.dto.ReservationDTO;
import pl.grupanet.eakademik.user.dto.ResidentDto;
import pl.grupanet.eakademik.user.dto.StaffDto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Aggregate coordinating slot planning, conflict/status resolution (ACCEPTED > RESERVED > OPEN),
 * visibility filtering, and DTO projection across a set of dates and rooms in a dormitory.
 */
class ReservationSchedule {

    private record SlotKey(LocalDate date, ReservationId reservationId) {
    }

    private record RoomDatePlan(LocalDate date,
                                RoomNumber roomNumber,
                                SlotsCalculator slotsCalculator,
                                List<SlotNumber> slotNumbers) {
    }

    private record ResolvedSlot(TermSnapshot representative, List<ResidentId> ownerIds) {
    }

    private record ResolvedRoomDate(RoomDatePlan plan, List<ResolvedSlot> resolvedSlots) {
    }

    private final DormitoryId dormitoryId;
    private final Set<LocalDate> dates;
    private final List<RoomNumber> rooms;
    private final Set<ReservationStatus> requestedStatuses;
    private final List<RoomDatePlan> plans;
    private final Set<SlotNumber> allSlotNumbers;

    private final List<ResolvedRoomDate> resolvedByPlan = new ArrayList<>();
    private final Set<ResidentId> requiredResidentIds = new LinkedHashSet<>();
    private final Set<StaffId> requiredStaffIds = new LinkedHashSet<>();

    private ReservationSchedule(DormitoryId dormitoryId,
                                Set<LocalDate> dates,
                                List<RoomNumber> rooms,
                                Set<ReservationStatus> requestedStatuses,
                                List<RoomDatePlan> plans,
                                Set<SlotNumber> allSlotNumbers) {
        this.dormitoryId = dormitoryId;
        this.dates = dates;
        this.rooms = rooms;
        this.requestedStatuses = requestedStatuses;
        this.plans = plans;
        this.allSlotNumbers = allSlotNumbers;
    }

    static ReservationSchedule plan(DormitoryId dormitoryId,
                                    Map<LocalDate, LocalDateTime> uniqueDates,
                                    List<RoomNumber> rooms,
                                    SlotsRoomSpecification slotsRoomSpecification,
                                    Set<ReservationStatus> requestedStatuses) {
        if (requestedStatuses.isEmpty() || uniqueDates.isEmpty()) {
            return new ReservationSchedule(
                    dormitoryId,
                    uniqueDates.keySet(),
                    rooms,
                    requestedStatuses,
                    List.of(),
                    Set.of()
            );
        }

        List<RoomDatePlan> plans = new ArrayList<>();
        Set<SlotNumber> allSlotNumbers = new LinkedHashSet<>();

        for (Map.Entry<LocalDate, LocalDateTime> dateEntry : uniqueDates.entrySet()) {
            LocalDate date = dateEntry.getKey();
            LocalDateTime dateTime = dateEntry.getValue();
            for (RoomNumber roomNumber : rooms) {
                SlotsCalculator slotsCalculator = slotsRoomSpecification
                        .getCalculatorByRoomName(roomNumber)
                        .choose(dateTime);
                List<SlotNumber> slotIds = slotsCalculator.generateSlotIds();
                allSlotNumbers.addAll(slotIds);
                plans.add(new RoomDatePlan(date, roomNumber, slotsCalculator, slotIds));
            }
        }

        return new ReservationSchedule(
                dormitoryId,
                uniqueDates.keySet(),
                rooms,
                requestedStatuses,
                plans,
                allSlotNumbers
        );
    }

    boolean hasWork() {
        return !requestedStatuses.isEmpty() && !dates.isEmpty();
    }

    boolean hasSlotsToFetch() {
        return !allSlotNumbers.isEmpty();
    }

    List<SlotNumber> slotNumbers() {
        return new ArrayList<>(allSlotNumbers);
    }

    List<LocalDate> dates() {
        return new ArrayList<>(dates);
    }

    List<ReservationStatus> requiredPersistedStatuses() {
        return (requestedStatuses.contains(ReservationStatus.OPEN)
                || requestedStatuses.contains(ReservationStatus.RESERVED))
                ? List.of(ReservationStatus.RESERVED, ReservationStatus.ACCEPTED)
                : List.of(ReservationStatus.ACCEPTED);
    }

    void resolve(List<TermSnapshot> termSnapshots,
                 ReservationViewer viewer,
                 ReservationAccessPolicy accessPolicy) {
        resolvedByPlan.clear();
        requiredResidentIds.clear();
        requiredStaffIds.clear();

        Map<SlotKey, List<TermSnapshot>> snapshotsByKey = termSnapshots.stream()
                .collect(Collectors.groupingBy(snapshot -> new SlotKey(snapshot.startDate(), snapshot.id())));

        for (RoomDatePlan plan : plans) {
            List<ResolvedSlot> resolvedSlots = new ArrayList<>();
            for (SlotNumber slotId : plan.slotNumbers()) {
                ReservationId expectedId = new ReservationId(dormitoryId, plan.roomNumber(), slotId);
                List<TermSnapshot> slotSnapshots = snapshotsByKey.get(new SlotKey(plan.date(), expectedId));
                resolveSlot(expectedId, plan.date(), slotSnapshots, viewer, accessPolicy)
                        .ifPresent(resolved -> {
                            resolvedSlots.add(resolved);
                            collectRequiredProfiles(resolved);
                        });
            }
            resolvedByPlan.add(new ResolvedRoomDate(plan, resolvedSlots));
        }
    }

    private Optional<ResolvedSlot> resolveSlot(ReservationId expectedId,
                                               LocalDate date,
                                               List<TermSnapshot> slotSnapshots,
                                               ReservationViewer viewer,
                                               ReservationAccessPolicy accessPolicy) {
        // 1. No entries in DB -> slot is OPEN
        if (slotSnapshots == null || slotSnapshots.isEmpty()) {
            if (requestedStatuses.contains(ReservationStatus.OPEN)) {
                return Optional.of(new ResolvedSlot(TermSnapshot.createOpenTerm(expectedId, date), List.of()));
            }
            return Optional.empty();
        }

        // 2. If the slot already has an accepted reservation -> ACCEPTED wins (single owner)
        Optional<TermSnapshot> accepted = slotSnapshots.stream()
                .filter(s -> s.status() == ReservationStatus.ACCEPTED)
                .findFirst();
        if (accepted.isPresent()) {
            TermSnapshot acceptedSnapshot = accepted.get();
            if (requestedStatuses.contains(ReservationStatus.ACCEPTED)
                    && accessPolicy.canView(acceptedSnapshot, viewer)) {
                List<ResidentId> owners = acceptedSnapshot.ownerId() != null
                        ? List.of(acceptedSnapshot.ownerId())
                        : List.of();
                return Optional.of(new ResolvedSlot(acceptedSnapshot, owners));
            }
            return Optional.empty();
        }

        // 3. Otherwise there are 1+ RESERVED entries -> show slot as RESERVED with only visible owners
        if (requestedStatuses.contains(ReservationStatus.RESERVED)) {
            TermSnapshot representative = slotSnapshots.getFirst();
            List<ResidentId> owners = slotSnapshots.stream()
                    .filter(s -> accessPolicy.canView(s, viewer))
                    .map(TermSnapshot::ownerId)
                    .filter(Objects::nonNull)
                    .distinct()
                    .toList();
            return Optional.of(new ResolvedSlot(representative, owners));
        }

        return Optional.empty();
    }

    private void collectRequiredProfiles(ResolvedSlot resolvedSlot) {
        requiredResidentIds.addAll(resolvedSlot.ownerIds());
        if (resolvedSlot.representative().acceptedById() != null) {
            requiredStaffIds.add(resolvedSlot.representative().acceptedById());
        }
    }

    List<ResidentId> requiredResidentIds() {
        return new ArrayList<>(requiredResidentIds);
    }

    List<StaffId> requiredStaffIds() {
        return new ArrayList<>(requiredStaffIds);
    }

    Map<LocalDate, Map<String, List<ReservationDTO>>> buildEmptyResults() {
        Map<LocalDate, Map<String, List<ReservationDTO>>> emptyResults = new LinkedHashMap<>();
        for (LocalDate date : dates) {
            Map<String, List<ReservationDTO>> emptyRooms = new HashMap<>();
            for (RoomNumber roomNumber : rooms) {
                emptyRooms.put(roomNumber.toString(), List.of());
            }
            emptyResults.put(date, emptyRooms);
        }
        return emptyResults;
    }

    Map<LocalDate, Map<String, List<ReservationDTO>>> toResultMap(
            Map<ResidentId, ResidentDto> residentsById,
            Map<StaffId, StaffDto> staffById,
            ReservationDtoMapper.Factory dtoFactory
    ) {
        Map<LocalDate, Map<String, List<ReservationDTO>>> resultsByDate = new LinkedHashMap<>();
        for (LocalDate date : dates) {
            resultsByDate.put(date, new HashMap<>());
        }

        for (ResolvedRoomDate resolved : resolvedByPlan) {
            RoomDatePlan plan = resolved.plan();
            List<ReservationDTO> dtos = resolved.resolvedSlots().stream()
                    .map(slot -> dtoFactory.toDto(
                            slot.representative(),
                            plan.slotsCalculator().calculateSlotHoursById(slot.representative().id().slotNumber()),
                            slot.ownerIds().stream().map(residentsById::get).toList(),
                            slot.representative().acceptedById() != null
                                    ? staffById.get(slot.representative().acceptedById())
                                    : null
                    ))
                    .toList();
            resultsByDate.get(plan.date()).put(plan.roomNumber().toString(), dtos);
        }

        return resultsByDate;
    }
}
