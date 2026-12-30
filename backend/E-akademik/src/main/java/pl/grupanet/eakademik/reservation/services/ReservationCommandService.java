package pl.grupanet.eakademik.reservation.services;

import lombok.NonNull;
import org.commons.DormitoryId;
import org.commons.users.StaffId;
import pl.grupanet.eakademik.reservation.ReservationRepository;
import pl.grupanet.eakademik.reservation.dto.TermSnapshot;
import pl.grupanet.eakademik.reservation.services.dto.ReservationDTO;
import pl.grupanet.eakademik.user.UserProfileRepository;
import pl.grupanet.eakademik.user.dto.StaffDto;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;

class ReservationCommandService {

    @FunctionalInterface
    interface ContextPreparer {
        ReservationContextSnapshot prepare(UUID residentUUID, LocalDateTime reservationDate,
                                           String roomToReserveId, int slotNumberId);
    }

    private final UserProfileRepository userProfileRepository;
    private final ReservationRepository reservationRepository;
    private final ContextPreparer contextPreparer;
    private final BiConsumer<StaffDto, DormitoryId> staffDormitoryValidator;
    private final ReservationDtoMapper.Factory dtoFactory;

    ReservationCommandService(@NonNull UserProfileRepository userProfileRepository,
                              @NonNull ReservationRepository reservationRepository,
                              @NonNull ContextPreparer contextPreparer,
                              @NonNull BiConsumer<StaffDto, DormitoryId> staffDormitoryValidator,
                              @NonNull ReservationDtoMapper.Factory dtoFactory) {
        this.userProfileRepository = userProfileRepository;
        this.reservationRepository = reservationRepository;
        this.contextPreparer = contextPreparer;
        this.staffDormitoryValidator = staffDormitoryValidator;
        this.dtoFactory = dtoFactory;
    }

    ReservationDTO reserve(UUID residentUUID, LocalDateTime reservationDate,
                           String roomToReserveId, int slotNumberId) {
        validateReservationDate(reservationDate);
        ReservationContextSnapshot context = contextPreparer.prepare(
                residentUUID, reservationDate, roomToReserveId, slotNumberId
        );

        TermSnapshot termSnapshot = reservationRepository.reserve(
                context.reservationId(),
                context.residentDto().id(),
                reservationDate.toLocalDate()
        );

        return dtoFactory.toDto(termSnapshot, context.timeSlot(), List.of(context.residentDto()), null);
    }

    ReservationDTO accept(UUID residentUUID, UUID staffUUID, LocalDateTime reservationDate,
                          String roomToReserveId, int slotNumberId) {
        validateReservationDate(reservationDate);
        ReservationContextSnapshot context = contextPreparer.prepare(
                residentUUID, reservationDate, roomToReserveId, slotNumberId
        );
        StaffDto staffDto = loadAuthorizedStaff(staffUUID, context.reservationId().dormitoryId());

        TermSnapshot termSnapshot = reservationRepository.accept(
                context.reservationId(),
                context.residentDto().id(),
                staffDto.id(),
                reservationDate.toLocalDate()
        );

        return dtoFactory.toDto(termSnapshot, context.timeSlot(), List.of(context.residentDto()), staffDto);
    }

    ReservationDTO cancelByStaff(UUID residentUUID, UUID staffUUID, LocalDateTime reservationDate,
                                 String roomToReserveId, int slotNumberId) {
        validateReservationDate(reservationDate);
        ReservationContextSnapshot context = contextPreparer.prepare(
                residentUUID, reservationDate, roomToReserveId, slotNumberId
        );
        StaffDto staffDto = loadAuthorizedStaff(staffUUID, context.reservationId().dormitoryId());

        TermSnapshot termSnapshot = reservationRepository.cancelByStaff(
                context.reservationId(),
                context.residentDto().id(),
                staffDto.id(),
                reservationDate.toLocalDate()
        );

        return dtoFactory.toDto(termSnapshot, context.timeSlot(), List.of(context.residentDto()), staffDto);
    }

    ReservationDTO cancelByOwner(UUID residentUUID, LocalDateTime reservationDate,
                                 String roomToReserveId, int slotNumberId) {
        validateReservationDate(reservationDate);
        ReservationContextSnapshot context = contextPreparer.prepare(
                residentUUID, reservationDate, roomToReserveId, slotNumberId
        );

        TermSnapshot termSnapshot = reservationRepository.cancelByOwner(
                context.reservationId(),
                context.residentDto().id(),
                reservationDate.toLocalDate()
        );

        return dtoFactory.toDto(termSnapshot, context.timeSlot(), List.of(context.residentDto()), null);
    }

    private void validateReservationDate(LocalDateTime reservationDate) {
        if (reservationDate == null) {
            throw new IllegalArgumentException("Reservation date is required");
        }
    }

    private StaffDto loadAuthorizedStaff(UUID staffUUID, DormitoryId reservationDormitoryId) {
        StaffDto staffDto = userProfileRepository.findByStaffId(new StaffId(staffUUID));
        staffDormitoryValidator.accept(staffDto, reservationDormitoryId);
        return staffDto;
    }
}
