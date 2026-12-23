package pl.grupanet.eakademik.reservation.services.laundry;

import org.commons.DormitoryId;
import org.commons.Name;
import org.commons.RoomNumber;
import org.commons.SlotNumber;
import org.commons.time.TimeSlot;
import org.commons.users.ResidentId;
import org.junit.jupiter.api.Test;
import pl.grupanet.eakademik.dormitory.spec.pk.UniversityNames;
import pl.grupanet.eakademik.reservation.ReservationId;
import pl.grupanet.eakademik.reservation.services.ReservationContextSnapshot;
import pl.grupanet.eakademik.user.dto.ResidentDto;

import java.time.LocalTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ReservationContextDtoTest {

    @Test
    void shouldImplementReservationContextSnapshotAndExposeFields() {
        DormitoryId dormitoryId = new DormitoryId.Builder(UniversityNames.POLITECHNIKA_KRAKOWSKA, "dor1").build();
        ResidentDto residentDto = new ResidentDto(
                new ResidentId(UUID.randomUUID()),
                new Name("John Doe"),
                new Name("dd"),
                dormitoryId,
                new RoomNumber("A33")
        );
        ReservationId reservationId = new ReservationId(dormitoryId, new RoomNumber("101A"), new SlotNumber(1));
        TimeSlot timeSlot = new TimeSlot(LocalTime.of(10, 0), LocalTime.of(12, 0));

        ReservationContextDto context = new ReservationContextDto(residentDto, reservationId, timeSlot);

        assertThat(context).isInstanceOf(ReservationContextSnapshot.class);
        assertThat(context.residentDto()).isEqualTo(residentDto);
        assertThat(context.reservationId()).isEqualTo(reservationId);
        assertThat(context.timeSlot()).isEqualTo(timeSlot);
    }
}
