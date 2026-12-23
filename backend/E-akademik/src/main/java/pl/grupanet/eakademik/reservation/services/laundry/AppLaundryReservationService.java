package pl.grupanet.eakademik.reservation.services.laundry;

import pl.grupanet.eakademik.dormitory.repositories.DormitoryRepository;
import pl.grupanet.eakademik.reservation.LaundryReservationRepository;
import pl.grupanet.eakademik.reservation.services.AppReservationService;
import pl.grupanet.eakademik.user.UserProfileRepository;

class AppLaundryReservationService extends AppReservationService implements LaundryReservationService {

    AppLaundryReservationService(UserProfileRepository userProfileRepository,
                                 LaundryReservationRepository laundryReservationRepository,
                                 ReservationContext reservationContext,
                                 DormitoryRepository dormitoryRepository) {
        super(userProfileRepository, laundryReservationRepository, reservationContext, dormitoryRepository);
    }
}
