package pl.grupanet.eakademik.reservation.services;

import org.commons.RoomNumber;
import org.commons.users.ResidentId;
import org.commons.users.StaffId;
import pl.grupanet.eakademik.dormitory.DormitorySpecification;
import pl.grupanet.eakademik.dormitory.repositories.DormitoryRepository;
import pl.grupanet.eakademik.dormitory.slots.SlotsRoomSpecification;
import pl.grupanet.eakademik.reservation.ReservationRepository;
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
import java.util.function.Function;
import java.util.stream.Collectors;

class ReservationQueryService {

    private final UserProfileRepository userProfileRepository;
    private final ReservationRepository reservationRepository;
    private final DormitoryRepository dormitoryRepository;
    private final ReservationViewerResolver viewerResolver;
    private final ReservationAccessPolicy accessPolicy;
    private final ReservationDtoMapper dtoMapper;
    private final ReservationDtoMapper.Factory dtoFactory;
    private final Function<DormitorySpecification, SlotsRoomSpecification> slotsSpecificationExtractor;

    ReservationQueryService(UserProfileRepository userProfileRepository,
                            ReservationRepository reservationRepository,
                            DormitoryRepository dormitoryRepository,
                            ReservationViewerResolver viewerResolver,
                            ReservationAccessPolicy accessPolicy,
                            ReservationDtoMapper dtoMapper,
                            ReservationDtoMapper.Factory dtoFactory,
                            Function<DormitorySpecification, SlotsRoomSpecification> slotsSpecificationExtractor) {
        this.userProfileRepository = userProfileRepository;
        this.reservationRepository = reservationRepository;
        this.dormitoryRepository = dormitoryRepository;
        this.viewerResolver = viewerResolver;
        this.accessPolicy = accessPolicy;
        this.dtoMapper = dtoMapper;
        this.dtoFactory = dtoFactory;
        this.slotsSpecificationExtractor = slotsSpecificationExtractor;
    }

    List<ReservationDTO> findForRoom(UUID finderUUID, LocalDateTime reservationDate,
                                     String roomToReserveId, List<ReservationStatus> statuses) {
        if (reservationDate == null) {
            throw new IllegalArgumentException("Reservation date is required");
        }
        ReservationViewer viewer = viewerResolver.resolve(finderUUID);
        DormitorySpecification specification = dormitoryRepository.get(viewer.dormitoryId());
        RoomNumber roomNumber = new RoomNumber(roomToReserveId);

        Map<LocalDate, Map<String, List<ReservationDTO>>> results = fetchBatched(
                specification, viewer, List.of(reservationDate), List.of(roomNumber), statuses
        );

        return results
                .getOrDefault(reservationDate.toLocalDate(), Map.of())
                .getOrDefault(roomNumber.toString(), List.of());
    }

    ReservationByRoomsDTO findForDate(UUID finderUUID, LocalDateTime reservationDate,
                                      List<ReservationStatus> statuses) {
        if (reservationDate == null) {
            throw new IllegalArgumentException("Reservation date is required");
        }
        ReservationViewer viewer = viewerResolver.resolve(finderUUID);
        DormitorySpecification specification = dormitoryRepository.get(viewer.dormitoryId());
        List<RoomNumber> rooms = slotsSpecificationExtractor.apply(specification).getRooms();

        Map<LocalDate, Map<String, List<ReservationDTO>>> results = fetchBatched(
                specification, viewer, List.of(reservationDate), rooms, statuses
        );

        return dtoMapper.toByRoomsDto(results.getOrDefault(reservationDate.toLocalDate(), Map.of()));
    }

    ReservationByDateDTO findForDates(UUID finderUUID, List<LocalDateTime> reservationDates,
                                      List<ReservationStatus> statuses) {
        validateReservationDates(reservationDates);
        if (reservationDates.isEmpty()) {
            return new ReservationByDateDTO(new HashMap<>());
        }

        ReservationViewer viewer = viewerResolver.resolve(finderUUID);
        DormitorySpecification specification = dormitoryRepository.get(viewer.dormitoryId());
        List<RoomNumber> rooms = slotsSpecificationExtractor.apply(specification).getRooms();

        Map<LocalDate, Map<String, List<ReservationDTO>>> results = fetchBatched(
                specification, viewer, reservationDates, rooms, statuses
        );

        return dtoMapper.toByDateDto(results);
    }

    private void validateReservationDates(List<LocalDateTime> reservationDates) {
        if (reservationDates == null) {
            throw new IllegalArgumentException("Reservation dates are required");
        }
        if (reservationDates.size() > AppReservationService.MAX_DATES_PER_REQUEST) {
            throw new IllegalArgumentException(
                    "Too many dates requested. Maximum allowed is " + AppReservationService.MAX_DATES_PER_REQUEST
            );
        }
        if (reservationDates.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("Reservation dates cannot contain null");
        }
    }

    private Map<LocalDate, Map<String, List<ReservationDTO>>> fetchBatched(
            DormitorySpecification specification,
            ReservationViewer viewer,
            List<LocalDateTime> reservationDates,
            List<RoomNumber> rooms,
            List<ReservationStatus> statuses
    ) {
        Set<ReservationStatus> effectiveStatuses = normalizeStatuses(statuses);
        Map<LocalDate, LocalDateTime> uniqueDates = deduplicateByDate(reservationDates);

        ReservationSchedule schedule = ReservationSchedule.plan(
                viewer.dormitoryId(),
                uniqueDates,
                rooms,
                slotsSpecificationExtractor.apply(specification),
                effectiveStatuses
        );

        if (!schedule.hasWork()) {
            return schedule.buildEmptyResults();
        }

        List<TermSnapshot> termSnapshots = schedule.hasSlotsToFetch()
                ? reservationRepository.findAllTermsForSlotAndDate(
                        viewer.dormitoryId(),
                        schedule.slotNumbers(),
                        schedule.requiredPersistedStatuses(),
                        schedule.dates()
                )
                : List.of();

        schedule.resolve(termSnapshots, viewer, accessPolicy);

        Map<ResidentId, ResidentDto> residentsById = schedule.requiredResidentIds().isEmpty()
                ? Map.of()
                : userProfileRepository.findByResidentIds(schedule.requiredResidentIds());

        Map<StaffId, StaffDto> staffById = schedule.requiredStaffIds().isEmpty()
                ? Map.of()
                : userProfileRepository.findByStaffIds(schedule.requiredStaffIds());

        return schedule.toResultMap(residentsById, staffById, dtoFactory);
    }

    private Set<ReservationStatus> normalizeStatuses(List<ReservationStatus> statuses) {
        return statuses == null
                ? Set.of()
                : statuses.stream().filter(Objects::nonNull).collect(Collectors.toSet());
    }

    private Map<LocalDate, LocalDateTime> deduplicateByDate(List<LocalDateTime> reservationDates) {
        Map<LocalDate, LocalDateTime> uniqueDates = new LinkedHashMap<>();
        for (LocalDateTime dateTime : reservationDates) {
            uniqueDates.putIfAbsent(dateTime.toLocalDate(), dateTime);
        }
        return uniqueDates;
    }
}
