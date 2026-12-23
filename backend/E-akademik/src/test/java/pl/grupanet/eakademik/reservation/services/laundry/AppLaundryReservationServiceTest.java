package pl.grupanet.eakademik.reservation.services.laundry;

import lombok.NonNull;
import org.commons.DormitoryId;
import org.commons.SlotNumber;
import org.commons.users.ResidentId;
import org.commons.users.StaffId;
import org.junit.jupiter.api.Test;
import pl.grupanet.eakademik.dormitory.DormitorySpecification;
import pl.grupanet.eakademik.dormitory.repositories.DormitoryRepository;
import pl.grupanet.eakademik.reservation.LaundryReservationRepository;
import pl.grupanet.eakademik.reservation.ReservationId;
import pl.grupanet.eakademik.reservation.dto.ReservationStatus;
import pl.grupanet.eakademik.reservation.dto.TermSnapshot;
import pl.grupanet.eakademik.reservation.services.AppReservationService;
import pl.grupanet.eakademik.reservation.services.ReservationService;
import pl.grupanet.eakademik.user.UserProfileRepository;
import pl.grupanet.eakademik.user.dto.ResidentDto;
import pl.grupanet.eakademik.user.dto.StaffDto;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class AppLaundryReservationServiceTest {

    @Test
    void shouldExtendAppReservationServiceAndImplementLaundryReservationService() {
        UserProfileRepository stubUserRepo = new StubUserProfileRepository();
        DormitoryRepository stubDormitoryRepo = new StubDormitoryRepository();
        LaundryReservationRepository stubLaundryRepo = new StubLaundryReservationRepository();
        ReservationContext reservationContext = new ReservationContext(stubUserRepo, stubDormitoryRepo);

        AppLaundryReservationService service = new AppLaundryReservationService(
                stubUserRepo,
                stubLaundryRepo,
                reservationContext,
                stubDormitoryRepo
        );

        assertThat(service)
                .isInstanceOf(AppReservationService.class)
                .isInstanceOf(LaundryReservationService.class)
                .isInstanceOf(ReservationService.class);
        assertThat(AppLaundryReservationService.class.getSuperclass()).isEqualTo(AppReservationService.class);
        assertThat(LaundryReservationService.class.getInterfaces()).contains(ReservationService.class);
    }

    private static class StubUserProfileRepository implements UserProfileRepository {
        @Override public ResidentDto findByResidentId(@NonNull ResidentId residentId) { throw new UnsupportedOperationException(); }
        @Override public Map<ResidentId, ResidentDto> findByResidentIds(@NonNull List<ResidentId> residentIds) { return Map.of(); }
        @Override public StaffDto findByStaffId(@NonNull StaffId staffId) { throw new UnsupportedOperationException(); }
        @Override public Map<StaffId, StaffDto> findByStaffIds(@NonNull List<StaffId> staffIds) { return Map.of(); }
        @Override public ResidentDto registerResident(@NonNull ResidentDto residentDto) { throw new UnsupportedOperationException(); }
        @Override public StaffDto registerStaff(@NonNull StaffDto staffDto) { throw new UnsupportedOperationException(); }
        @Override public ResidentDto updateResident(@NonNull ResidentDto residentDto) { throw new UnsupportedOperationException(); }
        @Override public StaffDto updateStaff(@NonNull StaffDto staffDto) { throw new UnsupportedOperationException(); }
    }

    private static class StubDormitoryRepository implements DormitoryRepository {
        @Override public DormitorySpecification get(DormitoryId dormitoryId) { throw new UnsupportedOperationException(); }
        @Override public List<DormitoryId> getAllId() { return List.of(); }
    }

    private static class StubLaundryReservationRepository implements LaundryReservationRepository {
        @Override public List<TermSnapshot> findAllTermsForSlotAndDate(@NonNull DormitoryId dormitoryId, List<SlotNumber> slotNumbers, List<ReservationStatus> statuses, List<LocalDate> dates) { return List.of(); }
        @Override public TermSnapshot reserve(@NonNull ReservationId id, @NonNull ResidentId residentId, @NonNull LocalDate reservationDate) { throw new UnsupportedOperationException(); }
        @Override public TermSnapshot accept(@NonNull ReservationId id, @NonNull ResidentId residentId, @NonNull StaffId staffId, @NonNull LocalDate reservationDate) { throw new UnsupportedOperationException(); }
        @Override public TermSnapshot cancelByStaff(@NonNull ReservationId id, @NonNull ResidentId residentId, @NonNull StaffId staffId, @NonNull LocalDate reservationDate) { throw new UnsupportedOperationException(); }
        @Override public TermSnapshot cancelByOwner(@NonNull ReservationId id, @NonNull ResidentId residentId, @NonNull LocalDate reservationDate) { throw new UnsupportedOperationException(); }
    }
}
