package pl.grupanet.eakademik.controllers.v1.reservation;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.commons.users.UserId;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pl.grupanet.eakademik.reservation.dto.ReservationStatus;
import pl.grupanet.eakademik.reservation.services.dto.ReservationByDateDTO;
import pl.grupanet.eakademik.reservation.services.dto.ReservationByRoomsDTO;
import pl.grupanet.eakademik.reservation.services.dto.ReservationDTO;
import pl.grupanet.eakademik.reservation.services.laundry.LaundryReservationService;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("reservations/laundry")
@Tag(name = "Laundry Reservations", description = "Laundry room reservation management for residents and dormitory staff")
class LaundryReservationController {

    private final LaundryReservationService laundryReservationService;

    @Operation(
            summary = "Reserve a laundry slot (RESIDENT only)",
            description = "Creates a new laundry reservation for the authenticated resident."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Laundry slot successfully reserved",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ReservationDTO.class))),
            @ApiResponse(responseCode = "400", description = "Invalid input data, unknown room, or slot already reserved/accepted",
                    content = @Content(mediaType = "text/plain", schema = @Schema(implementation = String.class))),
            @ApiResponse(responseCode = "403", description = "Access denied (RESIDENT role required)", content = @Content)
    })
    @PreAuthorize("hasRole('RESIDENT')")
    @PostMapping
    ResponseEntity<ReservationDTO> reserve(
            @AuthenticationPrincipal UserId userId,
            @RequestBody LaundryReservationRequest request
    ) {
        ReservationDTO reservation = laundryReservationService.reserve(
                requireUserId(userId),
                request.date().atStartOfDay(),
                request.roomNumber(),
                request.slotNumber()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(reservation);
    }

    @Operation(
            summary = "Accept a resident's laundry reservation (STAFF only)",
            description = "Accepts a pending laundry reservation belonging to a resident from the staff member's dormitory."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Reservation successfully accepted",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ReservationDTO.class))),
            @ApiResponse(responseCode = "400", description = "Reservation not found, already accepted, or invalid data",
                    content = @Content(mediaType = "text/plain", schema = @Schema(implementation = String.class))),
            @ApiResponse(responseCode = "403", description = "Access denied (STAFF role required and staff must belong to the reservation's dormitory)", content = @Content)
    })
    @PreAuthorize("hasRole('STAFF')")
    @PostMapping("/accept")
    ResponseEntity<ReservationDTO> accept(
            @AuthenticationPrincipal UserId userId,
            @RequestBody StaffLaundryReservationRequest request
    ) {
        ReservationDTO reservation = laundryReservationService.accept(
                request.residentId(),
                requireUserId(userId),
                request.date().atStartOfDay(),
                request.roomNumber(),
                request.slotNumber()
        );
        return ResponseEntity.ok(reservation);
    }

    @Operation(
            summary = "Cancel own laundry reservation (RESIDENT only)",
            description = "Cancels a RESERVED or ACCEPTED laundry reservation owned by the authenticated resident."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Reservation successfully cancelled",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ReservationDTO.class))),
            @ApiResponse(responseCode = "400", description = "Reservation not found or invalid data",
                    content = @Content(mediaType = "text/plain", schema = @Schema(implementation = String.class))),
            @ApiResponse(responseCode = "403", description = "Access denied (RESIDENT role required)", content = @Content)
    })
    @PreAuthorize("hasRole('RESIDENT')")
    @DeleteMapping
    ResponseEntity<ReservationDTO> cancelByOwner(
            @AuthenticationPrincipal UserId userId,
            @Parameter(description = "Reservation date (YYYY-MM-DD)", example = "2026-11-28", required = true)
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @Parameter(description = "Laundry room number", example = "211", required = true)
            @RequestParam String roomNumber,
            @Parameter(description = "Zero-based slot index", example = "0", required = true)
            @RequestParam int slotNumber
    ) {
        ReservationDTO reservation = laundryReservationService.cancelByOwner(
                requireUserId(userId),
                date.atStartOfDay(),
                roomNumber,
                slotNumber
        );
        return ResponseEntity.ok(reservation);
    }

    @Operation(
            summary = "Cancel an accepted laundry reservation (STAFF only)",
            description = "Cancels an ACCEPTED laundry reservation for a resident from the staff member's dormitory."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Reservation successfully cancelled by staff",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ReservationDTO.class))),
            @ApiResponse(responseCode = "400", description = "Reservation not found, not in ACCEPTED status, or invalid data",
                    content = @Content(mediaType = "text/plain", schema = @Schema(implementation = String.class))),
            @ApiResponse(responseCode = "403", description = "Access denied (STAFF role required and staff must belong to the reservation's dormitory)", content = @Content)
    })
    @PreAuthorize("hasRole('STAFF')")
    @DeleteMapping("/staff")
    ResponseEntity<ReservationDTO> cancelByStaff(
            @AuthenticationPrincipal UserId userId,
            @Parameter(description = "Resident UUID", required = true)
            @RequestParam UUID residentId,
            @Parameter(description = "Reservation date (YYYY-MM-DD)", example = "2026-11-28", required = true)
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @Parameter(description = "Laundry room number", example = "211", required = true)
            @RequestParam String roomNumber,
            @Parameter(description = "Zero-based slot index", example = "0", required = true)
            @RequestParam int slotNumber
    ) {
        ReservationDTO reservation = laundryReservationService.cancelByStaff(
                residentId,
                requireUserId(userId),
                date.atStartOfDay(),
                roomNumber,
                slotNumber
        );
        return ResponseEntity.ok(reservation);
    }

    @Operation(
            summary = "Get laundry reservations for a single room (RESIDENT and STAFF)",
            description = "Returns slots for the given room and date in the authenticated user's dormitory. " +
                    "Residents see open slots and their own reservations; staff see all reservations."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Room reservations retrieved"),
            @ApiResponse(responseCode = "400", description = "Invalid room number or date",
                    content = @Content(mediaType = "text/plain", schema = @Schema(implementation = String.class))),
            @ApiResponse(responseCode = "403", description = "Access denied (RESIDENT or STAFF role required)", content = @Content)
    })
    @PreAuthorize("hasAnyRole('RESIDENT', 'STAFF')")
    @GetMapping("/room/{roomNumber}")
    ResponseEntity<List<ReservationDTO>> findByRoom(
            @AuthenticationPrincipal UserId userId,
            @Parameter(description = "Laundry room number", example = "211", required = true)
            @PathVariable String roomNumber,
            @Parameter(description = "Date to inspect (YYYY-MM-DD)", example = "2026-11-28", required = true)
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @Parameter(description = "Statuses to include (defaults to RESERVED and ACCEPTED)")
            @RequestParam(required = false) List<ReservationStatus> statuses
    ) {
        List<ReservationDTO> reservations = laundryReservationService.findReservations(
                requireUserId(userId),
                date.atStartOfDay(),
                roomNumber,
                resolveStatuses(statuses)
        );
        return ResponseEntity.ok(reservations);
    }

    @Operation(
            summary = "Get laundry reservations for all rooms on a date (RESIDENT and STAFF)",
            description = "Returns reservations grouped by laundry room for a single date in the authenticated user's dormitory."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Reservations grouped by rooms retrieved",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ReservationByRoomsDTO.class))),
            @ApiResponse(responseCode = "400", description = "Invalid parameters",
                    content = @Content(mediaType = "text/plain", schema = @Schema(implementation = String.class))),
            @ApiResponse(responseCode = "403", description = "Access denied (RESIDENT or STAFF role required)", content = @Content)
    })
    @PreAuthorize("hasAnyRole('RESIDENT', 'STAFF')")
    @GetMapping("/rooms")
    ResponseEntity<ReservationByRoomsDTO> findByDate(
            @AuthenticationPrincipal UserId userId,
            @Parameter(description = "Date to inspect (YYYY-MM-DD)", example = "2026-11-28", required = true)
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @Parameter(description = "Statuses to include (defaults to RESERVED and ACCEPTED)")
            @RequestParam(required = false) List<ReservationStatus> statuses
    ) {
        ReservationByRoomsDTO reservations = laundryReservationService.findReservations(
                requireUserId(userId),
                date.atStartOfDay(),
                resolveStatuses(statuses)
        );
        return ResponseEntity.ok(reservations);
    }

    @Operation(
            summary = "Get laundry reservations for multiple dates (RESIDENT and STAFF)",
            description = "Returns reservations grouped by date and laundry room in the authenticated user's dormitory."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Reservations grouped by dates retrieved",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ReservationByDateDTO.class))),
            @ApiResponse(responseCode = "400", description = "Invalid parameters",
                    content = @Content(mediaType = "text/plain", schema = @Schema(implementation = String.class))),
            @ApiResponse(responseCode = "403", description = "Access denied (RESIDENT or STAFF role required)", content = @Content)
    })
    @PreAuthorize("hasAnyRole('RESIDENT', 'STAFF')")
    @GetMapping
    ResponseEntity<ReservationByDateDTO> findByDates(
            @AuthenticationPrincipal UserId userId,
            @Parameter(description = "Dates to inspect (YYYY-MM-DD)", required = true)
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) List<LocalDate> dates,
            @Parameter(description = "Statuses to include (defaults to RESERVED and ACCEPTED)")
            @RequestParam(required = false) List<ReservationStatus> statuses
    ) {
        List<LocalDateTime> dateTimes = dates.stream()
                .map(LocalDate::atStartOfDay)
                .toList();
        ReservationByDateDTO reservations = laundryReservationService.findReservations(
                requireUserId(userId),
                dateTimes,
                resolveStatuses(statuses)
        );
        return ResponseEntity.ok(reservations);
    }

    private UUID requireUserId(UserId userId) {
        if (userId == null) {
            throw new AuthenticationCredentialsNotFoundException("Authenticated user ID is missing");
        }
        return userId.getIdAsUUID();
    }

    private List<ReservationStatus> resolveStatuses(List<ReservationStatus> statuses) {
        // shortcut: default excludes OPEN until AppLaundryReservationService filters OPEN before querying repository.
        return (statuses == null || statuses.isEmpty())
                ? List.of(ReservationStatus.RESERVED, ReservationStatus.ACCEPTED)
                : statuses;
    }
}
