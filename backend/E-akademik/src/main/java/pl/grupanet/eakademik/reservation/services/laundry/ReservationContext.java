package pl.grupanet.eakademik.reservation.services.laundry;

import lombok.NonNull;
import pl.grupanet.eakademik.dormitory.repositories.DormitoryRepository;
import pl.grupanet.eakademik.reservation.services.BaseReservationContext;
import pl.grupanet.eakademik.reservation.services.ReservationContextSnapshot;
import pl.grupanet.eakademik.user.UserProfileRepository;

import java.time.LocalDateTime;
import java.util.UUID;

class ReservationContext extends BaseReservationContext {

    ReservationContext(@NonNull final UserProfileRepository userProfileRepository,
                       @NonNull final DormitoryRepository dormitoryRepository) {
        super(userProfileRepository, dormitoryRepository);
    }

    @Override
    protected ReservationContextDto prepareContext(UUID residentUUID, LocalDateTime reservationDate,
                                                   String roomToReserveId, int slotNumberId) {
        ReservationContextSnapshot snapshot = super.prepareContext(
                residentUUID, reservationDate, roomToReserveId, slotNumberId
        );
        return new ReservationContextDto(snapshot.residentDto(), snapshot.reservationId(), snapshot.timeSlot());
    }
}
