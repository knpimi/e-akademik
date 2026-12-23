package pl.grupanet.eakademik.reservation.services;

import lombok.NonNull;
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
    private final ReservationDtoMapper.Factory dtoFactory;
    private final Function<DormitorySpecification, SlotsRoomSpecification> slotsSpecificationExtractor;

    ReservationQueryService(@NonNull UserProfileRepository userProfileRepository,
                            @NonNull ReservationRepository reservationRepository,
                            @NonNull DormitoryRepository dormitoryRepository,
                            @NonNull ReservationViewerResolver viewerResolver,
                            @NonNull ReservationAccessPolicy accessPolicy,
                            @NonNull ReservationDtoMapper.Factory dtoFactory,
                            @NonNull Function<DormitorySpecification, SlotsRoomSpecification> slotsSpecificationExtractor) {
        this.userProfileRepository = userProfileRepository;
        this.reservationRepository = reservationRepository;
        this.dormitoryRepository = dormitoryRepository;
        this.viewerResolver = viewerResolver;
        this.accessPolicy = accessPolicy;
        this.dtoFactory = dtoFactory;
        this.slotsSpecificationExtractor = slotsSpecificationExtractor;
    }

    List<ReservationDTO> findForRoom(UUID finderUUID, LocalDateTime reservationDate,
                                     String roomToReserveId, List<ReservationStatus> statuses) {
        if (reservationDate == null) {
            throw new IllegalArgumentException("Reservation date is required");
        }
        RoomNumber roomNumber = new RoomNumber(roomToReserveId);
        ReservationViewer viewer = viewerResolver.resolve(finderUUID);
        DormitorySpecification specification = dormitoryRepository.get(viewer.dormitoryId());

        return fetchBatched(specification, viewer, List.of(reservationDate), List.of(roomNumber), statuses)
                .toRoomReservations(reservationDate.toLocalDate(), roomNumber);
    }

    ReservationByRoomsDTO findForDate(UUID finderUUID, LocalDateTime reservationDate,
                                      List<ReservationStatus> statuses) {
        if (reservationDate == null) {
            throw new IllegalArgumentException("Reservation date is required");
        }
        ReservationViewer viewer = viewerResolver.resolve(finderUUID);
        DormitorySpecification specification = dormitoryRepository.get(viewer.dormitoryId());
        List<RoomNumber> rooms = slotsSpecificationExtractor.apply(specification).getRooms();

        return fetchBatched(specification, viewer, List.of(reservationDate), rooms, statuses)
                .toByRoomsDto(reservationDate.toLocalDate());
    }

    ReservationByDateDTO findForDates(UUID finderUUID, List<LocalDateTime> reservationDates,
                                      List<ReservationStatus> statuses) {
        validateReservationDates(reservationDates);
        if (reservationDates.isEmpty()) {
            return ReservationScheduleResult.empty().toByDateDto();
        }

        ReservationViewer viewer = viewerResolver.resolve(finderUUID);
        DormitorySpecification specification = dormitoryRepository.get(viewer.dormitoryId());
        List<RoomNumber> rooms = slotsSpecificationExtractor.apply(specification).getRooms();

        return fetchBatched(specification, viewer, reservationDates, rooms, statuses)
                .toByDateDto();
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

    private ReservationScheduleResult fetchBatched(
            DormitorySpecification specification,
            ReservationViewer viewer,
            List<LocalDateTime> reservationDates,
            List<RoomNumber> rooms,
            List<ReservationStatus> statuses
    ) {
        Set<ReservationStatus> effectiveStatuses = normalizeStatuses(statuses);
        Map<LocalDate, LocalDateTime> uniqueDates = deduplicateByDate(reservationDates);

        if (effectiveStatuses.isEmpty() || uniqueDates.isEmpty()) {
            return ReservationScheduleResult.emptyFor(uniqueDates.keySet(), rooms);
        }

        ReservationSchedule schedule = ReservationSchedule.plan(
                viewer.dormitoryId(),
                uniqueDates,
                rooms,
                slotsSpecificationExtractor.apply(specification),
                effectiveStatuses
        );

        List<TermSnapshot> termSnapshots = schedule.hasSlotsToFetch()
                ? reservationRepository.findAllTermsForSlotAndDate(
                        viewer.dormitoryId(),
                        schedule.slotNumbers(),
                        schedule.requiredPersistedStatuses(),
                        schedule.dates()
                )
                : List.of();

        ReservationSchedule.Resolved resolved = schedule.resolve(termSnapshots, viewer, accessPolicy);

        Map<ResidentId, ResidentDto> residentsById = resolved.requiredResidentIds().isEmpty()
                ? Map.of()
                : userProfileRepository.findByResidentIds(resolved.requiredResidentIds());

        Map<StaffId, StaffDto> staffById = resolved.requiredStaffIds().isEmpty()
                ? Map.of()
                : userProfileRepository.findByStaffIds(resolved.requiredStaffIds());

        return resolved.toResult(residentsById, staffById, dtoFactory);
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
