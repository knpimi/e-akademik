package pl.grupanet.eakademik.reservation.services.laundry;

import org.commons.DormitoryId;
import org.commons.Name;
import org.commons.RoomNumber;
import org.commons.SlotNumber;
import org.commons.time.TimeSlot;
import org.commons.users.ResidentId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Answers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pl.grupanet.eakademik.dormitory.DormitorySpecification;
import pl.grupanet.eakademik.dormitory.repositories.DormitoryRepository;
import pl.grupanet.eakademik.dormitory.slots.SlotsCalculator;
import pl.grupanet.eakademik.dormitory.spec.pk.UniversityNames;
import pl.grupanet.eakademik.reservation.ReservationId;
import pl.grupanet.eakademik.reservation.services.BaseReservationContext;
import pl.grupanet.eakademik.user.UserProfileRepository;
import pl.grupanet.eakademik.user.dto.ResidentDto;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReservationContextTest {

    @Mock
    private UserProfileRepository userProfileRepository;

    @Mock
    private DormitoryRepository dormitoryRepository;

    @Mock(answer = Answers.RETURNS_DEEP_STUBS)
    private DormitorySpecification dormitorySpecification;

    @Mock
    private SlotsCalculator slotsCalculator;

    @Test
    void shouldExtendBaseReservationContext() {
        ReservationContext context = new ReservationContext(userProfileRepository, dormitoryRepository);

        assertThat(context).isInstanceOf(BaseReservationContext.class);
        assertThat(ReservationContext.class.getSuperclass()).isEqualTo(BaseReservationContext.class);
    }

    @Test
    void shouldRejectNullConstructorArguments() {
        assertThatThrownBy(() -> new ReservationContext(null, dormitoryRepository))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ReservationContext(userProfileRepository, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void shouldReturnLaundryReservationContextDtoFromPrepareContext() {
        UUID residentUuid = UUID.randomUUID();
        DormitoryId dormitoryId = new DormitoryId(UniversityNames.values()[0], new Name("DS1"));
        ResidentId residentId = new ResidentId(residentUuid);
        ResidentDto residentDto = new ResidentDto(
                residentId, new Name("Jan"), new Name("Kowalski"), dormitoryId, new RoomNumber("101A")
        );
        LocalDateTime reservationDate = LocalDateTime.of(2026, 11, 21, 10, 0);
        RoomNumber roomNumber = new RoomNumber("101A");
        SlotNumber slotNumber = new SlotNumber(2);
        TimeSlot timeSlot = new TimeSlot(LocalTime.of(10, 0), LocalTime.of(12, 0));

        when(userProfileRepository.findByResidentId(residentId)).thenReturn(residentDto);
        when(dormitoryRepository.get(dormitoryId)).thenReturn(dormitorySpecification);
        when(dormitorySpecification.slotsRoomSpecification().getCalculatorByRoomName(roomNumber).choose(reservationDate))
                .thenReturn(slotsCalculator);
        when(slotsCalculator.calculateSlotHoursById(slotNumber)).thenReturn(timeSlot);

        ReservationContext context = new ReservationContext(userProfileRepository, dormitoryRepository);
        ReservationContextDto result = context.prepareContext(residentUuid, reservationDate, "101A", 2);

        assertThat(result).isInstanceOf(ReservationContextDto.class);
        assertThat(result.residentDto()).isEqualTo(residentDto);
        assertThat(result.reservationId()).isEqualTo(new ReservationId(dormitoryId, roomNumber, slotNumber));
        assertThat(result.timeSlot()).isEqualTo(timeSlot);
    }
}
