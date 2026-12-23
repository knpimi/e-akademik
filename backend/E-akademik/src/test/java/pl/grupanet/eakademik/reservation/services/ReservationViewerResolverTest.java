package pl.grupanet.eakademik.reservation.services;

import org.commons.DormitoryId;
import org.junit.jupiter.api.Test;
import pl.grupanet.eakademik.user.dto.ResidentDto;
import pl.grupanet.eakademik.user.dto.StaffDto;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static pl.grupanet.eakademik.reservation.services.ReservationTestFixtures.*;

class ReservationViewerResolverTest {

    @Test
    void shouldResolveResidentViewerWhenResidentExists() {
        DormitoryId ds1 = dormitoryId("DS1");
        UUID residentUuid = UUID.randomUUID();
        ResidentDto residentDto = resident(residentUuid, ds1);
        InMemoryUserProfileRepository userRepo = new InMemoryUserProfileRepository().addResident(residentDto);

        ReservationViewerResolver resolver = new ReservationViewerResolver(userRepo);
        ReservationViewer viewer = resolver.resolve(residentUuid);

        assertThat(viewer).isEqualTo(new ReservationViewer(residentUuid, ds1, false));
        assertThat(userRepo.findByResidentIdCalls).isEqualTo(1);
        assertThat(userRepo.findByStaffIdCalls).isZero();
    }

    @Test
    void shouldFallbackToStaffViewerWhenUserIsNotResident() {
        DormitoryId ds1 = dormitoryId("DS1");
        UUID staffUuid = UUID.randomUUID();
        StaffDto staffDto = staff(staffUuid, ds1);
        InMemoryUserProfileRepository userRepo = new InMemoryUserProfileRepository().addStaff(staffDto);

        ReservationViewerResolver resolver = new ReservationViewerResolver(userRepo);
        ReservationViewer viewer = resolver.resolve(staffUuid);

        assertThat(viewer).isEqualTo(new ReservationViewer(staffUuid, ds1, true));
        assertThat(userRepo.findByResidentIdCalls).isEqualTo(1);
        assertThat(userRepo.findByStaffIdCalls).isEqualTo(1);
    }

    @Test
    void shouldThrowWhenUserIsNeitherResidentNorStaff() {
        InMemoryUserProfileRepository userRepo = new InMemoryUserProfileRepository();
        ReservationViewerResolver resolver = new ReservationViewerResolver(userRepo);

        assertThatThrownBy(() -> resolver.resolve(UUID.randomUUID()))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void shouldRejectNullRepositoryOrNullUuid() {
        assertThatThrownBy(() -> new ReservationViewerResolver(null))
                .isInstanceOf(NullPointerException.class);

        ReservationViewerResolver resolver = new ReservationViewerResolver(new InMemoryUserProfileRepository());
        assertThatThrownBy(() -> resolver.resolve(null))
                .isInstanceOf(NullPointerException.class);
    }
}
