package pl.grupanet.eakademik.reservation.services;

import org.commons.DormitoryId;
import org.commons.RoomNumber;
import org.commons.SlotNumber;
import org.commons.time.TimeSlot;
import org.junit.jupiter.api.Test;
import pl.grupanet.eakademik.dormitory.DormitorySpecification;
import pl.grupanet.eakademik.reservation.ReservationId;
import pl.grupanet.eakademik.user.UserProfileNotFoundException;
import pl.grupanet.eakademik.user.dto.ResidentDto;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static pl.grupanet.eakademik.reservation.services.ReservationTestFixtures.*;

class BaseReservationContextTest {

    @Test
    void shouldRejectNullConstructorArguments() {
        InMemoryUserProfileRepository userRepo = new InMemoryUserProfileRepository();
        InMemoryDormitoryRepository dormitoryRepo = new InMemoryDormitoryRepository();

        assertThatThrownBy(() -> new BaseReservationContext(null, dormitoryRepo))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new BaseReservationContext(userRepo, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void shouldPrepareReservationContextUsingResidentAndDormitorySpecification() {
        DormitoryId ds1 = dormitoryId("DS1");
        UUID residentUuid = UUID.randomUUID();
        ResidentDto residentDto = resident(residentUuid, ds1);
        InMemoryUserProfileRepository userRepo = new InMemoryUserProfileRepository().addResident(residentDto);
        InMemoryDormitoryRepository dormitoryRepo = new InMemoryDormitoryRepository()
                .add(dormitorySpec(ds1, "101A"));
        BaseReservationContext context = new BaseReservationContext(userRepo, dormitoryRepo);

        LocalDateTime monday = LocalDateTime.of(2026, 11, 23, 10, 0);
        ReservationContextSnapshot result = context.prepareContext(residentUuid, monday, "101A", 1);

        assertThat(result.residentDto()).isEqualTo(residentDto);
        assertThat(result.reservationId()).isEqualTo(new ReservationId(ds1, new RoomNumber("101A"), new SlotNumber(1)));
        assertThat(result.timeSlot()).isEqualTo(new TimeSlot(LocalTime.of(10, 0), LocalTime.of(12, 0)));
    }

    @Test
    void shouldRejectNullReservationDateBeforeQueryingRepositories() {
        InMemoryUserProfileRepository userRepo = new InMemoryUserProfileRepository();
        InMemoryDormitoryRepository dormitoryRepo = new InMemoryDormitoryRepository();
        BaseReservationContext context = new BaseReservationContext(userRepo, dormitoryRepo);

        assertThatThrownBy(() -> context.prepareContext(UUID.randomUUID(), null, "101A", 0))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(userRepo.findByResidentIdCalls).isZero();
        assertThat(dormitoryRepo.getCalls).isZero();
    }

    @Test
    void shouldStopWhenResidentIsNotFound() {
        InMemoryUserProfileRepository userRepo = new InMemoryUserProfileRepository();
        InMemoryDormitoryRepository dormitoryRepo = new InMemoryDormitoryRepository();
        BaseReservationContext context = new BaseReservationContext(userRepo, dormitoryRepo);

        assertThatThrownBy(() -> context.prepareContext(UUID.randomUUID(), LocalDateTime.of(2026, 11, 23, 10, 0), "101A", 0))
                .isInstanceOf(UserProfileNotFoundException.class)
                .hasMessageContaining("Resident not found");

        assertThat(dormitoryRepo.getCalls).isZero();
    }

    @Test
    void shouldStopWhenDormitoryIsNotFound() {
        DormitoryId ds1 = dormitoryId("DS1");
        UUID residentUuid = UUID.randomUUID();
        InMemoryUserProfileRepository userRepo = new InMemoryUserProfileRepository()
                .addResident(resident(residentUuid, ds1));
        InMemoryDormitoryRepository dormitoryRepo = new InMemoryDormitoryRepository();
        BaseReservationContext context = new BaseReservationContext(userRepo, dormitoryRepo);

        assertThatThrownBy(() -> context.prepareContext(residentUuid, LocalDateTime.of(2026, 11, 23, 10, 0), "101A", 0))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Dormitory not found");
    }

    @Test
    void shouldThrowWhenRoomDoesNotExistInSpecification() {
        DormitoryId ds1 = dormitoryId("DS1");
        UUID residentUuid = UUID.randomUUID();
        InMemoryUserProfileRepository userRepo = new InMemoryUserProfileRepository()
                .addResident(resident(residentUuid, ds1));
        InMemoryDormitoryRepository dormitoryRepo = new InMemoryDormitoryRepository()
                .add(dormitorySpec(ds1, "101A"));
        BaseReservationContext context = new BaseReservationContext(userRepo, dormitoryRepo);

        assertThatThrownBy(() -> context.prepareContext(residentUuid, LocalDateTime.of(2026, 11, 23, 10, 0), "999Z", 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unknown room name");
    }

    @Test
    void shouldThrowWhenNoSlotsAreAvailableForSelectedDate() {
        DormitoryId ds1 = dormitoryId("DS1");
        UUID residentUuid = UUID.randomUUID();
        InMemoryUserProfileRepository userRepo = new InMemoryUserProfileRepository()
                .addResident(resident(residentUuid, ds1));
        InMemoryDormitoryRepository dormitoryRepo = new InMemoryDormitoryRepository()
                .add(new DormitorySpecification(ds1, slotsRoomSpecWithNoSundaySlots("101A")));
        BaseReservationContext context = new BaseReservationContext(userRepo, dormitoryRepo);

        LocalDateTime sunday = LocalDateTime.of(2026, 11, 22, 10, 0);
        assertThatThrownBy(() -> context.prepareContext(residentUuid, sunday, "101A", 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("No slots available for the selected date");
    }

    @Test
    void shouldThrowWhenSlotNumberIsOutOfRange() {
        DormitoryId ds1 = dormitoryId("DS1");
        UUID residentUuid = UUID.randomUUID();
        InMemoryUserProfileRepository userRepo = new InMemoryUserProfileRepository()
                .addResident(resident(residentUuid, ds1));
        InMemoryDormitoryRepository dormitoryRepo = new InMemoryDormitoryRepository()
                .add(dormitorySpec(ds1, "101A"));
        BaseReservationContext context = new BaseReservationContext(userRepo, dormitoryRepo);

        LocalDateTime monday = LocalDateTime.of(2026, 11, 23, 10, 0);
        assertThatThrownBy(() -> context.prepareContext(residentUuid, monday, "101A", 5))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("out of range");
    }
}
