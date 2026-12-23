package pl.grupanet.eakademik.reservation.services;

import lombok.NonNull;
import org.commons.time.TimeSlot;
import pl.grupanet.eakademik.reservation.ReservationId;
import pl.grupanet.eakademik.reservation.dto.TermSnapshot;
import pl.grupanet.eakademik.reservation.services.dto.ReservationByDateDTO;
import pl.grupanet.eakademik.reservation.services.dto.ReservationByRoomsDTO;
import pl.grupanet.eakademik.reservation.services.dto.ReservationDTO;
import pl.grupanet.eakademik.user.dto.ResidentDto;
import pl.grupanet.eakademik.user.dto.ResidentIdDto;
import pl.grupanet.eakademik.user.dto.StaffDto;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

class ReservationDtoMapper {

    @FunctionalInterface
    interface Factory {
        ReservationDTO toDto(TermSnapshot termSnapshot,
                             TimeSlot timeSlot,
                             List<ResidentDto> residentDtos,
                             StaffDto approvedBy);
    }

    ReservationDTO toDto(@NonNull TermSnapshot termSnapshot,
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

    ReservationByRoomsDTO toByRoomsDto(Map<String, List<ReservationDTO>> rooms) {
        return new ReservationByRoomsDTO(new HashMap<>(rooms));
    }

    ReservationByDateDTO toByDateDto(Map<LocalDate, Map<String, List<ReservationDTO>>> resultsByDate) {
        HashMap<LocalDate, ReservationByRoomsDTO> dates = new HashMap<>();
        for (Map.Entry<LocalDate, Map<String, List<ReservationDTO>>> entry : resultsByDate.entrySet()) {
            dates.put(entry.getKey(), toByRoomsDto(entry.getValue()));
        }
        return new ReservationByDateDTO(dates);
    }
}
