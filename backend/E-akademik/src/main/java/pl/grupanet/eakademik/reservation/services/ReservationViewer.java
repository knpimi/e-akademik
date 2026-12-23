package pl.grupanet.eakademik.reservation.services;

import org.commons.DormitoryId;

import java.util.Objects;
import java.util.UUID;

record ReservationViewer(UUID id, DormitoryId dormitoryId, boolean staff) {
    ReservationViewer {
        Objects.requireNonNull(id, "Viewer id is required");
        Objects.requireNonNull(dormitoryId, "Dormitory id is required");
    }
}
