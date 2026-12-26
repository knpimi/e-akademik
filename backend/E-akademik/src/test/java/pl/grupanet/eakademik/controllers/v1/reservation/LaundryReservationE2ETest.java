package pl.grupanet.eakademik.controllers.v1.reservation;

import org.commons.Role;
import org.commons.users.UserId;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import pl.grupanet.eakademik.authentication.Email;
import pl.grupanet.eakademik.authentication.repositories.RegisteredUser;
import pl.grupanet.eakademik.authentication.repositories.UserRepository;
import pl.grupanet.eakademik.controllers.ApiVersions;
import pl.grupanet.eakademik.dormitory.spec.pk.UniversityNames;
import pl.grupanet.eakademik.register.RegisterResidentRequest;
import pl.grupanet.eakademik.register.RegisterStaffRequest;
import pl.grupanet.eakademik.reservation.dto.ReservationStatus;
import pl.grupanet.eakademik.reservation.services.dto.ReservationByDateDTO;
import pl.grupanet.eakademik.reservation.services.dto.ReservationByRoomsDTO;
import pl.grupanet.eakademik.reservation.services.dto.ReservationDTO;
import pl.grupanet.eakademik.user.dto.ResidentIdDto;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.jpa.hibernate.ddl-auto=create-drop"
)
@Testcontainers
class LaundryReservationE2ETest {

    private static final String AUTH_API_URL = ApiVersions.V1.getPath() + "auth";
    private static final String RESERVATION_API_URL = ApiVersions.V1.getPath() + "reservations/laundry";
    private static final LocalDate DATE_1 = LocalDate.of(2026, 11, 28);
    private static final LocalDate DATE_2 = LocalDate.of(2026, 11, 29);

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void shouldCompleteFullLaundryReservationFlowWithRealJwtAndPostgres() {
        // 1. Unauthenticated request is rejected
        ResponseEntity<String> unauthenticated = restTemplate.getForEntity(
                RESERVATION_API_URL + "/room/211?date={date}", String.class, DATE_1
        );
        assertEquals(HttpStatus.UNAUTHORIZED, unauthenticated.getStatusCode());

        // 2. Seed ADMIN, register STAFF and two RESIDENTs in Ds-3 Bartek
        userRepository.save(new RegisteredUser(
                UserId.generate(),
                new Email("admin.res.e2e@example.com"),
                passwordEncoder.encode("adminpass123"),
                Role.ADMIN
        ));
        HttpHeaders adminHeaders = loginAsBearer("admin.res.e2e@example.com", "adminpass123");

        ResponseEntity<Void> staffReg = restTemplate.exchange(
                AUTH_API_URL + "/register/staff",
                HttpMethod.POST,
                new HttpEntity<>(new RegisterStaffRequest(
                        UniversityNames.POLITECHNIKA_KRAKOWSKA, "Ds-3 Bartek",
                        "Anna", "Nowak", "staff.res.e2e@example.com", "staffpass123"
                ), adminHeaders),
                Void.class
        );
        assertEquals(HttpStatus.CREATED, staffReg.getStatusCode());

        HttpHeaders staffHeaders = loginAsBearer("staff.res.e2e@example.com", "staffpass123");

        for (int i = 1; i <= 2; i++) {
            ResponseEntity<Void> resReg = restTemplate.exchange(
                    AUTH_API_URL + "/register/resident",
                    HttpMethod.POST,
                    new HttpEntity<>(new RegisterResidentRequest(
                            UniversityNames.POLITECHNIKA_KRAKOWSKA, "Ds-3 Bartek", "10" + i + "A",
                            "Jan" + i, "Kowalski", "resident" + i + ".res.e2e@example.com", "residentpass123"
                    ), staffHeaders),
                    Void.class
            );
            assertEquals(HttpStatus.CREATED, resReg.getStatusCode());
        }

        UUID resident1Id = userRepository.findByEmail(new Email("resident1.res.e2e@example.com"))
                .orElseThrow().id().getIdAsUUID();
        UUID resident2Id = userRepository.findByEmail(new Email("resident2.res.e2e@example.com"))
                .orElseThrow().id().getIdAsUUID();

        HttpHeaders resident1Headers = loginAsBearer("resident1.res.e2e@example.com", "residentpass123");
        HttpHeaders resident2Headers = loginAsCookie("resident2.res.e2e@example.com", "residentpass123");

        // 3. Initially all 8 slots in room 211 are OPEN with empty reservedBy lists
        ResponseEntity<List<ReservationDTO>> initialRoom = restTemplate.exchange(
                RESERVATION_API_URL + "/room/211?date={date}",
                HttpMethod.GET,
                new HttpEntity<>(resident1Headers),
                new ParameterizedTypeReference<>() {
                },
                DATE_1
        );
        assertEquals(HttpStatus.OK, initialRoom.getStatusCode());
        assertNotNull(initialRoom.getBody());
        assertEquals(8, initialRoom.getBody().size());
        assertTrue(initialRoom.getBody().stream()
                .allMatch(r -> r.status() == ReservationStatus.OPEN && r.reservedBy().isEmpty()));

        // 4. Both RESIDENT 1 (Bearer) and RESIDENT 2 (Cookie) reserve the SAME slot 0
        LaundryReservationRequest reserveSlot0 = new LaundryReservationRequest(DATE_1, "211", 0);

        ResponseEntity<ReservationDTO> res1Reserve = restTemplate.exchange(
                RESERVATION_API_URL,
                HttpMethod.POST,
                new HttpEntity<>(reserveSlot0, resident1Headers),
                ReservationDTO.class
        );
        assertEquals(HttpStatus.CREATED, res1Reserve.getStatusCode());
        assertNotNull(res1Reserve.getBody());
        assertEquals(ReservationStatus.RESERVED, res1Reserve.getBody().status());
        assertEquals(1, res1Reserve.getBody().reservedBy().size());
        assertEquals(resident1Id, res1Reserve.getBody().reservedBy().getFirst().userId());

        ResponseEntity<ReservationDTO> res2Reserve = restTemplate.exchange(
                RESERVATION_API_URL,
                HttpMethod.POST,
                new HttpEntity<>(reserveSlot0, resident2Headers),
                ReservationDTO.class
        );
        assertEquals(HttpStatus.CREATED, res2Reserve.getStatusCode());
        assertNotNull(res2Reserve.getBody());
        assertEquals(1, res2Reserve.getBody().reservedBy().size());
        assertEquals(resident2Id, res2Reserve.getBody().reservedBy().getFirst().userId());

        // 5. Role enforcement: RESIDENT cannot accept; STAFF cannot reserve
        ResponseEntity<String> residentTriesAccept = restTemplate.exchange(
                RESERVATION_API_URL + "/accept",
                HttpMethod.POST,
                new HttpEntity<>(new StaffLaundryReservationRequest(resident1Id, DATE_1, "211", 0), resident1Headers),
                String.class
        );
        assertEquals(HttpStatus.FORBIDDEN, residentTriesAccept.getStatusCode());

        ResponseEntity<String> staffTriesReserve = restTemplate.exchange(
                RESERVATION_API_URL,
                HttpMethod.POST,
                new HttpEntity<>(reserveSlot0, staffHeaders),
                String.class
        );
        assertEquals(HttpStatus.FORBIDDEN, staffTriesReserve.getStatusCode());

        // 6. RESIDENT 1 sees 8 slots with only themselves in slot 0; STAFF sees 1 slot 0 with BOTH residents
        ResponseEntity<List<ReservationDTO>> resident1View = restTemplate.exchange(
                RESERVATION_API_URL + "/room/211?date={date}",
                HttpMethod.GET,
                new HttpEntity<>(resident1Headers),
                new ParameterizedTypeReference<>() {
                },
                DATE_1
        );
        assertEquals(HttpStatus.OK, resident1View.getStatusCode());
        assertNotNull(resident1View.getBody());
        assertEquals(8, resident1View.getBody().size());
        assertEquals(1, resident1View.getBody().getFirst().reservedBy().size());
        assertEquals(resident1Id, resident1View.getBody().getFirst().reservedBy().getFirst().userId());

        ResponseEntity<ReservationByRoomsDTO> staffRooms = restTemplate.exchange(
                RESERVATION_API_URL + "/rooms?date={date}&statuses=RESERVED",
                HttpMethod.GET,
                new HttpEntity<>(staffHeaders),
                ReservationByRoomsDTO.class,
                DATE_1
        );
        assertEquals(HttpStatus.OK, staffRooms.getStatusCode());
        assertNotNull(staffRooms.getBody());
        List<ReservationDTO> room211Reserved = staffRooms.getBody().rooms().get("211");
        assertEquals(1, room211Reserved.size());
        Set<UUID> waitingResidentIds = room211Reserved.getFirst().reservedBy().stream()
                .map(ResidentIdDto::userId)
                .collect(Collectors.toSet());
        assertEquals(Set.of(resident1Id, resident2Id), waitingResidentIds);

        ResponseEntity<ReservationByDateDTO> staffDates = restTemplate.exchange(
                RESERVATION_API_URL + "?dates={d1}&dates={d2}&statuses=RESERVED",
                HttpMethod.GET,
                new HttpEntity<>(staffHeaders),
                ReservationByDateDTO.class,
                DATE_1,
                DATE_2
        );
        assertEquals(HttpStatus.OK, staffDates.getStatusCode());
        assertNotNull(staffDates.getBody());
        assertEquals(1, staffDates.getBody().dates().get(DATE_1).rooms().get("211").size());
        assertTrue(staffDates.getBody().dates().get(DATE_2).rooms().get("211").isEmpty());

        // 7. STAFF accepts RESIDENT 1's reservation -> slot 0 becomes ACCEPTED with only resident1
        ResponseEntity<ReservationDTO> accepted = restTemplate.exchange(
                RESERVATION_API_URL + "/accept",
                HttpMethod.POST,
                new HttpEntity<>(new StaffLaundryReservationRequest(resident1Id, DATE_1, "211", 0), staffHeaders),
                ReservationDTO.class
        );
        assertEquals(HttpStatus.OK, accepted.getStatusCode());
        assertNotNull(accepted.getBody());
        assertEquals(ReservationStatus.ACCEPTED, accepted.getBody().status());
        assertEquals(1, accepted.getBody().reservedBy().size());
        assertEquals(resident1Id, accepted.getBody().reservedBy().getFirst().userId());
        assertNotNull(accepted.getBody().approvedBy());

        // 8. RESIDENT 2 cancels own reservation on slot 0; STAFF cancels RESIDENT 1's accepted reservation
        ResponseEntity<ReservationDTO> res2Cancel = restTemplate.exchange(
                RESERVATION_API_URL + "?date={date}&roomNumber=211&slotNumber=0",
                HttpMethod.DELETE,
                new HttpEntity<>(resident2Headers),
                ReservationDTO.class,
                DATE_1
        );
        assertEquals(HttpStatus.OK, res2Cancel.getStatusCode());
        assertNotNull(res2Cancel.getBody());
        assertEquals(ReservationStatus.OPEN, res2Cancel.getBody().status());

        ResponseEntity<ReservationDTO> staffCancel = restTemplate.exchange(
                RESERVATION_API_URL + "/staff?residentId={resId}&date={date}&roomNumber=211&slotNumber=0",
                HttpMethod.DELETE,
                new HttpEntity<>(staffHeaders),
                ReservationDTO.class,
                resident1Id,
                DATE_1
        );
        assertEquals(HttpStatus.OK, staffCancel.getStatusCode());
        assertNotNull(staffCancel.getBody());
        assertEquals(ReservationStatus.OPEN, staffCancel.getBody().status());

        // 9. All 8 slots are OPEN again when querying statuses=OPEN
        ResponseEntity<List<ReservationDTO>> afterCancel = restTemplate.exchange(
                RESERVATION_API_URL + "/room/211?date={date}&statuses=OPEN",
                HttpMethod.GET,
                new HttpEntity<>(resident1Headers),
                new ParameterizedTypeReference<>() {
                },
                DATE_1
        );
        assertEquals(HttpStatus.OK, afterCancel.getStatusCode());
        assertNotNull(afterCancel.getBody());
        assertEquals(8, afterCancel.getBody().size());
    }

    private HttpHeaders loginAsBearer(String email, String password) {
        ResponseEntity<Map<String, String>> response = restTemplate.exchange(
                AUTH_API_URL + "/login",
                HttpMethod.POST,
                new HttpEntity<>(Map.of("email", email, "password", password)),
                new ParameterizedTypeReference<>() {
                }
        );
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(response.getBody().get("token"));
        return headers;
    }

    private HttpHeaders loginAsCookie(String email, String password) {
        ResponseEntity<Map<String, String>> response = restTemplate.exchange(
                AUTH_API_URL + "/login",
                HttpMethod.POST,
                new HttpEntity<>(Map.of("email", email, "password", password)),
                new ParameterizedTypeReference<>() {
                }
        );
        assertEquals(HttpStatus.OK, response.getStatusCode());

        List<String> cookies = response.getHeaders().get(HttpHeaders.SET_COOKIE);
        assertNotNull(cookies);
        String jwtCookie = cookies.stream()
                .filter(c -> c.startsWith("jwt_token="))
                .findFirst()
                .orElseThrow()
                .split(";", 2)[0];
        String xsrfCookie = cookies.stream()
                .filter(c -> c.startsWith("XSRF-TOKEN="))
                .findFirst()
                .orElseThrow()
                .split(";", 2)[0];
        String xsrfTokenValue = xsrfCookie.substring("XSRF-TOKEN=".length());

        HttpHeaders headers = new HttpHeaders();
        headers.add(HttpHeaders.COOKIE, jwtCookie + "; " + xsrfCookie);
        headers.set("X-XSRF-TOKEN", xsrfTokenValue);
        return headers;
    }
}
