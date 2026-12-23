package pl.grupanet.eakademik.reservation.services.laundry;

import lombok.NonNull;
import org.commons.DormitoryId;
import org.commons.Name;
import org.commons.RoomNumber;
import org.commons.SlotNumber;
import org.commons.time.TimeSlot;
import org.commons.users.ResidentId;
import org.commons.users.StaffId;
import org.junit.jupiter.api.Test;
import pl.grupanet.eakademik.dormitory.DormitorySpecification;
import pl.grupanet.eakademik.dormitory.repositories.DormitoryRepository;
import pl.grupanet.eakademik.dormitory.slots.ChooseSlotsCalculator;
import pl.grupanet.eakademik.dormitory.slots.SlotsCalculator;
import pl.grupanet.eakademik.dormitory.slots.SlotsRoomSpecification;
import pl.grupanet.eakademik.dormitory.spec.pk.UniversityNames;
import pl.grupanet.eakademik.reservation.ReservationId;
import pl.grupanet.eakademik.reservation.services.BaseReservationContext;
import pl.grupanet.eakademik.user.UserProfileRepository;
import pl.grupanet.eakademik.user.dto.ResidentDto;
import pl.grupanet.eakademik.user.dto.StaffDto;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReservationContextTest {

    @Test
    void shouldExtendBaseReservationContext() {
        ReservationContext context = new ReservationContext(
                new SingleResidentUserRepo(null),
                new SingleDormitoryRepo(null)
        );

        assertThat(context).isInstanceOf(BaseReservationContext.class);
        assertThat(ReservationContext.class.getSuperclass()).isEqualTo(BaseReservationContext.class);
    }

    @Test
    void shouldRejectNullConstructorArguments() {
        UserProfileRepository userRepo = new SingleResidentUserRepo(null);
        DormitoryRepository dormitoryRepo = new SingleDormitoryRepo(null);

        assertThatThrownBy(() -> new ReservationContext(null, dormitoryRepo))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ReservationContext(userRepo, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void shouldReturnLaundryReservationContextDtoFromPrepareContext() {
        UUID residentUuid = UUID.randomUUID();
        DormitoryId dormitoryId = new DormitoryId(UniversityNames.POLITECHNIKA_KRAKOWSKA, new Name("DS1"));
        ResidentDto residentDto = new ResidentDto(
                new ResidentId(residentUuid), new Name("Jan"), new Name("Kowalski"), dormitoryId, new RoomNumber("101A")
        );
        SlotsCalculator calculator = new SlotsCalculator(
                new TimeSlot(LocalTime.of(8, 0), LocalTime.of(12, 0)),
                Duration.ofHours(2),
                Duration.ZERO
        );
        SlotsRoomSpecification slotsRoomSpec = new SlotsRoomSpecification.Builder()
                .add("101A", new ChooseSlotsCalculator.Builder(calculator).build())
                .build();
        DormitorySpecification dormSpec = new DormitorySpecification(dormitoryId, slotsRoomSpec);

        ReservationContext context = new ReservationContext(
                new SingleResidentUserRepo(residentDto),
                new SingleDormitoryRepo(dormSpec)
        );

        ReservationContextDto result = context.prepareContext(
                residentUuid, LocalDateTime.of(2026, 11, 23, 10, 0), "101A", 1
        );

        assertThat(result).isInstanceOf(ReservationContextDto.class);
        assertThat(result.residentDto()).isEqualTo(residentDto);
        assertThat(result.reservationId()).isEqualTo(new ReservationId(dormitoryId, new RoomNumber("101A"), new SlotNumber(1)));
        assertThat(result.timeSlot()).isEqualTo(new TimeSlot(LocalTime.of(10, 0), LocalTime.of(12, 0)));
    }

    private record SingleResidentUserRepo(ResidentDto residentDto) implements UserProfileRepository {
        @Override public ResidentDto findByResidentId(@NonNull ResidentId residentId) { return residentDto; }
        @Override public Map<ResidentId, ResidentDto> findByResidentIds(@NonNull List<ResidentId> residentIds) { return Map.of(); }
        @Override public StaffDto findByStaffId(@NonNull StaffId staffId) { throw new UnsupportedOperationException(); }
        @Override public Map<StaffId, StaffDto> findByStaffIds(@NonNull List<StaffId> staffIds) { return Map.of(); }
        @Override public ResidentDto registerResident(@NonNull ResidentDto residentDto) { throw new UnsupportedOperationException(); }
        @Override public StaffDto registerStaff(@NonNull StaffDto staffDto) { throw new UnsupportedOperationException(); }
        @Override public ResidentDto updateResident(@NonNull ResidentDto residentDto) { throw new UnsupportedOperationException(); }
        @Override public StaffDto updateStaff(@NonNull StaffDto staffDto) { throw new UnsupportedOperationException(); }
    }

    private record SingleDormitoryRepo(DormitorySpecification spec) implements DormitoryRepository {
        @Override public DormitorySpecification get(DormitoryId dormitoryId) { return spec; }
        @Override public List<DormitoryId> getAllId() { return spec == null ? List.of() : List.of(spec.dormitoryId()); }
    }
}
