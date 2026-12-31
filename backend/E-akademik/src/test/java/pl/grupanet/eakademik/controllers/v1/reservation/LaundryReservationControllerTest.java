package pl.grupanet.eakademik.controllers.v1.reservation;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.commons.DormitoryId;
import org.commons.Name;
import org.commons.Role;
import org.commons.RoomNumber;
import org.commons.users.ResidentId;
import org.commons.users.StaffId;
import org.commons.users.UserId;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;
import pl.grupanet.eakademik.controllers.ApiVersions;
import pl.grupanet.eakademik.dormitory.spec.pk.UniversityNames;
import pl.grupanet.eakademik.user.UserProfileRepository;
import pl.grupanet.eakademik.user.dto.ResidentDto;
import pl.grupanet.eakademik.user.dto.StaffDto;
import pl.grupanet.eakademik.user.entities.StaffEntity;
import pl.grupanet.eakademik.user.entities.StaffJpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static pl.grupanet.eakademik.authentication.security.CsrfTestSupport.doubleSubmitCsrf;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class LaundryReservationControllerTest {

    private static final String API_URL = ApiVersions.V1.getPath() + "reservations/laundry";
    private static final DormitoryId BARTEK =
            new DormitoryId(UniversityNames.POLITECHNIKA_KRAKOWSKA, new Name("Ds-3 Bartek"));
    private static final LocalDate DATE_1 = LocalDate.of(2026, 11, 28);
    private static final LocalDate DATE_2 = LocalDate.of(2026, 11, 29);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserProfileRepository userProfileRepository;

    @Autowired
    private StaffJpaRepository staffJpaRepository;

    private RequestPostProcessor authAs(UUID uuid, Role role) {
        return authentication(new UsernamePasswordAuthenticationToken(
                new UserId(uuid),
                null,
                List.of(new SimpleGrantedAuthority("ROLE_" + role.name()))
        ));
    }

    private UUID seedResident(String name, String surname, String room) {
        UUID id = UUID.randomUUID();
        userProfileRepository.registerResident(new ResidentDto(
                new ResidentId(id),
                new Name(name),
                new Name(surname),
                BARTEK,
                new RoomNumber(room)
        ));
        return id;
    }

    private UUID seedStaff(String name, String surname) {
        UUID id = UUID.randomUUID();
        userProfileRepository.registerStaff(new StaffDto(
                new StaffId(id),
                new Name(name),
                new Name(surname),
                BARTEK
        ));
        return id;
    }

    private UUID seedStaffInDormitory(String name, String surname, String dormitoryName) {
        UUID id = UUID.randomUUID();
        StaffEntity staff = new StaffEntity();
        staff.setId(id);
        staff.setName(name);
        staff.setSurname(surname);
        staff.setUniversityName(UniversityNames.POLITECHNIKA_KRAKOWSKA);
        staff.setDormitoryName(dormitoryName);
        staffJpaRepository.save(staff);
        return id;
    }

    @Test
    void shouldReturnUnauthorizedForAnonymousAccessToReservationEndpoints() throws Exception {
        LaundryReservationRequest request = new LaundryReservationRequest(DATE_1, "211", 0);

        mockMvc.perform(post(API_URL)
                        .with(doubleSubmitCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get(API_URL + "/room/211").param("date", DATE_1.toString()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldEnforceRoleRestrictionsOnAllMutationAndQueryEndpoints() throws Exception {
        UUID residentId = seedResident("Jan", "Kowalski", "101A");
        UUID staffId = seedStaff("Anna", "Nowak");
        UUID adminId = UUID.randomUUID();

        LaundryReservationRequest reserveReq = new LaundryReservationRequest(DATE_1, "211", 0);
        StaffLaundryReservationRequest acceptReq = new StaffLaundryReservationRequest(residentId, DATE_1, "211", 0);

        // STAFF and ADMIN cannot reserve
        mockMvc.perform(post(API_URL)
                        .with(authAs(staffId, Role.STAFF))
                        .with(doubleSubmitCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reserveReq)))
                .andExpect(status().isForbidden());

        mockMvc.perform(post(API_URL)
                        .with(authAs(adminId, Role.ADMIN))
                        .with(doubleSubmitCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reserveReq)))
                .andExpect(status().isForbidden());

        // RESIDENT and ADMIN cannot accept
        mockMvc.perform(post(API_URL + "/accept")
                        .with(authAs(residentId, Role.RESIDENT))
                        .with(doubleSubmitCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(acceptReq)))
                .andExpect(status().isForbidden());

        mockMvc.perform(post(API_URL + "/accept")
                        .with(authAs(adminId, Role.ADMIN))
                        .with(doubleSubmitCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(acceptReq)))
                .andExpect(status().isForbidden());

        // STAFF cannot cancelByOwner; RESIDENT cannot cancelByStaff
        mockMvc.perform(delete(API_URL)
                        .with(authAs(staffId, Role.STAFF))
                        .with(doubleSubmitCsrf())
                        .param("date", DATE_1.toString())
                        .param("roomNumber", "211")
                        .param("slotNumber", "0"))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete(API_URL + "/staff")
                        .with(authAs(residentId, Role.RESIDENT))
                        .with(doubleSubmitCsrf())
                        .param("residentId", residentId.toString())
                        .param("date", DATE_1.toString())
                        .param("roomNumber", "211")
                        .param("slotNumber", "0"))
                .andExpect(status().isForbidden());

        // ADMIN cannot query dormitory reservations
        mockMvc.perform(get(API_URL + "/room/211")
                        .with(authAs(adminId, Role.ADMIN))
                        .param("date", DATE_1.toString()))
                .andExpect(status().isForbidden());

        mockMvc.perform(get(API_URL + "/rooms")
                        .with(authAs(adminId, Role.ADMIN))
                        .param("date", DATE_1.toString()))
                .andExpect(status().isForbidden());

        mockMvc.perform(get(API_URL)
                        .with(authAs(adminId, Role.ADMIN))
                        .param("dates", DATE_1.toString()))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldReserveAcceptAndCancelReservationsWithProperVisibilityAndGrouping() throws Exception {
        UUID resident1 = seedResident("Jan", "Kowalski", "101A");
        UUID resident2 = seedResident("Piotr", "Nowak", "102B");
        UUID staff = seedStaff("Anna", "Admin");

        LaundryReservationRequest reserveSlot0 = new LaundryReservationRequest(DATE_1, "211", 0);

        // Both residents reserve the SAME slot 0 in room 211
        mockMvc.perform(post(API_URL)
                        .with(authAs(resident1, Role.RESIDENT))
                        .with(doubleSubmitCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reserveSlot0)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.reservedRoomNumber").value("211"))
                .andExpect(jsonPath("$.slotNumber").value(0))
                .andExpect(jsonPath("$.status").value("RESERVED"))
                .andExpect(jsonPath("$.reservedBy", hasSize(1)))
                .andExpect(jsonPath("$.reservedBy[0].userId").value(resident1.toString()))
                .andExpect(jsonPath("$.approvedBy").doesNotExist());

        // Before resident2 reserves slot 0, resident2 still sees it as RESERVED with empty reservedBy
        mockMvc.perform(get(API_URL + "/room/211")
                        .with(authAs(resident2, Role.RESIDENT))
                        .param("date", DATE_1.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(8)))
                .andExpect(jsonPath("$[0].slotNumber").value(0))
                .andExpect(jsonPath("$[0].status").value("RESERVED"))
                .andExpect(jsonPath("$[0].reservedBy", hasSize(0)))
                .andExpect(jsonPath("$[1].status").value("OPEN"));

        mockMvc.perform(post(API_URL)
                        .with(authAs(resident2, Role.RESIDENT))
                        .with(doubleSubmitCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reserveSlot0)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slotNumber").value(0))
                .andExpect(jsonPath("$.status").value("RESERVED"))
                .andExpect(jsonPath("$.reservedBy", hasSize(1)))
                .andExpect(jsonPath("$.reservedBy[0].userId").value(resident2.toString()));

        // Resident 1 sees 8 slots (slot 0 with only resident1 + 7 OPEN slots with empty reservedBy)
        mockMvc.perform(get(API_URL + "/room/211")
                        .with(authAs(resident1, Role.RESIDENT))
                        .param("date", DATE_1.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(8)))
                .andExpect(jsonPath("$[0].slotNumber").value(0))
                .andExpect(jsonPath("$[0].status").value("RESERVED"))
                .andExpect(jsonPath("$[0].reservedBy", hasSize(1)))
                .andExpect(jsonPath("$[0].reservedBy[0].userId").value(resident1.toString()))
                .andExpect(jsonPath("$[1].status").value("OPEN"))
                .andExpect(jsonPath("$[1].reservedBy", hasSize(0)));

        // Resident 2 also sees their own reservation on slot 0
        mockMvc.perform(get(API_URL + "/room/211")
                        .with(authAs(resident2, Role.RESIDENT))
                        .param("date", DATE_1.toString())
                        .param("statuses", "RESERVED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].reservedBy", hasSize(1)))
                .andExpect(jsonPath("$[0].reservedBy[0].userId").value(resident2.toString()));

        // Staff sees 8 slots (1 DTO per slot), with BOTH residents grouped inside slot 0's reservedBy array
        mockMvc.perform(get(API_URL + "/room/211")
                        .with(authAs(staff, Role.STAFF))
                        .param("date", DATE_1.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(8)))
                .andExpect(jsonPath("$[0].slotNumber").value(0))
                .andExpect(jsonPath("$[0].status").value("RESERVED"))
                .andExpect(jsonPath("$[0].reservedBy", hasSize(2)))
                .andExpect(jsonPath("$[0].reservedBy[*].userId",
                        containsInAnyOrder(resident1.toString(), resident2.toString())));

        // Querying OPEN only returns the 7 unoccupied slots
        mockMvc.perform(get(API_URL + "/room/211")
                        .with(authAs(resident1, Role.RESIDENT))
                        .param("date", DATE_1.toString())
                        .param("statuses", "OPEN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(7)));

        // Staff accepts resident1's reservation -> slot 0 becomes ACCEPTED with only resident1
        StaffLaundryReservationRequest acceptReq = new StaffLaundryReservationRequest(resident1, DATE_1, "211", 0);
        mockMvc.perform(post(API_URL + "/accept")
                        .with(authAs(staff, Role.STAFF))
                        .with(doubleSubmitCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(acceptReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.reservedBy", hasSize(1)))
                .andExpect(jsonPath("$.reservedBy[0].userId").value(resident1.toString()))
                .andExpect(jsonPath("$.approvedBy.userId").value(staff.toString()));

        // After accept(), leftover RESERVED entry is hidden for staff (statuses=RESERVED is empty)
        mockMvc.perform(get(API_URL + "/room/211")
                        .with(authAs(staff, Role.STAFF))
                        .param("date", DATE_1.toString())
                        .param("statuses", "RESERVED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // After accept(), resident2 no longer sees slot 0 (neither in all statuses nor in statuses=RESERVED)
        mockMvc.perform(get(API_URL + "/room/211")
                        .with(authAs(resident2, Role.RESIDENT))
                        .param("date", DATE_1.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(7)))
                .andExpect(jsonPath("$[0].slotNumber").value(1))
                .andExpect(jsonPath("$[0].status").value("OPEN"));

        mockMvc.perform(get(API_URL + "/room/211")
                        .with(authAs(resident2, Role.RESIDENT))
                        .param("date", DATE_1.toString())
                        .param("statuses", "RESERVED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // Query all rooms for a single date and multiple dates
        mockMvc.perform(get(API_URL + "/rooms")
                        .with(authAs(staff, Role.STAFF))
                        .param("date", DATE_1.toString())
                        .param("statuses", "ACCEPTED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rooms['211']", hasSize(1)))
                .andExpect(jsonPath("$.rooms['211'][0].status").value("ACCEPTED"))
                .andExpect(jsonPath("$.rooms['211'][0].reservedBy", hasSize(1)))
                .andExpect(jsonPath("$.rooms['211'][0].reservedBy[0].userId").value(resident1.toString()));

        mockMvc.perform(get(API_URL)
                        .with(authAs(staff, Role.STAFF))
                        .param("dates", DATE_1.toString(), DATE_2.toString())
                        .param("statuses", "ACCEPTED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dates['" + DATE_1 + "'].rooms['211']", hasSize(1)))
                .andExpect(jsonPath("$.dates['" + DATE_2 + "'].rooms['211']", hasSize(0)));

        // Resident 2 cancels their own unaccepted reservation on slot 0
        mockMvc.perform(delete(API_URL)
                        .with(authAs(resident2, Role.RESIDENT))
                        .with(doubleSubmitCsrf())
                        .param("date", DATE_1.toString())
                        .param("roomNumber", "211")
                        .param("slotNumber", "0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OPEN"));

        // Staff cancels resident 1's accepted reservation on slot 0
        mockMvc.perform(delete(API_URL + "/staff")
                        .with(authAs(staff, Role.STAFF))
                        .with(doubleSubmitCsrf())
                        .param("residentId", resident1.toString())
                        .param("date", DATE_1.toString())
                        .param("roomNumber", "211")
                        .param("slotNumber", "0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OPEN"));
    }

    @Test
    void shouldReturnBadRequestForInvalidPayloadOrDuplicateReservation() throws Exception {
        UUID resident = seedResident("Jan", "Kowalski", "101A");

        // Missing date in JSON body
        mockMvc.perform(post(API_URL)
                        .with(authAs(resident, Role.RESIDENT))
                        .with(doubleSubmitCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roomNumber\":\"211\",\"slotNumber\":0}"))
                .andExpect(status().isBadRequest());

        // Negative slot number
        LaundryReservationRequest negativeSlot = new LaundryReservationRequest(DATE_1, "211", -1);
        mockMvc.perform(post(API_URL)
                        .with(authAs(resident, Role.RESIDENT))
                        .with(doubleSubmitCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(negativeSlot)))
                .andExpect(status().isBadRequest());

        // Duplicate reservation for the same slot by the same resident
        LaundryReservationRequest validReq = new LaundryReservationRequest(DATE_1, "211", 0);
        mockMvc.perform(post(API_URL)
                        .with(authAs(resident, Role.RESIDENT))
                        .with(doubleSubmitCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validReq)))
                .andExpect(status().isCreated());

        mockMvc.perform(post(API_URL)
                        .with(authAs(resident, Role.RESIDENT))
                        .with(doubleSubmitCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validReq)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldPreventResidentFromCancellingAnotherResidentsReservation() throws Exception {
        UUID resident1 = seedResident("Jan", "Kowalski", "101A");
        UUID resident2 = seedResident("Piotr", "Nowak", "102B");
        UUID staff = seedStaff("Anna", "Admin");

        LaundryReservationRequest reserveSlot0 = new LaundryReservationRequest(DATE_1, "211", 0);
        mockMvc.perform(post(API_URL)
                        .with(authAs(resident1, Role.RESIDENT))
                        .with(doubleSubmitCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reserveSlot0)))
                .andExpect(status().isCreated());

        // Resident 2 cannot cancel resident 1's RESERVED slot
        mockMvc.perform(delete(API_URL)
                        .with(authAs(resident2, Role.RESIDENT))
                        .with(doubleSubmitCsrf())
                        .param("date", DATE_1.toString())
                        .param("roomNumber", "211")
                        .param("slotNumber", "0"))
                .andExpect(status().isBadRequest());

        // Resident 1's RESERVED entry remains intact
        mockMvc.perform(get(API_URL + "/room/211")
                        .with(authAs(staff, Role.STAFF))
                        .param("date", DATE_1.toString())
                        .param("statuses", "RESERVED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].reservedBy[0].userId").value(resident1.toString()));

        // Staff accepts resident 1's reservation
        StaffLaundryReservationRequest acceptReq = new StaffLaundryReservationRequest(resident1, DATE_1, "211", 0);
        mockMvc.perform(post(API_URL + "/accept")
                        .with(authAs(staff, Role.STAFF))
                        .with(doubleSubmitCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(acceptReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));

        // Resident 2 cannot cancel resident 1's ACCEPTED slot
        mockMvc.perform(delete(API_URL)
                        .with(authAs(resident2, Role.RESIDENT))
                        .with(doubleSubmitCsrf())
                        .param("date", DATE_1.toString())
                        .param("roomNumber", "211")
                        .param("slotNumber", "0"))
                .andExpect(status().isBadRequest());

        // Resident 1's ACCEPTED entry remains intact
        mockMvc.perform(get(API_URL + "/room/211")
                        .with(authAs(staff, Role.STAFF))
                        .param("date", DATE_1.toString())
                        .param("statuses", "ACCEPTED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].reservedBy[0].userId").value(resident1.toString()));
    }

    @Test
    void shouldForbidStaffFromDifferentDormitoryFromAcceptingOrCancellingReservation() throws Exception {
        UUID resident = seedResident("Jan", "Kowalski", "101A");
        UUID bartekStaff = seedStaff("Anna", "Bartek");
        UUID otherDormStaff = seedStaffInDormitory("Marek", "Rumcajs", "Ds-1 Rumcajs");

        LaundryReservationRequest reserveSlot0 = new LaundryReservationRequest(DATE_1, "211", 0);
        mockMvc.perform(post(API_URL)
                        .with(authAs(resident, Role.RESIDENT))
                        .with(doubleSubmitCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reserveSlot0)))
                .andExpect(status().isCreated());

        // Staff from another dormitory cannot accept Bartek reservation
        StaffLaundryReservationRequest acceptReq = new StaffLaundryReservationRequest(resident, DATE_1, "211", 0);
        mockMvc.perform(post(API_URL + "/accept")
                        .with(authAs(otherDormStaff, Role.STAFF))
                        .with(doubleSubmitCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(acceptReq)))
                .andExpect(status().isForbidden());

        // Reservation remains RESERVED (not accepted)
        mockMvc.perform(get(API_URL + "/room/211")
                        .with(authAs(bartekStaff, Role.STAFF))
                        .param("date", DATE_1.toString())
                        .param("statuses", "RESERVED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].status").value("RESERVED"));

        // Bartek staff accepts the reservation
        mockMvc.perform(post(API_URL + "/accept")
                        .with(authAs(bartekStaff, Role.STAFF))
                        .with(doubleSubmitCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(acceptReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));

        // Staff from another dormitory cannot cancel Bartek accepted reservation
        mockMvc.perform(delete(API_URL + "/staff")
                        .with(authAs(otherDormStaff, Role.STAFF))
                        .with(doubleSubmitCsrf())
                        .param("residentId", resident.toString())
                        .param("date", DATE_1.toString())
                        .param("roomNumber", "211")
                        .param("slotNumber", "0"))
                .andExpect(status().isForbidden());

        // Reservation remains ACCEPTED (not cancelled)
        mockMvc.perform(get(API_URL + "/room/211")
                        .with(authAs(bartekStaff, Role.STAFF))
                        .param("date", DATE_1.toString())
                        .param("statuses", "ACCEPTED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].status").value("ACCEPTED"));
    }

    @Test
    void shouldReturnBadRequestForNegativeAndOutOfRangeSlotNumbersAcrossEndpoints() throws Exception {
        UUID resident = seedResident("Jan", "Kowalski", "101A");
        UUID staff = seedStaff("Anna", "Nowak");

        for (int invalidSlot : List.of(-1, 8, 99)) {
            LaundryReservationRequest reserveReq = new LaundryReservationRequest(DATE_1, "211", invalidSlot);
            mockMvc.perform(post(API_URL)
                            .with(authAs(resident, Role.RESIDENT))
                            .with(doubleSubmitCsrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(reserveReq)))
                    .andExpect(status().isBadRequest());

            StaffLaundryReservationRequest acceptReq = new StaffLaundryReservationRequest(resident, DATE_1, "211", invalidSlot);
            mockMvc.perform(post(API_URL + "/accept")
                            .with(authAs(staff, Role.STAFF))
                            .with(doubleSubmitCsrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(acceptReq)))
                    .andExpect(status().isBadRequest());

            mockMvc.perform(delete(API_URL)
                            .with(authAs(resident, Role.RESIDENT))
                            .with(doubleSubmitCsrf())
                            .param("date", DATE_1.toString())
                            .param("roomNumber", "211")
                            .param("slotNumber", String.valueOf(invalidSlot)))
                    .andExpect(status().isBadRequest());

            mockMvc.perform(delete(API_URL + "/staff")
                            .with(authAs(staff, Role.STAFF))
                            .with(doubleSubmitCsrf())
                            .param("residentId", resident.toString())
                            .param("date", DATE_1.toString())
                            .param("roomNumber", "211")
                            .param("slotNumber", String.valueOf(invalidSlot)))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void shouldReturnBadRequestForUnknownBlankOrMissingRoomNumberAcrossEndpoints() throws Exception {
        UUID resident = seedResident("Jan", "Kowalski", "101A");
        UUID staff = seedStaff("Anna", "Nowak");

        for (String invalidRoom : List.of("999", "   ")) {
            LaundryReservationRequest reserveReq = new LaundryReservationRequest(DATE_1, invalidRoom, 0);
            mockMvc.perform(post(API_URL)
                            .with(authAs(resident, Role.RESIDENT))
                            .with(doubleSubmitCsrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(reserveReq)))
                    .andExpect(status().isBadRequest());

            StaffLaundryReservationRequest acceptReq = new StaffLaundryReservationRequest(resident, DATE_1, invalidRoom, 0);
            mockMvc.perform(post(API_URL + "/accept")
                            .with(authAs(staff, Role.STAFF))
                            .with(doubleSubmitCsrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(acceptReq)))
                    .andExpect(status().isBadRequest());

            mockMvc.perform(delete(API_URL)
                            .with(authAs(resident, Role.RESIDENT))
                            .with(doubleSubmitCsrf())
                            .param("date", DATE_1.toString())
                            .param("roomNumber", invalidRoom)
                            .param("slotNumber", "0"))
                    .andExpect(status().isBadRequest());

            mockMvc.perform(delete(API_URL + "/staff")
                            .with(authAs(staff, Role.STAFF))
                            .with(doubleSubmitCsrf())
                            .param("residentId", resident.toString())
                            .param("date", DATE_1.toString())
                            .param("roomNumber", invalidRoom)
                            .param("slotNumber", "0"))
                    .andExpect(status().isBadRequest());

            mockMvc.perform(get(API_URL + "/room/{roomNumber}", invalidRoom)
                            .with(authAs(resident, Role.RESIDENT))
                            .param("date", DATE_1.toString()))
                    .andExpect(status().isBadRequest());
        }

        // Missing roomNumber in JSON payloads
        mockMvc.perform(post(API_URL)
                        .with(authAs(resident, Role.RESIDENT))
                        .with(doubleSubmitCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"date\":\"2026-11-28\",\"slotNumber\":0}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post(API_URL + "/accept")
                        .with(authAs(staff, Role.STAFF))
                        .with(doubleSubmitCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"residentId\":\"" + resident + "\",\"date\":\"2026-11-28\",\"slotNumber\":0}"))
                .andExpect(status().isBadRequest());
    }
}
