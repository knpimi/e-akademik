package pl.grupanet.eakademik.reservation.services;

import lombok.NonNull;
import org.commons.DormitoryId;
import org.commons.time.TimeSlot;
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

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public abstract class AppReservationService implements ReservationService {

    public static final int MAX_DATES_PER_REQUEST = 31;

    protected final UserProfileRepository userProfileRepository;
    protected final ReservationRepository reservationRepository;
    protected final BaseReservationContext reservationContext;
    protected final DormitoryRepository dormitoryRepository;

    private final ReservationAccessPolicy accessPolicy = new ReservationAccessPolicy();
    private final ReservationDtoMapper dtoMapper = new ReservationDtoMapper();
    private final ReservationQueryService queryService;
    private final ReservationCommandService commandService;

    protected AppReservationService(@NonNull UserProfileRepository userProfileRepository,
                                    @NonNull ReservationRepository reservationRepository,
                                    @NonNull BaseReservationContext reservationContext,
                                    @NonNull DormitoryRepository dormitoryRepository) {
        this.userProfileRepository = userProfileRepository;
        this.reservationRepository = reservationRepository;
        this.reservationContext = reservationContext;
        this.dormitoryRepository = dormitoryRepository;
        this.queryService = createQueryService();
        this.commandService = createCommandService();
    }

    protected AppReservationService(@NonNull UserProfileRepository userProfileRepository,
                                    @NonNull ReservationRepository reservationRepository,
                                    @NonNull DormitoryRepository dormitoryRepository) {
        this.userProfileRepository = userProfileRepository;
        this.reservationRepository = reservationRepository;
        this.dormitoryRepository = dormitoryRepository;
        this.reservationContext = new BaseReservationContext(userProfileRepository, dormitoryRepository) {
            @Override
            protected SlotsRoomSpecification getSlotsRoomSpecification(DormitorySpecification specification) {
                return AppReservationService.this.getSlotsRoomSpecification(specification);
            }
        };
        this.queryService = createQueryService();
        this.commandService = createCommandService();
    }

    private ReservationQueryService createQueryService() {
        return new ReservationQueryService(
                userProfileRepository,
                reservationRepository,
                dormitoryRepository,
                new ReservationViewerResolver(userProfileRepository),
                accessPolicy,
                this::toDto,
                this::getSlotsRoomSpecification
        );
    }

    private ReservationCommandService createCommandService() {
        return new ReservationCommandService(
                userProfileRepository,
                reservationRepository,
                this::prepareContext,
                this::validateStaffDormitoryAccess,
                this::toDto
        );
    }

    protected SlotsRoomSpecification getSlotsRoomSpecification(DormitorySpecification specification) {
        return specification.slotsRoomSpecification();
    }

    protected ReservationContextSnapshot prepareContext(UUID residentUUID, LocalDateTime reservationDate,
                                                        String roomToReserveId, int slotNumberId) {
        return reservationContext.prepareContext(residentUUID, reservationDate, roomToReserveId, slotNumberId);
    }

    protected void validateStaffDormitoryAccess(StaffDto staffDto, DormitoryId reservationDormitoryId) {
        accessPolicy.ensureStaffBelongsToDormitory(staffDto, reservationDormitoryId);
    }

    protected ReservationDTO toDto(@NonNull TermSnapshot termSnapshot,
                                   @NonNull TimeSlot timeSlot,
                                   @NonNull List<ResidentDto> residentDtos,
                                   StaffDto approvedBy) {
        return dtoMapper.toDto(termSnapshot, timeSlot, residentDtos, approvedBy);
    }

    @Override
    public List<ReservationDTO> findReservations(UUID finderUUID, LocalDateTime reservationDate,
                                                 String roomToReserveId, List<ReservationStatus> statuses) {
        return queryService.findForRoom(finderUUID, reservationDate, roomToReserveId, statuses);
    }

    @Override
    public ReservationByRoomsDTO findReservations(UUID finderUUID, LocalDateTime reservationDate,
                                                  List<ReservationStatus> statuses) {
        return queryService.findForDate(finderUUID, reservationDate, statuses);
    }

    @Override
    public ReservationByDateDTO findReservations(UUID finderUUID, List<LocalDateTime> reservationDates,
                                                 List<ReservationStatus> statuses) {
        return queryService.findForDates(finderUUID, reservationDates, statuses);
    }

    @Override
    public ReservationDTO reserve(UUID residentUUID, LocalDateTime reservationDate,
                                  String roomToReserveId, int slotNumberId) {
        return commandService.reserve(residentUUID, reservationDate, roomToReserveId, slotNumberId);
    }

    @Override
    public ReservationDTO accept(UUID residentUUID, UUID staffUUID, LocalDateTime reservationDate,
                                 String roomToReserveId, int slotNumberId) {
        return commandService.accept(residentUUID, staffUUID, reservationDate, roomToReserveId, slotNumberId);
    }

    @Override
    public ReservationDTO cancelByStaff(UUID residentUUID, UUID staffUUID, LocalDateTime reservationDate,
                                        String roomToReserveId, int slotNumberId) {
        return commandService.cancelByStaff(residentUUID, staffUUID, reservationDate, roomToReserveId, slotNumberId);
    }

    @Override
    public ReservationDTO cancelByOwner(UUID residentUUID, LocalDateTime reservationDate,
                                        String roomToReserveId, int slotNumberId) {
        return commandService.cancelByOwner(residentUUID, reservationDate, roomToReserveId, slotNumberId);
    }
}
