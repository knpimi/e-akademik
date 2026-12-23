package pl.grupanet.eakademik.reservation.services;

import org.commons.DormitoryId;
import org.commons.RoomNumber;
import org.commons.SlotNumber;
import org.commons.time.TimeSlot;
import org.junit.jupiter.api.Test;
import pl.grupanet.eakademik.reservation.ReservationId;
import pl.grupanet.eakademik.reservation.dto.ReservationStatus;
import pl.grupanet.eakademik.reservation.dto.TermSnapshot;
import pl.grupanet.eakademik.reservation.services.dto.ReservationDTO;
import pl.grupanet.eakademik.user.dto.ResidentDto;
import pl.grupanet.eakademik.user.dto.StaffDto;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static pl.grupanet.eakademik.reservation.services.ReservationTestFixtures.*;

class ReservationDtoMapperTest {

    private final ReservationDtoMapper mapper = new ReservationDtoMapper();

    @Test
    void shouldMapSnapshotOwnersAndStaffToReservationDto() {
        DormitoryId ds1 = dormitoryId("DS1");
        ResidentDto r1 = resident(UUID.randomUUID(), ds1);
        ResidentDto r2 = resident(UUID.randomUUID(), ds1);
        StaffDto staffDto = staff(UUID.randomUUID(), ds1);
        ReservationId reservationId = new ReservationId(ds1, new RoomNumber("211"), new SlotNumber(2));
        TimeSlot timeSlot = new TimeSlot(LocalTime.of(10, 0), LocalTime.of(12, 0));
        TermSnapshot snapshot = new TermSnapshot(
                reservationId, ReservationStatus.ACCEPTED, LocalDate.of(2026, 11, 21), r1.id(), staffDto.id()
        );

        ReservationDTO dto = mapper.toDto(snapshot, timeSlot, Arrays.asList(r1, null, r2), staffDto);

        assertThat(dto.reservedRoomNumber()).isEqualTo("211");
        assertThat(dto.timeSlot()).isEqualTo(timeSlot);
        assertThat(dto.slotNumber()).isEqualTo(2);
        assertThat(dto.status()).isEqualTo(ReservationStatus.ACCEPTED);
        assertThat(dto.reservedBy()).containsExactly(r1.toCommonDto(), r2.toCommonDto());
        assertThat(dto.approvedBy()).isEqualTo(staffDto.toCommonDto());
    }

    @Test
    void shouldMapNullApprovedByAsNull() {
        DormitoryId ds1 = dormitoryId("DS1");
        ReservationId reservationId = new ReservationId(ds1, new RoomNumber("211"), new SlotNumber(0));
        TimeSlot timeSlot = new TimeSlot(LocalTime.of(8, 0), LocalTime.of(10, 0));
        TermSnapshot openSnapshot = TermSnapshot.createOpenTerm(reservationId, LocalDate.of(2026, 11, 21));

        ReservationDTO dto = mapper.toDto(openSnapshot, timeSlot, List.of(), null);

        assertThat(dto.status()).isEqualTo(ReservationStatus.OPEN);
        assertThat(dto.reservedBy()).isEmpty();
        assertThat(dto.approvedBy()).isNull();
    }

    @Test
    void shouldRejectNullRequiredArguments() {
        DormitoryId ds1 = dormitoryId("DS1");
        TermSnapshot snapshot = TermSnapshot.createOpenTerm(
                new ReservationId(ds1, new RoomNumber("211"), new SlotNumber(0)), LocalDate.of(2026, 11, 21)
        );
        TimeSlot timeSlot = new TimeSlot(LocalTime.of(8, 0), LocalTime.of(10, 0));

        assertThatThrownBy(() -> mapper.toDto(null, timeSlot, List.of(), null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> mapper.toDto(snapshot, null, List.of(), null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> mapper.toDto(snapshot, timeSlot, null, null))
                .isInstanceOf(NullPointerException.class);
    }
}
