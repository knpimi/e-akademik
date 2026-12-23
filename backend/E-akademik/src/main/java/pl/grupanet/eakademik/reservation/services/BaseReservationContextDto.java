package pl.grupanet.eakademik.reservation.services;

import org.commons.time.TimeSlot;
import pl.grupanet.eakademik.reservation.ReservationId;
import pl.grupanet.eakademik.user.dto.ResidentDto;

record BaseReservationContextDto(ResidentDto residentDto, ReservationId reservationId, TimeSlot timeSlot)
        implements ReservationContextSnapshot {
}
