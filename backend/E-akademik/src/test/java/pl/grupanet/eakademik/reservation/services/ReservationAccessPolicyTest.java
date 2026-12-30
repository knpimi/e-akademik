package pl.grupanet.eakademik.reservation.services;

import org.commons.DormitoryId;
import org.commons.RoomNumber;
import org.commons.SlotNumber;
import org.commons.users.ResidentId;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import pl.grupanet.eakademik.reservation.ReservationId;
import pl.grupanet.eakademik.reservation.dto.ReservationStatus;
import pl.grupanet.eakademik.reservation.dto.TermSnapshot;
import pl.grupanet.eakademik.user.dto.StaffDto;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static pl.grupanet.eakademik.reservation.services.ReservationTestFixtures.dormitoryId;
import static pl.grupanet.eakademik.reservation.services.ReservationTestFixtures.staff;

class ReservationAccessPolicyTest {

    private final ReservationAccessPolicy policy = new ReservationAccessPolicy();

    @Test
    void shouldAllowStaffToViewAnyReservation() {
        DormitoryId ds1 = dormitoryId("DS1");
        ReservationId reservationId = new ReservationId(ds1, new RoomNumber("211"), new SlotNumber(0));
        TermSnapshot snapshot = new TermSnapshot(
                reservationId, ReservationStatus.RESERVED, LocalDate.of(2026, 11, 21),
                new ResidentId(UUID.randomUUID()), null
        );
        ReservationViewer staffViewer = new ReservationViewer(UUID.randomUUID(), ds1, true);

        assertThat(policy.canView(snapshot, staffViewer)).isTrue();
    }

    @Test
    void shouldAllowResidentToViewOwnReservationAndOpenTermsOnly() {
        DormitoryId ds1 = dormitoryId("DS1");
        UUID residentUuid = UUID.randomUUID();
        UUID otherResidentUuid = UUID.randomUUID();
        ReservationId reservationId = new ReservationId(ds1, new RoomNumber("211"), new SlotNumber(0));
        LocalDate date = LocalDate.of(2026, 11, 21);

        TermSnapshot ownSnapshot = new TermSnapshot(
                reservationId, ReservationStatus.RESERVED, date, new ResidentId(residentUuid), null
        );
        TermSnapshot otherSnapshot = new TermSnapshot(
                reservationId, ReservationStatus.RESERVED, date, new ResidentId(otherResidentUuid), null
        );
        TermSnapshot openSnapshot = TermSnapshot.createOpenTerm(reservationId, date);
        ReservationViewer residentViewer = new ReservationViewer(residentUuid, ds1, false);

        assertThat(policy.canView(ownSnapshot, residentViewer)).isTrue();
        assertThat(policy.canView(openSnapshot, residentViewer)).isTrue();
        assertThat(policy.canView(otherSnapshot, residentViewer)).isFalse();
    }

    @Test
    void shouldRejectNullArgumentsInCanView() {
        DormitoryId ds1 = dormitoryId("DS1");
        ReservationViewer viewer = new ReservationViewer(UUID.randomUUID(), ds1, false);
        TermSnapshot snapshot = TermSnapshot.createOpenTerm(
                new ReservationId(ds1, new RoomNumber("211"), new SlotNumber(0)), LocalDate.of(2026, 11, 21)
        );

        assertThatThrownBy(() -> policy.canView(null, viewer)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> policy.canView(snapshot, null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void shouldAllowStaffFromSameDormitoryAndDenyStaffFromDifferentDormitory() {
        DormitoryId ds1 = dormitoryId("DS1");
        DormitoryId ds2 = dormitoryId("DS2");
        StaffDto ds1Staff = staff(UUID.randomUUID(), ds1);

        assertThatCode(() -> policy.ensureStaffBelongsToDormitory(ds1Staff, ds1))
                .doesNotThrowAnyException();

        assertThatThrownBy(() -> policy.ensureStaffBelongsToDormitory(ds1Staff, ds2))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("dormitory");
    }

    @Test
    void shouldRejectNullArgumentsInDormitoryCheck() {
        DormitoryId ds1 = dormitoryId("DS1");
        StaffDto ds1Staff = staff(UUID.randomUUID(), ds1);

        assertThatThrownBy(() -> policy.ensureStaffBelongsToDormitory(null, ds1))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> policy.ensureStaffBelongsToDormitory(ds1Staff, null))
                .isInstanceOf(NullPointerException.class);
    }
}
