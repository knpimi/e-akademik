package pl.grupanet.eakademik.reservation.services;

import lombok.NonNull;
import org.commons.users.ResidentId;
import org.commons.users.StaffId;
import pl.grupanet.eakademik.user.UserProfileNotFoundException;
import pl.grupanet.eakademik.user.UserProfileRepository;
import pl.grupanet.eakademik.user.dto.ResidentDto;
import pl.grupanet.eakademik.user.dto.StaffDto;

import java.util.UUID;

class ReservationViewerResolver {

    private final UserProfileRepository userProfileRepository;

    ReservationViewerResolver(@NonNull UserProfileRepository userProfileRepository) {
        this.userProfileRepository = userProfileRepository;
    }

    ReservationViewer resolve(@NonNull UUID finderUUID) {
        try {
            ResidentDto residentDto = userProfileRepository.findByResidentId(new ResidentId(finderUUID));
            return new ReservationViewer(finderUUID, residentDto.dormitoryId(), false);
        } catch (UserProfileNotFoundException e) {
            StaffDto staffDto = userProfileRepository.findByStaffId(new StaffId(finderUUID));
            return new ReservationViewer(finderUUID, staffDto.dormitoryId(), true);
        }
    }
}
