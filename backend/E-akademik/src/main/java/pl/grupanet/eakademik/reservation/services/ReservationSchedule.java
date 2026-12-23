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
 * Immutable aggregate coordinating slot planning, conflict/status resolution (ACCEPTED > RESERVED > OPEN),
 * visibility filtering, and DTO projection across a non-empty set of dates and requested statuses in a dormitory.
 */
class ReservationSchedule {

    private record SlotKey(LocalDate date, ReservationId reservationId) {
        SlotKey {
            Objects.requireNonNull(date, "Slot key date is required");
            Objects.requireNonNull(reservationId, "Slot key reservation id is required");
        }
    }

    private record RoomDateKey(LocalDate date, RoomNumber roomNumber) {
        RoomDateKey {
            Objects.requireNonNull(date, "Date is required");
            Objects.requireNonNull(roomNumber, "Room number is required");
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
            if (slotNumbers.stream().anyMatch(Objects::isNull)) {
                throw new IllegalArgumentException("Plan slot numbers cannot contain null");
            }
            if (new HashSet<>(slotNumbers).size() != slotNumbers.size()) {
                throw new IllegalArgumentException("Plan slot numbers cannot contain duplicates");
            }
            slotNumbers = List.copyOf(slotNumbers);
        }
    }

    private record ResolvedSlot(TermSnapshot representative, List<ResidentId> ownerIds) {
        ResolvedSlot {
            Objects.requireNonNull(representative, "Resolved slot representative is required");
            Objects.requireNonNull(ownerIds, "Resolved slot owner ids are required");
            if (ownerIds.stream().anyMatch(Objects::isNull)) {
                throw new IllegalArgumentException("Resolved slot owner ids cannot contain null");
            }
            if (new HashSet<>(ownerIds).size() != ownerIds.size()) {
                throw new IllegalArgumentException("Resolved slot owner ids cannot contain duplicates");
            }
            if (representative.status() == ReservationStatus.OPEN && !ownerIds.isEmpty()) {
                throw new IllegalArgumentException("OPEN slot cannot have owners");
            }
            if (representative.status() == ReservationStatus.ACCEPTED && ownerIds.size() > 1) {
                throw new IllegalArgumentException("ACCEPTED slot cannot have more than one owner");
            }
            ownerIds = List.copyOf(ownerIds);
        }
    }

    private record ResolvedRoomDate(RoomDatePlan plan, List<ResolvedSlot> resolvedSlots) {
        ResolvedRoomDate {
            Objects.requireNonNull(plan, "Resolved room date plan is required");
            Objects.requireNonNull(resolvedSlots, "Resolved slots are required");
            if (resolvedSlots.stream().anyMatch(Objects::isNull)) {
                throw new IllegalArgumentException("Resolved slots cannot contain null");
            }
            resolvedSlots = List.copyOf(resolvedSlots);
        }
    }

    static final class Resolved {
        private final Set<LocalDate> dates;
        private final List<ResolvedRoomDate> resolvedByPlan;
        private final List<ResidentId> requiredResidentIds;
        private final List<StaffId> requiredStaffIds;

        private Resolved(Set<LocalDate> dates,
                         List<ResolvedRoomDate> resolvedByPlan,
                         Set<ResidentId> requiredResidentIds,
                         Set<StaffId> requiredStaffIds) {
            this.dates = dates;
            this.resolvedByPlan = List.copyOf(resolvedByPlan);
            this.requiredResidentIds = List.copyOf(requiredResidentIds);
            this.requiredStaffIds = List.copyOf(requiredStaffIds);
        }

        List<ResidentId> requiredResidentIds() {
            return requiredResidentIds;
        }

        List<StaffId> requiredStaffIds() {
            return requiredStaffIds;
        }

        ReservationScheduleResult toResult(@NonNull Map<ResidentId, ResidentDto> residentsById,
                                           @NonNull Map<StaffId, StaffDto> staffById,
                                           @NonNull ReservationDtoMapper.Factory dtoFactory) {
            HashMap<LocalDate, ReservationByRoomsDTO> resultsByDate = new LinkedHashMap<>();
            for (LocalDate date : dates) {
                resultsByDate.put(date, new ReservationByRoomsDTO(new HashMap<>()));
            }

            for (ResolvedRoomDate resolvedRoomDate : resolvedByPlan) {
                RoomDatePlan plan = resolvedRoomDate.plan();
                List<ReservationDTO> dtos = resolvedRoomDate.resolvedSlots().stream()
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

    private final DormitoryId dormitoryId;
    private final Set<LocalDate> dates;
    private final List<RoomNumber> rooms;
    private final Set<ReservationStatus> requestedStatuses;
    private final List<RoomDatePlan> plans;
    private final Set<SlotNumber> allSlotNumbers;

    private ReservationSchedule(@NonNull DormitoryId dormitoryId,
                                @NonNull Set<LocalDate> dates,
                                @NonNull List<RoomNumber> rooms,
                                @NonNull Set<ReservationStatus> requestedStatuses,
                                @NonNull List<RoomDatePlan> plans,
                                @NonNull Set<SlotNumber> allSlotNumbers) {
        validateNonEmptyCollection(dates, "Schedule dates");
        if (dates.size() > AppReservationService.MAX_DATES_PER_REQUEST) {
            throw new IllegalArgumentException(
                    "Schedule dates exceed maximum allowed limit of " + AppReservationService.MAX_DATES_PER_REQUEST
            );
        }
        validateNoNullElements(rooms, "Schedule rooms");
        if (new HashSet<>(rooms).size() != rooms.size()) {
            throw new IllegalArgumentException("Schedule rooms cannot contain duplicates");
        }
        validateNonEmptyCollection(requestedStatuses, "Requested statuses");
        validateNoNullElements(plans, "Schedule plans");
        validateNoNullElements(allSlotNumbers, "Slot numbers");

        Set<LocalDate> copiedDates = Collections.unmodifiableSet(new LinkedHashSet<>(dates));
        List<RoomNumber> copiedRooms = List.copyOf(rooms);
        Set<ReservationStatus> copiedStatuses = Set.copyOf(requestedStatuses);
        List<RoomDatePlan> copiedPlans = List.copyOf(plans);
        Set<SlotNumber> copiedSlotNumbers = Collections.unmodifiableSet(new LinkedHashSet<>(allSlotNumbers));

        if (!copiedRooms.isEmpty() && copiedPlans.isEmpty()) {
            throw new IllegalArgumentException("Schedule plans cannot be empty when rooms are provided");
        }
        int expectedPlansCount = copiedDates.size() * copiedRooms.size();
        if (copiedPlans.size() != expectedPlansCount) {
            throw new IllegalArgumentException(
                    "Schedule must contain exactly one plan per (date, room) pair"
            );
        }

        Set<RoomDateKey> seenRoomDates = new HashSet<>();
        for (RoomDatePlan plan : copiedPlans) {
            if (!copiedDates.contains(plan.date())) {
                throw new IllegalArgumentException("Plan date is not part of schedule dates: " + plan.date());
            }
            if (!copiedRooms.contains(plan.roomNumber())) {
                throw new IllegalArgumentException("Plan room is not part of schedule rooms: " + plan.roomNumber());
            }
            if (!seenRoomDates.add(new RoomDateKey(plan.date(), plan.roomNumber()))) {
                throw new IllegalArgumentException(
                        "Duplicate plan for date " + plan.date() + " and room " + plan.roomNumber()
                );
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
        if (uniqueDates.isEmpty()) {
            throw new IllegalArgumentException("Schedule dates cannot be empty");
        }
        if (uniqueDates.size() > AppReservationService.MAX_DATES_PER_REQUEST) {
            throw new IllegalArgumentException(
                    "Schedule dates exceed maximum allowed limit of " + AppReservationService.MAX_DATES_PER_REQUEST
            );
        }
        validateNonEmptyCollection(requestedStatuses, "Requested statuses");
        validateNoNullElements(rooms, "Schedule rooms");
        List<RoomNumber> distinctRooms = rooms.stream().distinct().toList();

        List<RoomDatePlan> plans = new ArrayList<>();
        Set<SlotNumber> allSlotNumbers = new LinkedHashSet<>();

        for (Map.Entry<LocalDate, LocalDateTime> dateEntry : uniqueDates.entrySet()) {
            LocalDate date = dateEntry.getKey();
            LocalDateTime dateTime = dateEntry.getValue();
            if (date == null || dateTime == null) {
                throw new IllegalArgumentException("Schedule dates cannot contain null entries");
            }
            if (!date.equals(dateTime.toLocalDate())) {
                throw new IllegalArgumentException("Schedule date key does not match dateTime value: " + date);
            }
            for (RoomNumber roomNumber : distinctRooms) {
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
                distinctRooms,
                requestedStatuses,
                plans,
                allSlotNumbers
        );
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

    Resolved resolve(@NonNull List<TermSnapshot> termSnapshots,
                     @NonNull ReservationViewer viewer,
                     @NonNull ReservationAccessPolicy accessPolicy) {
        validateNoNullElements(termSnapshots, "Term snapshots");
        if (!viewer.dormitoryId().equals(dormitoryId)) {
            throw new IllegalArgumentException("Viewer does not belong to schedule dormitory");
        }
        for (TermSnapshot snapshot : termSnapshots) {
            if (!snapshot.id().dormitoryId().equals(dormitoryId)) {
                throw new IllegalArgumentException("Term snapshot belongs to a different dormitory");
            }
        }

        Map<SlotKey, List<TermSnapshot>> snapshotsByKey = termSnapshots.stream()
                .collect(Collectors.groupingBy(snapshot -> new SlotKey(snapshot.startDate(), snapshot.id())));

        List<ResolvedRoomDate> resolvedByPlan = new ArrayList<>(plans.size());
        Set<ResidentId> requiredResidentIds = new LinkedHashSet<>();
        Set<StaffId> requiredStaffIds = new LinkedHashSet<>();

        for (RoomDatePlan plan : plans) {
            List<ResolvedSlot> resolvedSlots = new ArrayList<>();
            for (SlotNumber slotId : plan.slotNumbers()) {
                ReservationId expectedId = new ReservationId(dormitoryId, plan.roomNumber(), slotId);
                List<TermSnapshot> slotSnapshots = snapshotsByKey.get(new SlotKey(plan.date(), expectedId));
                resolveSlot(expectedId, plan.date(), slotSnapshots, viewer, accessPolicy)
                        .ifPresent(resolvedSlot -> {
                            resolvedSlots.add(resolvedSlot);
                            requiredResidentIds.addAll(resolvedSlot.ownerIds());
                            if (resolvedSlot.representative().acceptedById() != null) {
                                requiredStaffIds.add(resolvedSlot.representative().acceptedById());
                            }
                        });
            }
            resolvedByPlan.add(new ResolvedRoomDate(plan, resolvedSlots));
        }

        return new Resolved(dates, resolvedByPlan, requiredResidentIds, requiredStaffIds);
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

    private static void validateNonEmptyCollection(Collection<?> collection, String name) {
        if (collection.isEmpty()) {
            throw new IllegalArgumentException(name + " cannot be empty");
        }
        validateNoNullElements(collection, name);
    }

    private static void validateNoNullElements(Collection<?> collection, String name) {
        if (collection.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException(name + " cannot contain null");
        }
    }
}
