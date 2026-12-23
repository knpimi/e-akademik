package pl.grupanet.eakademik.reservation.services;

import lombok.NonNull;
import org.commons.RoomNumber;
import pl.grupanet.eakademik.reservation.services.dto.ReservationByDateDTO;
import pl.grupanet.eakademik.reservation.services.dto.ReservationByRoomsDTO;
import pl.grupanet.eakademik.reservation.services.dto.ReservationDTO;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

class ReservationScheduleResult {

    private final ReservationByDateDTO byDate;

    ReservationScheduleResult(@NonNull HashMap<LocalDate, ReservationByRoomsDTO> dates) {
        for (Map.Entry<LocalDate, ReservationByRoomsDTO> entry : dates.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null) {
                throw new IllegalArgumentException("Schedule result cannot contain null date or room mapping");
            }
            if (entry.getValue().rooms() == null) {
                throw new IllegalArgumentException("Schedule result rooms map cannot be null");
            }
        }
        this.byDate = new ReservationByDateDTO(dates);
    }

    static ReservationScheduleResult empty() {
        return new ReservationScheduleResult(new HashMap<>());
    }

    ReservationByDateDTO toByDateDto() {
        return byDate;
    }

    ReservationByRoomsDTO toByRoomsDto(@NonNull LocalDate date) {
        ReservationByRoomsDTO byRooms = byDate.dates().get(date);
        return byRooms != null ? byRooms : new ReservationByRoomsDTO(new HashMap<>());
    }

    List<ReservationDTO> toRoomReservations(@NonNull LocalDate date, @NonNull RoomNumber roomNumber) {
        ReservationByRoomsDTO byRooms = byDate.dates().get(date);
        if (byRooms == null) {
            return List.of();
        }
        return byRooms.rooms().getOrDefault(roomNumber.toString(), List.of());
    }
}
