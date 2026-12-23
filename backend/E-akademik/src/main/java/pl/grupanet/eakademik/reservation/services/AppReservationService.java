package pl.grupanet.eakademik.reservation.services;

import lombok.NonNull;
import org.commons.DormitoryId;
import org.commons.RoomNumber;
import org.commons.SlotNumber;
import org.commons.time.TimeSlot;
import org.commons.users.ResidentId;
import org.commons.users.StaffId;
import org.springframework.security.access.AccessDeniedException;
import pl.grupanet.eakademik.dormitory.DormitorySpecification;
import pl.grupanet.eakademik.dormitory.repositories.DormitoryRepository;
import pl.grupanet.eakademik.dormitory.slots.SlotsCalculator;
import pl.grupanet.eakademik.dormitory.slots.SlotsRoomSpecification;
import pl.grupanet.eakademik.reservation.ReservationId;
import pl.grupanet.eakademik.reservation.ReservationRepository;
import pl.grupanet.eakademik.reservation.dto.ReservationStatus;
import pl.grupanet.eakademik.reservation.dto.TermSnapshot;
import pl.grupanet.eakademik.reservation.services.dto.ReservationByDateDTO;
import pl.grupanet.eakademik.reservation.services.dto.ReservationByRoomsDTO;
import pl.grupanet.eakademik.reservation.services.dto.ReservationDTO;
import pl.grupanet.eakademik.user.UserProfileRepository;
import pl.grupanet.eakademik.user.dto.ResidentDto;
import pl.grupanet.eakademik.user.dto.ResidentIdDto;
import pl.grupanet.eakademik.user.dto.StaffDto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

public abstract class AppReservationService implements ReservationService {

    public static final int MAX_DATES_PER_REQUEST = 31;

    private record UserData(DormitoryId dormitoryId, boolean isStaff) {
    }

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

    protected final UserProfileRepository userProfileRepository;
    protected final ReservationRepository reservationRepository;
    protected final BaseReservationContext reservationContext;
    protected final DormitoryRepository dormitoryRepository;

    protected AppReservationService(UserProfileRepository userProfileRepository,
                                    ReservationRepository reservationRepository,
                                    BaseReservationContext reservationContext,
                                    DormitoryRepository dormitoryRepository) {
        this.userProfileRepository = userProfileRepository;
        this.reservationRepository = reservationRepository;
        this.reservationContext = reservationContext;
        this.dormitoryRepository = dormitoryRepository;
    }

    protected AppReservationService(UserProfileRepository userProfileRepository,
                                    ReservationRepository reservationRepository,
                                    DormitoryRepository dormitoryRepository) {
        this.userProfileRepository = userProfileRepository;
        this.reservationRepository = reservationRepository;
        this.dormitoryRepository = dormitoryRepository;
        this.reservationContext = new BaseReservationContext(userProfileRepository, dormitoryRepository) {
            @Override
            protected SlotsRoomSpecification getSlotsRoomSpecification(DormitorySpecification specification) {
                return AppReservationService.this.getSlotsRoomSpecification(specification);
            }
        };
    }

    protected SlotsRoomSpecification getSlotsRoomSpecification(DormitorySpecification specification) {
        return specification.slotsRoomSpecification();
    }

    protected ReservationContextSnapshot prepareContext(UUID residentUUID, LocalDateTime reservationDate,
                                                        String roomToReserveId, int slotNumberId) {
        return reservationContext.prepareContext(residentUUID, reservationDate, roomToReserveId, slotNumberId);
    }

    @Override
    public List<ReservationDTO> findReservations(UUID finderUUID, LocalDateTime reservationDate,
                                                 String roomToReserveId, List<ReservationStatus> statuses) {
        if (reservationDate == null) {
            throw new IllegalArgumentException("Reservation date is required");
        }
        UserData userData = resolveUserData(finderUUID);
        DormitorySpecification specification = dormitoryRepository.get(userData.dormitoryId());
        RoomNumber roomNumber = new RoomNumber(roomToReserveId);

        Map<LocalDate, Map<String, List<ReservationDTO>>> results = fetchReservationsBatched(
                specification,
                userData,
                finderUUID,
                List.of(reservationDate),
                List.of(roomNumber),
                statuses
        );

        return results
                .getOrDefault(reservationDate.toLocalDate(), Map.of())
                .getOrDefault(roomNumber.toString(), List.of());
    }

    @Override
    public ReservationByRoomsDTO findReservations(UUID finderUUID, LocalDateTime reservationDate,
                                                  List<ReservationStatus> statuses) {
        if (reservationDate == null) {
            throw new IllegalArgumentException("Reservation date is required");
        }
        UserData userData = resolveUserData(finderUUID);
        DormitorySpecification specification = dormitoryRepository.get(userData.dormitoryId());
        List<RoomNumber> rooms = getSlotsRoomSpecification(specification).getRooms();

        Map<LocalDate, Map<String, List<ReservationDTO>>> results = fetchReservationsBatched(
                specification,
                userData,
                finderUUID,
                List.of(reservationDate),
                rooms,
                statuses
        );

        return new ReservationByRoomsDTO(new HashMap<>(results.getOrDefault(reservationDate.toLocalDate(), Map.of())));
    }

    @Override
    public ReservationByDateDTO findReservations(UUID finderUUID, List<LocalDateTime> reservationDates,
                                                 List<ReservationStatus> statuses) {
        validateReservationDates(reservationDates);
        if (reservationDates.isEmpty()) {
            return new ReservationByDateDTO(new HashMap<>());
        }

        UserData userData = resolveUserData(finderUUID);
        DormitorySpecification specification = dormitoryRepository.get(userData.dormitoryId());
        List<RoomNumber> rooms = getSlotsRoomSpecification(specification).getRooms();

        Map<LocalDate, Map<String, List<ReservationDTO>>> results = fetchReservationsBatched(
                specification,
                userData,
                finderUUID,
                reservationDates,
                rooms,
                statuses
        );

        HashMap<LocalDate, ReservationByRoomsDTO> dates = new HashMap<>();
        for (Map.Entry<LocalDate, Map<String, List<ReservationDTO>>> entry : results.entrySet()) {
            dates.put(entry.getKey(), new ReservationByRoomsDTO(new HashMap<>(entry.getValue())));
        }

        return new ReservationByDateDTO(dates);
    }

    private void validateReservationDates(List<LocalDateTime> reservationDates) {
        if (reservationDates == null) {
            throw new IllegalArgumentException("Reservation dates are required");
        }
        if (reservationDates.size() > MAX_DATES_PER_REQUEST) {
            throw new IllegalArgumentException(
                    "Too many dates requested. Maximum allowed is " + MAX_DATES_PER_REQUEST
            );
        }
        if (reservationDates.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("Reservation dates cannot contain null");
        }
    }

    private Map<LocalDate, Map<String, List<ReservationDTO>>> fetchReservationsBatched(
            DormitorySpecification specification,
            UserData userData,
            UUID finderUUID,
            List<LocalDateTime> reservationDates,
            List<RoomNumber> rooms,
            List<ReservationStatus> statuses
    ) {
        DormitoryId dormitoryId = userData.dormitoryId();
        Set<ReservationStatus> effectiveStatuses = statuses == null
                ? Set.of()
                : statuses.stream().filter(Objects::nonNull).collect(Collectors.toSet());
        SlotsRoomSpecification slotsRoomSpecification = getSlotsRoomSpecification(specification);

        Map<LocalDate, LocalDateTime> uniqueDates = new LinkedHashMap<>();
        for (LocalDateTime dateTime : reservationDates) {
            uniqueDates.putIfAbsent(dateTime.toLocalDate(), dateTime);
        }

        if (effectiveStatuses.isEmpty() || uniqueDates.isEmpty()) {
            return buildEmptyResults(uniqueDates.keySet(), rooms);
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

        List<ReservationStatus> dbStatuses = (effectiveStatuses.contains(ReservationStatus.OPEN)
                || effectiveStatuses.contains(ReservationStatus.RESERVED))
                ? List.of(ReservationStatus.RESERVED, ReservationStatus.ACCEPTED)
                : List.of(ReservationStatus.ACCEPTED);

        List<TermSnapshot> termSnapshots = allSlotNumbers.isEmpty()
                ? List.of()
                : reservationRepository.findAllTermsForSlotAndDate(
                        dormitoryId,
                        new ArrayList<>(allSlotNumbers),
                        dbStatuses,
                        new ArrayList<>(uniqueDates.keySet())
                );

        Map<SlotKey, List<TermSnapshot>> snapshotsByKey = termSnapshots.stream()
                .collect(Collectors.groupingBy(snapshot -> new SlotKey(snapshot.startDate(), snapshot.id())));

        List<ResolvedRoomDate> resolvedByPlan = new ArrayList<>(plans.size());
        Set<ResidentId> allResidentIds = new LinkedHashSet<>();
        Set<StaffId> allStaffIds = new LinkedHashSet<>();

        for (RoomDatePlan plan : plans) {
            List<ResolvedSlot> resolvedSlots = new ArrayList<>();
            for (SlotNumber slotId : plan.slotNumbers()) {
                ReservationId expectedId = new ReservationId(dormitoryId, plan.roomNumber(), slotId);
                List<TermSnapshot> slotSnapshots = snapshotsByKey.get(new SlotKey(plan.date(), expectedId));

                // 1. No entries in DB -> slot is OPEN
                if (slotSnapshots == null || slotSnapshots.isEmpty()) {
                    if (effectiveStatuses.contains(ReservationStatus.OPEN)) {
                        resolvedSlots.add(new ResolvedSlot(
                                TermSnapshot.createOpenTerm(expectedId, plan.date()),
                                List.of()
                        ));
                    }
                    continue;
                }

                // 2. If the slot already has an accepted reservation -> ACCEPTED wins (single owner)
                Optional<TermSnapshot> accepted = slotSnapshots.stream()
                        .filter(s -> s.status() == ReservationStatus.ACCEPTED)
                        .findFirst();
                if (accepted.isPresent()) {
                    TermSnapshot acceptedSnapshot = accepted.get();
                    if (effectiveStatuses.contains(ReservationStatus.ACCEPTED)
                            && isVisibleForUser(acceptedSnapshot, finderUUID, userData.isStaff())) {
                        List<ResidentId> owners = acceptedSnapshot.ownerId() != null
                                ? List.of(acceptedSnapshot.ownerId())
                                : List.of();
                        resolvedSlots.add(new ResolvedSlot(acceptedSnapshot, owners));
                        allResidentIds.addAll(owners);
                        if (acceptedSnapshot.acceptedById() != null) {
                            allStaffIds.add(acceptedSnapshot.acceptedById());
                        }
                    }
                    continue;
                }

                // 3. Otherwise there are 1+ RESERVED entries -> show slot as RESERVED with only visible owners
                if (effectiveStatuses.contains(ReservationStatus.RESERVED)) {
                    TermSnapshot representative = slotSnapshots.getFirst();
                    List<ResidentId> owners = slotSnapshots.stream()
                            .filter(s -> isVisibleForUser(s, finderUUID, userData.isStaff()))
                            .map(TermSnapshot::ownerId)
                            .filter(Objects::nonNull)
                            .distinct()
                            .toList();
                    resolvedSlots.add(new ResolvedSlot(representative, owners));
                    allResidentIds.addAll(owners);
                    if (representative.acceptedById() != null) {
                        allStaffIds.add(representative.acceptedById());
                    }
                }
            }
            resolvedByPlan.add(new ResolvedRoomDate(plan, resolvedSlots));
        }

        Map<ResidentId, ResidentDto> residentsById = allResidentIds.isEmpty()
                ? Map.of()
                : userProfileRepository.findByResidentIds(new ArrayList<>(allResidentIds));

        Map<StaffId, StaffDto> staffById = allStaffIds.isEmpty()
                ? Map.of()
                : userProfileRepository.findByStaffIds(new ArrayList<>(allStaffIds));

        Map<LocalDate, Map<String, List<ReservationDTO>>> resultsByDate = new LinkedHashMap<>();
        for (LocalDate date : uniqueDates.keySet()) {
            resultsByDate.put(date, new HashMap<>());
        }

        for (ResolvedRoomDate resolved : resolvedByPlan) {
            RoomDatePlan plan = resolved.plan();
            List<ReservationDTO> dtos = resolved.resolvedSlots().stream()
                    .map(slot -> toDto(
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

    private Map<LocalDate, Map<String, List<ReservationDTO>>> buildEmptyResults(Set<LocalDate> dates,
                                                                                List<RoomNumber> rooms) {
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

    private boolean isVisibleForUser(TermSnapshot snapshot, UUID finderUUID, boolean isStaff) {
        if (isStaff || snapshot.ownerId() == null) {
            return true;
        }
        return snapshot.ownerId().equals(new ResidentId(finderUUID));
    }

    private UserData resolveUserData(@NonNull UUID finderUUID) {
        try {
            ResidentDto residentDto = userProfileRepository.findByResidentId(new ResidentId(finderUUID));
            return new UserData(residentDto.dormitoryId(), false);
        } catch (Exception e) {
            StaffDto staffDto = userProfileRepository.findByStaffId(new StaffId(finderUUID));
            return new UserData(staffDto.dormitoryId(), true);
        }
    }

    @Override
    public ReservationDTO reserve(UUID residentUUID, LocalDateTime reservationDate,
                                  String roomToReserveId, int slotNumberId) {
        ReservationContextSnapshot context = prepareContext(
                residentUUID, reservationDate, roomToReserveId, slotNumberId
        );

        TermSnapshot termSnapshot = reservationRepository.reserve(
                context.reservationId(),
                context.residentDto().id(),
                reservationDate.toLocalDate()
        );

        return toDto(termSnapshot, context.timeSlot(), List.of(context.residentDto()), null);
    }

    @Override
    public ReservationDTO accept(UUID residentUUID, UUID staffUUID, LocalDateTime reservationDate,
                                 String roomToReserveId, int slotNumberId) {
        ReservationContextSnapshot context = prepareContext(
                residentUUID, reservationDate, roomToReserveId, slotNumberId
        );
        StaffDto staffDto = userProfileRepository.findByStaffId(new StaffId(staffUUID));
        validateStaffDormitoryAccess(staffDto, context.reservationId().dormitoryId());

        TermSnapshot termSnapshot = reservationRepository.accept(
                context.reservationId(),
                context.residentDto().id(),
                staffDto.id(),
                reservationDate.toLocalDate()
        );

        return toDto(termSnapshot, context.timeSlot(), List.of(context.residentDto()), staffDto);
    }

    @Override
    public ReservationDTO cancelByStaff(UUID residentUUID, UUID staffUUID, LocalDateTime reservationDate,
                                        String roomToReserveId, int slotNumberId) {
        ReservationContextSnapshot context = prepareContext(
                residentUUID, reservationDate, roomToReserveId, slotNumberId
        );
        StaffDto staffDto = userProfileRepository.findByStaffId(new StaffId(staffUUID));
        validateStaffDormitoryAccess(staffDto, context.reservationId().dormitoryId());

        TermSnapshot termSnapshot = reservationRepository.cancelByStaff(
                context.reservationId(),
                context.residentDto().id(),
                staffDto.id(),
                reservationDate.toLocalDate()
        );

        return toDto(termSnapshot, context.timeSlot(), List.of(context.residentDto()), staffDto);
    }

    protected void validateStaffDormitoryAccess(StaffDto staffDto, DormitoryId reservationDormitoryId) {
        if (!staffDto.dormitoryId().equals(reservationDormitoryId)) {
            throw new AccessDeniedException("Staff member does not belong to the reservation's dormitory");
        }
    }

    @Override
    public ReservationDTO cancelByOwner(UUID residentUUID, LocalDateTime reservationDate,
                                        String roomToReserveId, int slotNumberId) {
        ReservationContextSnapshot context = prepareContext(
                residentUUID, reservationDate, roomToReserveId, slotNumberId
        );

        TermSnapshot termSnapshot = reservationRepository.cancelByOwner(
                context.reservationId(),
                context.residentDto().id(),
                reservationDate.toLocalDate()
        );

        return toDto(termSnapshot, context.timeSlot(), List.of(context.residentDto()), null);
    }

    protected ReservationDTO toDto(@NonNull TermSnapshot termSnapshot,
                                   @NonNull TimeSlot timeSlot,
                                   @NonNull List<ResidentDto> residentDtos,
                                   StaffDto approvedBy) {
        ReservationId reservationId = termSnapshot.id();
        List<ResidentIdDto> reservedBy = residentDtos.stream()
                .filter(Objects::nonNull)
                .map(ResidentDto::toCommonDto)
                .toList();
        return new ReservationDTO(
                reservationId.roomNumber().toString(),
                timeSlot,
                reservationId.slotNumber().getNumberAsInt(),
                termSnapshot.status(),
                reservedBy,
                approvedBy != null ? approvedBy.toCommonDto() : null
        );
    }
}
