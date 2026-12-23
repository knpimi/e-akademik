package pl.grupanet.eakademik.reservation.services;

import lombok.NonNull;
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
import pl.grupanet.eakademik.reservation.services.dto.ReservationByRoomsDTO;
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
        SlotKey {
            Objects.requireNonNull(date, "Slot key date is required");
            Objects.requireNonNull(reservationId, "Slot key reservation id is required");
        }
    }

    private record RoomDatePlan(LocalDate date,
                                RoomNumber roomNumber,
                                SlotsCalculator slotsCalculator,
                                List<SlotNumber> slotNumbers) {
        RoomDatePlan {
            Objects.requireNonNull(date, "Plan date is required");
            Objects.requireNonNull(roomNumber, "Plan room number is required");
            Objects.requireNonNull(slotsCalculator, "Plan slots calculator is required");
            Objects.requireNonNull(slotNumbers, "Plan slot numbers are required");
            slotNumbers = List.copyOf(slotNumbers);
        }
    }

    private record ResolvedSlot(TermSnapshot representative, List<ResidentId> ownerIds) {
        ResolvedSlot {
            Objects.requireNonNull(representative, "Resolved slot representative is required");
            Objects.requireNonNull(ownerIds, "Resolved slot owner ids are required");
            ownerIds = List.copyOf(ownerIds);
        }
    }

    private record ResolvedRoomDate(RoomDatePlan plan, List<ResolvedSlot> resolvedSlots) {
        ResolvedRoomDate {
            Objects.requireNonNull(plan, "Resolved room date plan is required");
            Objects.requireNonNull(resolvedSlots, "Resolved slots are required");
            resolvedSlots = List.copyOf(resolvedSlots);
        }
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

    private ReservationSchedule(@NonNull DormitoryId dormitoryId,
                                @NonNull Set<LocalDate> dates,
                                @NonNull List<RoomNumber> rooms,
                                @NonNull Set<ReservationStatus> requestedStatuses,
                                @NonNull List<RoomDatePlan> plans,
                                @NonNull Set<SlotNumber> allSlotNumbers) {
        if (dates.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("Schedule dates cannot contain null");
        }
        if (rooms.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("Schedule rooms cannot contain null");
        }
        if (requestedStatuses.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("Requested statuses cannot contain null");
        }
        if (plans.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("Schedule plans cannot contain null");
        }
        if (allSlotNumbers.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("Slot numbers cannot contain null");
        }

        Set<LocalDate> copiedDates = Collections.unmodifiableSet(new LinkedHashSet<>(dates));
        List<RoomNumber> copiedRooms = List.copyOf(rooms);
        Set<ReservationStatus> copiedStatuses = Set.copyOf(requestedStatuses);
        List<RoomDatePlan> copiedPlans = List.copyOf(plans);
        Set<SlotNumber> copiedSlotNumbers = Collections.unmodifiableSet(new LinkedHashSet<>(allSlotNumbers));

        for (RoomDatePlan plan : copiedPlans) {
            if (!copiedDates.contains(plan.date())) {
                throw new IllegalArgumentException("Plan date is not part of schedule dates: " + plan.date());
            }
            if (!copiedRooms.contains(plan.roomNumber())) {
                throw new IllegalArgumentException("Plan room is not part of schedule rooms: " + plan.roomNumber());
            }
            if (!copiedSlotNumbers.containsAll(plan.slotNumbers())) {
                throw new IllegalArgumentException("Plan contains slot numbers not registered in schedule");
            }
        }

        this.dormitoryId = dormitoryId;
        this.dates = copiedDates;
        this.rooms = copiedRooms;
        this.requestedStatuses = copiedStatuses;
        this.plans = copiedPlans;
        this.allSlotNumbers = copiedSlotNumbers;
    }

    static ReservationSchedule plan(@NonNull DormitoryId dormitoryId,
                                    @NonNull Map<LocalDate, LocalDateTime> uniqueDates,
                                    @NonNull List<RoomNumber> rooms,
                                    @NonNull SlotsRoomSpecification slotsRoomSpecification,
                                    @NonNull Set<ReservationStatus> requestedStatuses) {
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

    void resolve(@NonNull List<TermSnapshot> termSnapshots,
                 @NonNull ReservationViewer viewer,
                 @NonNull ReservationAccessPolicy accessPolicy) {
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

    ReservationScheduleResult emptyResult() {
        HashMap<LocalDate, ReservationByRoomsDTO> emptyResults = new LinkedHashMap<>();
        for (LocalDate date : dates) {
            HashMap<String, List<ReservationDTO>> emptyRooms = new HashMap<>();
            for (RoomNumber roomNumber : rooms) {
                emptyRooms.put(roomNumber.toString(), List.of());
            }
            emptyResults.put(date, new ReservationByRoomsDTO(emptyRooms));
        }
        return new ReservationScheduleResult(emptyResults);
    }

    ReservationScheduleResult toResult(@NonNull Map<ResidentId, ResidentDto> residentsById,
                                       @NonNull Map<StaffId, StaffDto> staffById,
                                       @NonNull ReservationDtoMapper.Factory dtoFactory) {
        HashMap<LocalDate, ReservationByRoomsDTO> resultsByDate = new LinkedHashMap<>();
        for (LocalDate date : dates) {
            resultsByDate.put(date, new ReservationByRoomsDTO(new HashMap<>()));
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
            resultsByDate.get(plan.date()).rooms().put(plan.roomNumber().toString(), dtos);
        }

        return new ReservationScheduleResult(resultsByDate);
    }
}
