package pl.grupanet.eakademik.controllers.v1.reservation.laundry;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pl.grupanet.eakademik.reservation.services.laundry.LaundryReservationService;

@RestController
@RequestMapping( "reservation/laundry")
@RequiredArgsConstructor
public class LaundryReservationController {
    private final LaundryReservationService laundryReservationService;

}
