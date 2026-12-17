package pl.grupanet.eakademik.reservation.services.laundry;

import lombok.NonNull;
import org.commons.DormitoryId;
import org.commons.RoomNumber;
import org.commons.SlotNumber;
import org.commons.time.TimeSlot;
import org.commons.users.ResidentId;
import org.commons.users.StaffId;
import pl.grupanet.eakademik.dormitory.DormitorySpecification;
import pl.grupanet.eakademik.dormitory.repositories.DormitoryRepository;
import pl.grupanet.eakademik.dormitory.slots.SlotsCalculator;
import pl.grupanet.eakademik.dormitory.slots.SlotsRoomSpecification;
import pl.grupanet.eakademik.reservation.LaundryReservationRepository;
import pl.grupanet.eakademik.reservation.ReservationId;
import pl.grupanet.eakademik.reservation.dto.ReservationStatus;
import pl.grupanet.eakademik.reservation.dto.TermSnapshot;
import pl.grupanet.eakademik.reservation.services.dto.ReservationByDateDTO;
import pl.grupanet.eakademik.reservation.services.dto.ReservationByRoomsDTO;
import pl.grupanet.eakademik.reservation.services.dto.ReservationDTO;
import pl.grupanet.eakademik.user.UserProfileRepository;
import pl.grupanet.eakademik.user.dto.ResidentDto;
import pl.grupanet.eakademik.user.dto.StaffDto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

class AppLaundryReservationService implements LaundryReservationService {

    static final int MAX_DATES_PER_REQUEST = 31;

    private record UserData(DormitoryId dormitoryId, boolean isStaff) {
    }

    private record SlotKey(LocalDate date, ReservationId reservationId) {
    }

    private record RoomDatePlan(LocalDate date,
                                RoomNumber roomNumber,
                                SlotsCalculator slotsCalculator,
                                List<SlotNumber> slotNumbers) {
    }

    private final UserProfileRepository userProfileRepository;
    private final LaundryReservationRepository laundryReservationRepository;
    private final ReservationContext reservationContext;
    private final DormitoryRepository dormitoryRepository;

    public AppLaundryReservationService(UserProfileRepository userProfileRepository,
                                        LaundryReservationRepository laundryReservationRepository,
                                        ReservationContext reservationContext,
                                        DormitoryRepository dormitoryRepository) {
        this.userProfileRepository = userProfileRepository;
        this.laundryReservationRepository = laundryReservationRepository;
        this.reservationContext = reservationContext;
        this.dormitoryRepository = dormitoryRepository;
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
        List<RoomNumber> rooms = specification.slotsRoomSpecification().getRooms();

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
        List<RoomNumber> rooms = specification.slotsRoomSpecification().getRooms();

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
        List<ReservationStatus> effectiveStatuses = statuses == null ? List.of() : statuses;
        SlotsRoomSpecification slotsRoomSpecification = specification.slotsRoomSpecification();

        Map<LocalDate, LocalDateTime> uniqueDates = new LinkedHashMap<>();
        for (LocalDateTime dateTime : reservationDates) {
            uniqueDates.putIfAbsent(dateTime.toLocalDate(), dateTime);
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

        List<TermSnapshot> termSnapshots = (allSlotNumbers.isEmpty() || uniqueDates.isEmpty())
                ? List.of()
                : laundryReservationRepository.findAllTermsForSlotAndDate(
                        dormitoryId,
                        new ArrayList<>(allSlotNumbers),
                        effectiveStatuses,
                        new ArrayList<>(uniqueDates.keySet())
                );

        Map<SlotKey, List<TermSnapshot>> snapshotsByKey = termSnapshots.stream()
                .collect(Collectors.groupingBy(snapshot -> new SlotKey(snapshot.startDate(), snapshot.id())));

        Map<RoomDatePlan, List<TermSnapshot>> visibleByPlan = new LinkedHashMap<>();
        Set<ResidentId> allResidentIds = new LinkedHashSet<>();
        Set<StaffId> allStaffIds = new LinkedHashSet<>();

        for (RoomDatePlan plan : plans) {
            List<TermSnapshot> visibleSnapshots = new ArrayList<>();
            for (SlotNumber slotId : plan.slotNumbers()) {
                ReservationId expectedId = new ReservationId(dormitoryId, plan.roomNumber(), slotId);
                List<TermSnapshot> slotSnapshots = snapshotsByKey.get(new SlotKey(plan.date(), expectedId));

                if (slotSnapshots == null || slotSnapshots.isEmpty()) {
                    TermSnapshot openTerm = TermSnapshot.createOpenTerm(expectedId, plan.date());
                    if (effectiveStatuses.contains(openTerm.status())) {
                        visibleSnapshots.add(openTerm);
                    }
                } else {
                    for (TermSnapshot termSnapshot : slotSnapshots) {
                        if (effectiveStatuses.contains(termSnapshot.status())
                                && isVisibleForUser(termSnapshot, finderUUID, userData.isStaff())) {
                            visibleSnapshots.add(termSnapshot);
                            if (termSnapshot.ownerId() != null) {
                                allResidentIds.add(termSnapshot.ownerId());
                            }
                            if (termSnapshot.acceptedById() != null) {
                                allStaffIds.add(termSnapshot.acceptedById());
                            }
                        }
                    }
                }
            }
            visibleByPlan.put(plan, visibleSnapshots);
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

        for (Map.Entry<RoomDatePlan, List<TermSnapshot>> entry : visibleByPlan.entrySet()) {
            RoomDatePlan plan = entry.getKey();
            List<ReservationDTO> dtos = entry.getValue().stream()
                    .map(snapshot -> toDto(
                            snapshot,
                            plan.slotsCalculator().calculateSlotHoursById(snapshot.id().slotNumber()),
                            snapshot.ownerId() != null ? residentsById.get(snapshot.ownerId()) : null,
                            snapshot.acceptedById() != null ? staffById.get(snapshot.acceptedById()) : null
                    ))
                    .toList();
            resultsByDate.get(plan.date()).put(plan.roomNumber().toString(), dtos);
        }

        return resultsByDate;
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
        ReservationContextDto context = reservationContext.prepareContext(
                residentUUID, reservationDate, roomToReserveId, slotNumberId
        );

        TermSnapshot termSnapshot = laundryReservationRepository.reserve(
                context.reservationId(),
                context.residentDto().id(),
                reservationDate.toLocalDate()
        );

        return toDto(termSnapshot, context.timeSlot(), context.residentDto(), null);
    }

    @Override
    public ReservationDTO accept(UUID residentUUID, UUID staffUUID, LocalDateTime reservationDate,
                                 String roomToReserveId, int slotNumberId) {
        ReservationContextDto context = reservationContext.prepareContext(
                residentUUID, reservationDate, roomToReserveId, slotNumberId
        );
        StaffDto staffDto = userProfileRepository.findByStaffId(new StaffId(staffUUID));

        TermSnapshot termSnapshot = laundryReservationRepository.accept(
                context.reservationId(),
                context.residentDto().id(),
                staffDto.id(),
                reservationDate.toLocalDate()
        );

        return toDto(termSnapshot, context.timeSlot(), context.residentDto(), staffDto);
    }

    @Override
    public ReservationDTO cancelByStaff(UUID residentUUID, UUID staffUUID, LocalDateTime reservationDate,
                                        String roomToReserveId, int slotNumberId) {
        ReservationContextDto context = reservationContext.prepareContext(
                residentUUID, reservationDate, roomToReserveId, slotNumberId
        );
        StaffDto staffDto = userProfileRepository.findByStaffId(new StaffId(staffUUID));

        TermSnapshot termSnapshot = laundryReservationRepository.cancelByStaff(
                context.reservationId(),
                context.residentDto().id(),
                staffDto.id(),
                reservationDate.toLocalDate()
        );

        return toDto(termSnapshot, context.timeSlot(), context.residentDto(), staffDto);
    }

    @Override
    public ReservationDTO cancelByOwner(UUID residentUUID, LocalDateTime reservationDate,
                                        String roomToReserveId, int slotNumberId) {
        ReservationContextDto context = reservationContext.prepareContext(
                residentUUID, reservationDate, roomToReserveId, slotNumberId
        );

        TermSnapshot termSnapshot = laundryReservationRepository.cancelByOwner(
                context.reservationId(),
                context.residentDto().id(),
                reservationDate.toLocalDate()
        );

        return toDto(termSnapshot, context.timeSlot(), context.residentDto(), null);
    }

    private ReservationDTO toDto(@NonNull TermSnapshot termSnapshot,
                                 @NonNull TimeSlot timeSlot,
                                 ResidentDto residentDto,
                                 StaffDto approvedBy) {
        ReservationId reservationId = termSnapshot.id();
        return new ReservationDTO(
                reservationId.roomNumber().toString(),
                timeSlot,
                reservationId.slotNumber().getNumberAsInt(),
                termSnapshot.status(),
                residentDto != null ? residentDto.toCommonDto() : null,
                approvedBy != null ? approvedBy.toCommonDto() : null
        );
    }
}