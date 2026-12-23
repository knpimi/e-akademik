package pl.grupanet.eakademik.reservation.services;

import lombok.NonNull;
import org.commons.RoomNumber;
import pl.grupanet.eakademik.reservation.services.dto.ReservationByDateDTO;
import pl.grupanet.eakademik.reservation.services.dto.ReservationByRoomsDTO;
import pl.grupanet.eakademik.reservation.services.dto.ReservationDTO;

import java.time.LocalDate;
import java.util.*;

class ReservationScheduleResult {

    private final ReservationByDateDTO byDate;

    ReservationScheduleResult(@NonNull HashMap<LocalDate, ReservationByRoomsDTO> dates) {
        for (Map.Entry<LocalDate, ReservationByRoomsDTO> dateEntry : dates.entrySet()) {
            if (dateEntry.getKey() == null || dateEntry.getValue() == null) {
                throw new IllegalArgumentException("Schedule result cannot contain null date or room mapping");
            }
            Map<String, List<ReservationDTO>> rooms = dateEntry.getValue().rooms();
            if (rooms == null) {
                throw new IllegalArgumentException("Schedule result rooms map cannot be null");
            }
            for (Map.Entry<String, List<ReservationDTO>> roomEntry : rooms.entrySet()) {
                if (roomEntry.getKey() == null || roomEntry.getKey().isBlank()) {
                    throw new IllegalArgumentException("Schedule result room key cannot be null or blank");
                }
                List<ReservationDTO> reservations = roomEntry.getValue();
                if (reservations == null || reservations.stream().anyMatch(Objects::isNull)) {
                    throw new IllegalArgumentException("Schedule result reservations list cannot be null or contain null");
                }
            }
        }
        this.byDate = new ReservationByDateDTO(dates);
    }

    static ReservationScheduleResult empty() {
        return new ReservationScheduleResult(new HashMap<>());
    }

    static ReservationScheduleResult emptyFor(@NonNull Set<LocalDate> dates, @NonNull List<RoomNumber> rooms) {
        if (dates.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("Schedule dates cannot contain null");
        }
        if (rooms.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("Schedule rooms cannot contain null");
        }
        HashMap<LocalDate, ReservationByRoomsDTO> emptyResults = new LinkedHashMap<>();
        for (LocalDate date : dates) {
            HashMap<String, List<ReservationDTO>> emptyRooms = new HashMap<>();
            for (RoomNumber roomNumber : rooms) {
                emptyRooms.put(roomNumber.toString(), List.of());
            }
            emptyResults.put(date, new ReservationByRoomsDTO(emptyRooms));
        }
        return new ReservationScheduleResult(emptyResults);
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
