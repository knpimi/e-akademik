package pl.grupanet.eakademik.reservation.services.laundry;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pl.grupanet.eakademik.dormitory.repositories.DormitoryRepository;
import pl.grupanet.eakademik.reservation.LaundryReservationRepository;
import pl.grupanet.eakademik.reservation.services.AppReservationService;
import pl.grupanet.eakademik.reservation.services.ReservationService;
import pl.grupanet.eakademik.user.UserProfileRepository;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(MockitoExtension.class)
class AppLaundryReservationServiceTest {

    @Mock
    private UserProfileRepository userProfileRepository;

    @Mock
    private LaundryReservationRepository laundryReservationRepository;

    @Mock
    private ReservationContext reservationContext;

    @Mock
    private DormitoryRepository dormitoryRepository;

    @Test
    void shouldExtendAppReservationServiceAndImplementLaundryReservationService() {
        AppLaundryReservationService service = new AppLaundryReservationService(
                userProfileRepository,
                laundryReservationRepository,
                reservationContext,
                dormitoryRepository
        );

        assertThat(service)
                .isInstanceOf(AppReservationService.class)
                .isInstanceOf(LaundryReservationService.class)
                .isInstanceOf(ReservationService.class);
        assertThat(AppLaundryReservationService.class.getSuperclass()).isEqualTo(AppReservationService.class);
        assertThat(LaundryReservationService.class.getInterfaces()).contains(ReservationService.class);
    }
}
