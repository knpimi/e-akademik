package pl.grupanet.eakademik.reservation.services.laundry;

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
import pl.grupanet.eakademik.user.dto.ResidentIdDto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

class AppLaundryReservationService implements LaundryReservationService {

    private record UserData(DormitoryId dormitoryId, boolean isStaff) {
    }

    private record ResolvedSlot(TermSnapshot representative, List<ResidentId> ownerIds) {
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
        UserData userData = resolveUserData(finderUUID);
        DormitorySpecification specification = dormitoryRepository.get(userData.dormitoryId());
        RoomNumber roomNumber = new RoomNumber(roomToReserveId);

        return findReservationsForRoom(specification, userData, finderUUID, reservationDate, roomNumber, statuses);
    }

    @Override
    public ReservationByRoomsDTO findReservations(UUID finderUUID, LocalDateTime reservationDate,
                                                  List<ReservationStatus> statuses) {
        UserData userData = resolveUserData(finderUUID);
        DormitorySpecification specification = dormitoryRepository.get(userData.dormitoryId());

        return findReservationsForAllRooms(specification, userData, finderUUID, reservationDate, statuses);
    }

    @Override
    public ReservationByDateDTO findReservations(UUID finderUUID, List<LocalDateTime> reservationDates,
                                                 List<ReservationStatus> statuses) {
        UserData userData = resolveUserData(finderUUID);
        DormitorySpecification specification = dormitoryRepository.get(userData.dormitoryId());

        HashMap<LocalDate, ReservationByRoomsDTO> dates = new HashMap<>();
        for (LocalDateTime reservationDate : reservationDates) {
            dates.put(
                    reservationDate.toLocalDate(),
                    findReservationsForAllRooms(specification, userData, finderUUID, reservationDate, statuses)
            );
        }

        return new ReservationByDateDTO(dates);
    }

    private ReservationByRoomsDTO findReservationsForAllRooms(DormitorySpecification specification,
                                                              UserData userData,
                                                              UUID finderUUID,
                                                              LocalDateTime reservationDate,
                                                              List<ReservationStatus> statuses) {
        SlotsRoomSpecification slotsRoomSpecification = specification.slotsRoomSpecification();
        HashMap<String, List<ReservationDTO>> rooms = new HashMap<>();

        for (RoomNumber roomNumber : slotsRoomSpecification.getRooms()) {
            List<ReservationDTO> roomReservations = findReservationsForRoom(
                    specification, userData, finderUUID, reservationDate, roomNumber, statuses
            );
            rooms.put(roomNumber.toString(), roomReservations);
        }

        return new ReservationByRoomsDTO(rooms);
    }

    private List<ReservationDTO> findReservationsForRoom(DormitorySpecification specification,
                                                         UserData userData,
                                                         UUID finderUUID,
                                                         LocalDateTime reservationDate,
                                                         RoomNumber roomNumber,
                                                         List<ReservationStatus> statuses) {
        SlotsCalculator slotsCalculator = specification.slotsRoomSpecification()
                .getCalculatorByRoomName(roomNumber)
                .choose(reservationDate);

        return getTermSnapshots(
                slotsCalculator,
                roomNumber,
                userData,
                finderUUID,
                slotsCalculator.generateSlotIds(),
                statuses,
                reservationDate.toLocalDate()
        );
    }

    private List<ReservationDTO> getTermSnapshots(@NonNull SlotsCalculator slotsCalculator,
                                                  @NonNull RoomNumber roomNumber,
                                                  @NonNull UserData userData,
                                                  @NonNull UUID finderUUID,
                                                  @NonNull List<SlotNumber> slotNumbers,
                                                  @NonNull List<ReservationStatus> statuses,
                                                  @NonNull LocalDate reservationDate) {
        if (statuses.isEmpty() || slotNumbers.isEmpty()) {
            return List.of();
        }

        DormitoryId dormitoryId = userData.dormitoryId();
        List<ReservationStatus> dbStatuses = (statuses.contains(ReservationStatus.OPEN)
                || statuses.contains(ReservationStatus.RESERVED))
                ? List.of(ReservationStatus.RESERVED, ReservationStatus.ACCEPTED)
                : statuses;
        List<TermSnapshot> termSnapshots = laundryReservationRepository.findAllTermsForSlotAndDate(
                dormitoryId,
                slotNumbers,
                dbStatuses,
                List.of(reservationDate)
        );

        Map<ReservationId, List<TermSnapshot>> termSnapshotsById = termSnapshots.stream()
                .collect(Collectors.groupingBy(TermSnapshot::id));

        List<ResolvedSlot> resolvedSlots = new ArrayList<>();
        for (SlotNumber slotId : slotNumbers) {
            ReservationId expectedId = new ReservationId(dormitoryId, roomNumber, slotId);
            List<TermSnapshot> slotSnapshots = termSnapshotsById.get(expectedId);

            // 1. No entries in DB -> slot is OPEN
            if (slotSnapshots == null || slotSnapshots.isEmpty()) {
                if (statuses.contains(ReservationStatus.OPEN)) {
                    resolvedSlots.add(new ResolvedSlot(
                            TermSnapshot.createOpenTerm(expectedId, reservationDate),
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
                if (statuses.contains(ReservationStatus.ACCEPTED)
                        && isVisibleForUser(acceptedSnapshot, finderUUID, userData.isStaff())) {
                    List<ResidentId> owners = acceptedSnapshot.ownerId() != null
                            ? List.of(acceptedSnapshot.ownerId())
                            : List.of();
                    resolvedSlots.add(new ResolvedSlot(acceptedSnapshot, owners));
                }
                continue;
            }

            // 3. Otherwise there are 1+ RESERVED entries -> show slot as RESERVED with only visible owners
            if (statuses.contains(ReservationStatus.RESERVED)) {
                List<ResidentId> owners = slotSnapshots.stream()
                        .filter(s -> isVisibleForUser(s, finderUUID, userData.isStaff()))
                        .map(TermSnapshot::ownerId)
                        .filter(Objects::nonNull)
                        .distinct()
                        .toList();
                resolvedSlots.add(new ResolvedSlot(slotSnapshots.getFirst(), owners));
            }
        }

        List<ResidentId> residentIds = resolvedSlots.stream()
                .flatMap(slot -> slot.ownerIds().stream())
                .distinct()
                .toList();

        List<StaffId> staffIds = resolvedSlots.stream()
                .map(slot -> slot.representative().acceptedById())
                .filter(Objects::nonNull)
                .distinct()
                .toList();

        Map<ResidentId, ResidentDto> residentsById = residentIds.isEmpty()
                ? Map.of()
                : userProfileRepository.findByResidentIds(residentIds);

        Map<StaffId, StaffDto> staffById = staffIds.isEmpty()
                ? Map.of()
                : userProfileRepository.findByStaffIds(staffIds);

        return resolvedSlots.stream()
                .map(slot -> toDto(
                        slot.representative(),
                        slotsCalculator.calculateSlotHoursById(slot.representative().id().slotNumber()),
                        slot.ownerIds().stream().map(residentsById::get).toList(),
                        slot.representative().acceptedById() != null
                                ? staffById.get(slot.representative().acceptedById())
                                : null
                ))
                .toList();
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

        return toDto(termSnapshot, context.timeSlot(), List.of(context.residentDto()), null);
    }

    @Override
    public ReservationDTO accept(UUID residentUUID, UUID staffUUID, LocalDateTime reservationDate,
                                 String roomToReserveId, int slotNumberId) {
        ReservationContextDto context = reservationContext.prepareContext(
                residentUUID, reservationDate, roomToReserveId, slotNumberId
        );
        StaffDto staffDto = userProfileRepository.findByStaffId(new StaffId(staffUUID));
        validateStaffDormitoryAccess(staffDto, context.reservationId().dormitoryId());

        TermSnapshot termSnapshot = laundryReservationRepository.accept(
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
        ReservationContextDto context = reservationContext.prepareContext(
                residentUUID, reservationDate, roomToReserveId, slotNumberId
        );
        StaffDto staffDto = userProfileRepository.findByStaffId(new StaffId(staffUUID));
        validateStaffDormitoryAccess(staffDto, context.reservationId().dormitoryId());

        TermSnapshot termSnapshot = laundryReservationRepository.cancelByStaff(
                context.reservationId(),
                context.residentDto().id(),
                staffDto.id(),
                reservationDate.toLocalDate()
        );

        return toDto(termSnapshot, context.timeSlot(), List.of(context.residentDto()), staffDto);
    }

    private void validateStaffDormitoryAccess(StaffDto staffDto, DormitoryId reservationDormitoryId) {
        if (!staffDto.dormitoryId().equals(reservationDormitoryId)) {
            throw new AccessDeniedException("Staff member does not belong to the reservation's dormitory");
        }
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

        return toDto(termSnapshot, context.timeSlot(), List.of(context.residentDto()), null);
    }

    private ReservationDTO toDto(@NonNull TermSnapshot termSnapshot,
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