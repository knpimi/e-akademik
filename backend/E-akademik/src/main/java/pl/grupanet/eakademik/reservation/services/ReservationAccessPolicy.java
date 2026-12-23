package pl.grupanet.eakademik.reservation.services;

import org.commons.DormitoryId;
import org.commons.users.ResidentId;
import org.springframework.security.access.AccessDeniedException;
import pl.grupanet.eakademik.reservation.dto.TermSnapshot;
import pl.grupanet.eakademik.user.dto.StaffDto;

class ReservationAccessPolicy {

    boolean canView(TermSnapshot snapshot, ReservationViewer viewer) {
        if (viewer.staff() || snapshot.ownerId() == null) {
            return true;
        }
        return snapshot.ownerId().equals(new ResidentId(viewer.id()));
    }

    void ensureStaffBelongsToDormitory(StaffDto staffDto, DormitoryId reservationDormitoryId) {
        if (!staffDto.dormitoryId().equals(reservationDormitoryId)) {
            throw new AccessDeniedException("Staff member does not belong to the reservation's dormitory");
        }
    }
}
