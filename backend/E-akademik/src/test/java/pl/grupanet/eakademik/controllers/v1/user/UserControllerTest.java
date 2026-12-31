package pl.grupanet.eakademik.controllers.v1.user;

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
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;
import pl.grupanet.eakademik.controllers.ApiVersions;
import pl.grupanet.eakademik.dormitory.spec.pk.UniversityNames;
import pl.grupanet.eakademik.user.UserProfileRepository;
import pl.grupanet.eakademik.user.dto.ResidentDto;
import pl.grupanet.eakademik.user.dto.StaffDto;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static pl.grupanet.eakademik.authentication.security.CsrfTestSupport.doubleSubmitCsrf;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class UserControllerTest {
    private static final String API_URL = ApiVersions.V1.getPath() + "user";
    private static final DormitoryId EXISTING_DORMITORY =
            new DormitoryId(UniversityNames.POLITECHNIKA_KRAKOWSKA, new Name("Ds-3 Bartek"));

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserProfileRepository userProfileRepository;

    private RequestPostProcessor authAs(UUID uuid, Role role) {
        return authentication(new UsernamePasswordAuthenticationToken(
                new UserId(uuid),
                null,
                List.of(new SimpleGrantedAuthority("ROLE_" + role.name()))
        ));
    }

    @Test
    @WithMockUser(roles = "STAFF")
    void shouldUpdateResidentWhenStaffIsAuthenticated() throws Exception {
        UUID uuid = UUID.randomUUID();
        ResidentId residentId = new ResidentId(uuid);
        userProfileRepository.registerResident(new ResidentDto(
                residentId,
                new Name("Jan"),
                new Name("Kowalski"),
                EXISTING_DORMITORY,
                new RoomNumber("101A")
        ));

        UpdateResidentRequest request = new UpdateResidentRequest(
                UniversityNames.POLITECHNIKA_KRAKOWSKA,
                "Ds-3 Bartek",
                "204B",
                "Janusz",
                "Nowak"
        );

        mockMvc.perform(put(API_URL + "/resident/{id}", uuid)
                        .with(doubleSubmitCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(uuid.toString()))
                .andExpect(jsonPath("$.name").value("Janusz"))
                .andExpect(jsonPath("$.surname").value("Nowak"))
                .andExpect(jsonPath("$.universityName").value("POLITECHNIKA_KRAKOWSKA"))
                .andExpect(jsonPath("$.dormitoryName").value("Ds-3 Bartek"))
                .andExpect(jsonPath("$.roomNumber").value("204B"));

        ResidentDto persisted = userProfileRepository.findByResidentId(residentId);
        assertEquals(new Name("Janusz"), persisted.name());
        assertEquals(new Name("Nowak"), persisted.surname());
        assertEquals(new RoomNumber("204B"), persisted.roomNumber());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void shouldUpdateResidentWhenAdminIsAuthenticated() throws Exception {
        UUID uuid = UUID.randomUUID();
        userProfileRepository.registerResident(new ResidentDto(
                new ResidentId(uuid),
                new Name("Jan"),
                new Name("Kowalski"),
                EXISTING_DORMITORY,
                new RoomNumber("101A")
        ));

        UpdateResidentRequest request = new UpdateResidentRequest(
                UniversityNames.POLITECHNIKA_KRAKOWSKA,
                "Ds-3 Bartek",
                "308B",
                "Jan",
                "Kowalski"
        );

        mockMvc.perform(put(API_URL + "/resident/{id}", uuid)
                        .with(doubleSubmitCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roomNumber").value("308B"));
    }

    @Test
    @WithMockUser(roles = "RESIDENT")
    void shouldForbidResidentUpdateForResidentRole() throws Exception {
        UpdateResidentRequest request = new UpdateResidentRequest(
                UniversityNames.POLITECHNIKA_KRAKOWSKA,
                "Ds-3 Bartek",
                "204B",
                "Jan",
                "Kowalski"
        );

        mockMvc.perform(put(API_URL + "/resident/{id}", UUID.randomUUID())
                        .with(doubleSubmitCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldReturnUnauthorizedForAnonymousResidentUpdate() throws Exception {
        UpdateResidentRequest request = new UpdateResidentRequest(
                UniversityNames.POLITECHNIKA_KRAKOWSKA,
                "Ds-3 Bartek",
                "204B",
                "Jan",
                "Kowalski"
        );

        mockMvc.perform(put(API_URL + "/resident/{id}", UUID.randomUUID())
                        .with(doubleSubmitCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = "STAFF")
    void shouldReturnBadRequestWhenUpdatingNonExistentResident() throws Exception {
        UpdateResidentRequest request = new UpdateResidentRequest(
                UniversityNames.POLITECHNIKA_KRAKOWSKA,
                "Ds-3 Bartek",
                "204B",
                "Jan",
                "Kowalski"
        );

        mockMvc.perform(put(API_URL + "/resident/{id}", UUID.randomUUID())
                        .with(doubleSubmitCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(roles = "STAFF")
    void shouldReturnBadRequestWhenUpdatingResidentWithNonExistentDormitory() throws Exception {
        UUID uuid = UUID.randomUUID();
        userProfileRepository.registerResident(new ResidentDto(
                new ResidentId(uuid),
                new Name("Jan"),
                new Name("Kowalski"),
                EXISTING_DORMITORY,
                new RoomNumber("101A")
        ));

        UpdateResidentRequest request = new UpdateResidentRequest(
                UniversityNames.POLITECHNIKA_KRAKOWSKA,
                "Nieistniejacy Akademik",
                "204B",
                "Jan",
                "Kowalski"
        );

        mockMvc.perform(put(API_URL + "/resident/{id}", uuid)
                        .with(doubleSubmitCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void shouldUpdateStaffWhenAdminIsAuthenticated() throws Exception {
        UUID uuid = UUID.randomUUID();
        StaffId staffId = new StaffId(uuid);
        userProfileRepository.registerStaff(new StaffDto(
                staffId,
                new Name("Anna"),
                new Name("Nowak"),
                EXISTING_DORMITORY
        ));

        UpdateStaffRequest request = new UpdateStaffRequest(
                UniversityNames.POLITECHNIKA_KRAKOWSKA,
                "Ds-3 Bartek",
                "Anna",
                "Kowalska"
        );

        mockMvc.perform(put(API_URL + "/staff/{id}", uuid)
                        .with(doubleSubmitCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(uuid.toString()))
                .andExpect(jsonPath("$.name").value("Anna"))
                .andExpect(jsonPath("$.surname").value("Kowalska"))
                .andExpect(jsonPath("$.universityName").value("POLITECHNIKA_KRAKOWSKA"))
                .andExpect(jsonPath("$.dormitoryName").value("Ds-3 Bartek"));

        StaffDto persisted = userProfileRepository.findByStaffId(staffId);
        assertEquals(new Name("Kowalska"), persisted.surname());
    }

    @Test
    @WithMockUser(roles = "STAFF")
    void shouldForbidStaffUpdateForStaffRole() throws Exception {
        UpdateStaffRequest request = new UpdateStaffRequest(
                UniversityNames.POLITECHNIKA_KRAKOWSKA,
                "Ds-3 Bartek",
                "Anna",
                "Nowak"
        );

        mockMvc.perform(put(API_URL + "/staff/{id}", UUID.randomUUID())
                        .with(doubleSubmitCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "RESIDENT")
    void shouldForbidStaffUpdateForResidentRole() throws Exception {
        UpdateStaffRequest request = new UpdateStaffRequest(
                UniversityNames.POLITECHNIKA_KRAKOWSKA,
                "Ds-3 Bartek",
                "Anna",
                "Nowak"
        );

        mockMvc.perform(put(API_URL + "/staff/{id}", UUID.randomUUID())
                        .with(doubleSubmitCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void shouldReturnBadRequestWhenUpdatingNonExistentStaff() throws Exception {
        UpdateStaffRequest request = new UpdateStaffRequest(
                UniversityNames.POLITECHNIKA_KRAKOWSKA,
                "Ds-3 Bartek",
                "Anna",
                "Nowak"
        );

        mockMvc.perform(put(API_URL + "/staff/{id}", UUID.randomUUID())
                        .with(doubleSubmitCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldGetOwnResidentProfileWhenResidentIsAuthenticated() throws Exception {
        UUID uuid = UUID.randomUUID();
        userProfileRepository.registerResident(new ResidentDto(
                new ResidentId(uuid),
                new Name("Jan"),
                new Name("Kowalski"),
                EXISTING_DORMITORY,
                new RoomNumber("204B")
        ));

        mockMvc.perform(get(API_URL + "/resident/{id}", uuid)
                        .with(authAs(uuid, Role.RESIDENT)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(uuid.toString()))
                .andExpect(jsonPath("$.name").value("Jan"))
                .andExpect(jsonPath("$.surname").value("Kowalski"))
                .andExpect(jsonPath("$.universityName").value("POLITECHNIKA_KRAKOWSKA"))
                .andExpect(jsonPath("$.dormitoryName").value("Ds-3 Bartek"))
                .andExpect(jsonPath("$.roomNumber").value("204B"));
    }

    @Test
    void shouldForbidResidentFromGettingAnotherResidentProfile() throws Exception {
        UUID requesterId = UUID.randomUUID();
        UUID otherResidentId = UUID.randomUUID();
        userProfileRepository.registerResident(new ResidentDto(
                new ResidentId(otherResidentId),
                new Name("Jan"),
                new Name("Kowalski"),
                EXISTING_DORMITORY,
                new RoomNumber("204B")
        ));

        mockMvc.perform(get(API_URL + "/resident/{id}", otherResidentId)
                        .with(authAs(requesterId, Role.RESIDENT)))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldForbidResidentFromProbingNonExistentResidentId() throws Exception {
        UUID requesterId = UUID.randomUUID();
        UUID nonExistentId = UUID.randomUUID();

        mockMvc.perform(get(API_URL + "/resident/{id}", nonExistentId)
                        .with(authAs(requesterId, Role.RESIDENT)))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldAllowStaffToGetAnyResidentProfile() throws Exception {
        UUID residentId = UUID.randomUUID();
        userProfileRepository.registerResident(new ResidentDto(
                new ResidentId(residentId),
                new Name("Jan"),
                new Name("Kowalski"),
                EXISTING_DORMITORY,
                new RoomNumber("204B")
        ));

        mockMvc.perform(get(API_URL + "/resident/{id}", residentId)
                        .with(authAs(UUID.randomUUID(), Role.STAFF)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(residentId.toString()))
                .andExpect(jsonPath("$.name").value("Jan"));
    }

    @Test
    void shouldAllowAdminToGetAnyResidentProfile() throws Exception {
        UUID residentId = UUID.randomUUID();
        userProfileRepository.registerResident(new ResidentDto(
                new ResidentId(residentId),
                new Name("Jan"),
                new Name("Kowalski"),
                EXISTING_DORMITORY,
                new RoomNumber("204B")
        ));

        mockMvc.perform(get(API_URL + "/resident/{id}", residentId)
                        .with(authAs(UUID.randomUUID(), Role.ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(residentId.toString()))
                .andExpect(jsonPath("$.name").value("Jan"));
    }

    @Test
    @WithMockUser(roles = "RESIDENT")
    void shouldReturnUnauthorizedWhenResidentPrincipalUserIdIsMissing() throws Exception {
        mockMvc.perform(get(API_URL + "/resident/{id}", UUID.randomUUID()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldReturnUnauthorizedWhenGettingResidentUnauthenticated() throws Exception {
        mockMvc.perform(get(API_URL + "/resident/{id}", UUID.randomUUID()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldReturnBadRequestWhenResidentNotFoundForStaff() throws Exception {
        mockMvc.perform(get(API_URL + "/resident/{id}", UUID.randomUUID())
                        .with(authAs(UUID.randomUUID(), Role.STAFF)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(roles = "STAFF")
    void shouldGetStaffByIdWhenAuthenticated() throws Exception {
        UUID uuid = UUID.randomUUID();
        userProfileRepository.registerStaff(new StaffDto(
                new StaffId(uuid),
                new Name("Anna"),
                new Name("Nowak"),
                EXISTING_DORMITORY
        ));

        mockMvc.perform(get(API_URL + "/staff/{id}", uuid))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(uuid.toString()))
                .andExpect(jsonPath("$.name").value("Anna"))
                .andExpect(jsonPath("$.surname").value("Nowak"))
                .andExpect(jsonPath("$.universityName").value("POLITECHNIKA_KRAKOWSKA"))
                .andExpect(jsonPath("$.dormitoryName").value("Ds-3 Bartek"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void shouldAllowAdminToGetStaffById() throws Exception {
        UUID uuid = UUID.randomUUID();
        userProfileRepository.registerStaff(new StaffDto(
                new StaffId(uuid),
                new Name("Anna"),
                new Name("Nowak"),
                EXISTING_DORMITORY
        ));

        mockMvc.perform(get(API_URL + "/staff/{id}", uuid))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(uuid.toString()));
    }

    @Test
    void shouldForbidResidentFromGettingStaffById() throws Exception {
        UUID staffId = UUID.randomUUID();
        userProfileRepository.registerStaff(new StaffDto(
                new StaffId(staffId),
                new Name("Anna"),
                new Name("Nowak"),
                EXISTING_DORMITORY
        ));

        mockMvc.perform(get(API_URL + "/staff/{id}", staffId)
                        .with(authAs(UUID.randomUUID(), Role.RESIDENT)))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "STAFF")
    void shouldReturnBadRequestWhenStaffNotFound() throws Exception {
        mockMvc.perform(get(API_URL + "/staff/{id}", UUID.randomUUID()))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(roles = "STAFF")
    void shouldGetMultipleResidentsByIdsAndOmitMissingOnes() throws Exception {
        UUID uuid1 = UUID.randomUUID();
        UUID uuid2 = UUID.randomUUID();
        UUID missingUuid = UUID.randomUUID();

        userProfileRepository.registerResident(new ResidentDto(
                new ResidentId(uuid1), new Name("Jan"), new Name("Kowalski"), EXISTING_DORMITORY, new RoomNumber("101A")
        ));
        userProfileRepository.registerResident(new ResidentDto(
                new ResidentId(uuid2), new Name("Adam"), new Name("Nowak"), EXISTING_DORMITORY, new RoomNumber("102B")
        ));

        mockMvc.perform(get(API_URL + "/residents")
                        .param("ids", uuid1.toString(), uuid2.toString(), missingUuid.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$['" + uuid1 + "'].name").value("Jan"))
                .andExpect(jsonPath("$['" + uuid1 + "'].roomNumber").value("101A"))
                .andExpect(jsonPath("$['" + uuid2 + "'].name").value("Adam"))
                .andExpect(jsonPath("$['" + uuid2 + "'].roomNumber").value("102B"))
                .andExpect(jsonPath("$['" + missingUuid + "']").doesNotExist());
    }

    @Test
    void shouldForbidResidentFromGettingMultipleResidents() throws Exception {
        UUID residentId = UUID.randomUUID();
        userProfileRepository.registerResident(new ResidentDto(
                new ResidentId(residentId), new Name("Jan"), new Name("Kowalski"), EXISTING_DORMITORY, new RoomNumber("101A")
        ));

        mockMvc.perform(get(API_URL + "/residents")
                        .with(authAs(residentId, Role.RESIDENT))
                        .param("ids", residentId.toString()))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "STAFF")
    void shouldGetMultipleStaffByIdsAndOmitMissingOnes() throws Exception {
        UUID uuid1 = UUID.randomUUID();
        UUID uuid2 = UUID.randomUUID();
        UUID missingUuid = UUID.randomUUID();

        userProfileRepository.registerStaff(new StaffDto(
                new StaffId(uuid1), new Name("Anna"), new Name("Nowak"), EXISTING_DORMITORY
        ));
        userProfileRepository.registerStaff(new StaffDto(
                new StaffId(uuid2), new Name("Piotr"), new Name("Wisniewski"), EXISTING_DORMITORY
        ));

        mockMvc.perform(get(API_URL + "/staff")
                        .param("ids", uuid1.toString(), uuid2.toString(), missingUuid.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$['" + uuid1 + "'].name").value("Anna"))
                .andExpect(jsonPath("$['" + uuid2 + "'].name").value("Piotr"))
                .andExpect(jsonPath("$['" + missingUuid + "']").doesNotExist());
    }

    @Test
    void shouldForbidResidentFromGettingMultipleStaff() throws Exception {
        UUID staffId = UUID.randomUUID();
        userProfileRepository.registerStaff(new StaffDto(
                new StaffId(staffId), new Name("Anna"), new Name("Nowak"), EXISTING_DORMITORY
        ));

        mockMvc.perform(get(API_URL + "/staff")
                        .with(authAs(UUID.randomUUID(), Role.RESIDENT))
                        .param("ids", staffId.toString()))
                .andExpect(status().isForbidden());
    }
}
