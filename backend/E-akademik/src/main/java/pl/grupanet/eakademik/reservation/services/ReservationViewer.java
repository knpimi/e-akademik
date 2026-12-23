package pl.grupanet.eakademik.reservation.services;

import org.commons.DormitoryId;

import java.util.UUID;

record ReservationViewer(UUID id, DormitoryId dormitoryId, boolean staff) {
}
