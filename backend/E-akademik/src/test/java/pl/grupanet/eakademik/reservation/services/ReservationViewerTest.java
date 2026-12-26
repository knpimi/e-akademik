package pl.grupanet.eakademik.reservation.services;

import org.commons.DormitoryId;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static pl.grupanet.eakademik.reservation.services.ReservationTestFixtures.dormitoryId;

class ReservationViewerTest {

    @Test
    void shouldCreateResidentAndStaffViewers() {
        UUID id = UUID.randomUUID();
        DormitoryId ds1 = dormitoryId("DS1");

        ReservationViewer residentViewer = new ReservationViewer(id, ds1, false);
        ReservationViewer staffViewer = new ReservationViewer(id, ds1, true);

        assertThat(residentViewer.id()).isEqualTo(id);
        assertThat(residentViewer.dormitoryId()).isEqualTo(ds1);
        assertThat(residentViewer.staff()).isFalse();
        assertThat(staffViewer.staff()).isTrue();
    }

    @Test
    void shouldRejectNullIdOrDormitoryId() {
        DormitoryId ds1 = dormitoryId("DS1");
        UUID id = UUID.randomUUID();

        assertThatThrownBy(() -> new ReservationViewer(null, ds1, false))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ReservationViewer(id, null, true))
                .isInstanceOf(NullPointerException.class);
    }
}
