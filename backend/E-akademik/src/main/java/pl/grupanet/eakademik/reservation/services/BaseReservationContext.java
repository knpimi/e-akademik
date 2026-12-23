package pl.grupanet.eakademik.reservation.services;

import lombok.NonNull;
import org.commons.RoomNumber;
import org.commons.SlotNumber;
import org.commons.time.TimeSlot;
import org.commons.users.ResidentId;
import pl.grupanet.eakademik.dormitory.DormitorySpecification;
import pl.grupanet.eakademik.dormitory.repositories.DormitoryRepository;
import pl.grupanet.eakademik.dormitory.slots.SlotsCalculator;
import pl.grupanet.eakademik.dormitory.slots.SlotsRoomSpecification;
import pl.grupanet.eakademik.reservation.ReservationId;
import pl.grupanet.eakademik.reservation.services.dto.BaseReservationContextDto;
import pl.grupanet.eakademik.user.UserProfileRepository;
import pl.grupanet.eakademik.user.dto.ResidentDto;

import java.time.LocalDateTime;
import java.util.UUID;

public class BaseReservationContext {
    protected final UserProfileRepository userProfileRepository;
    protected final DormitoryRepository dormitoryRepository;

    protected BaseReservationContext(@NonNull final UserProfileRepository userProfileRepository,
                                     @NonNull final DormitoryRepository dormitoryRepository) {
        this.userProfileRepository = userProfileRepository;
        this.dormitoryRepository = dormitoryRepository;
    }

    protected ReservationContextSnapshot prepareContext(UUID residentUUID, LocalDateTime reservationDate,
                                                        String roomToReserveId, int slotNumberId) {
        if (reservationDate == null) {
            throw new IllegalArgumentException("Reservation date is required");
        }
        ResidentId residentId = new ResidentId(residentUUID);
        RoomNumber roomNumber = new RoomNumber(roomToReserveId);
        SlotNumber slotNumber = new SlotNumber(slotNumberId);

        ResidentDto residentDto = userProfileRepository.findByResidentId(residentId);

        DormitorySpecification dormitorySpecification = dormitoryRepository.get(residentDto.dormitoryId());
        SlotsCalculator slotsCalculator = getSlotsRoomSpecification(dormitorySpecification)
                .getCalculatorByRoomName(roomNumber)
                .choose(reservationDate);
        TimeSlot timeSlot = slotsCalculator.calculateSlotHoursById(slotNumber);
        if (timeSlot == null) {
            throw new IllegalArgumentException("No slots available for the selected date");
        }

        ReservationId reservationId = new ReservationId(residentDto.dormitoryId(), roomNumber, slotNumber);

        return new BaseReservationContextDto(residentDto, reservationId, timeSlot);
    }

    protected SlotsRoomSpecification getSlotsRoomSpecification(DormitorySpecification specification) {
        return specification.slotsRoomSpecification();
    }
}
