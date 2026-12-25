package pl.grupanet.eakademik.reservation.services;

import org.commons.DormitoryId;
import org.commons.RoomNumber;
import org.commons.SlotNumber;
import org.junit.jupiter.api.Test;
import pl.grupanet.eakademik.dormitory.DormitorySpecification;
import pl.grupanet.eakademik.reservation.ReservationId;
import pl.grupanet.eakademik.reservation.dto.ReservationStatus;
import pl.grupanet.eakademik.reservation.dto.TermSnapshot;
import pl.grupanet.eakademik.reservation.services.dto.ReservationByDateDTO;
import pl.grupanet.eakademik.reservation.services.dto.ReservationByRoomsDTO;
import pl.grupanet.eakademik.reservation.services.dto.ReservationDTO;
import pl.grupanet.eakademik.user.dto.ResidentDto;
import pl.grupanet.eakademik.user.dto.StaffDto;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static pl.grupanet.eakademik.reservation.services.ReservationTestFixtures.*;

class ReservationQueryServiceTest {

    private final ReservationAccessPolicy accessPolicy = new ReservationAccessPolicy();
    private final ReservationDtoMapper dtoMapper = new ReservationDtoMapper();

    private ReservationQueryService createQueryService(InMemoryUserProfileRepository userRepo,
                                                       InMemoryReservationRepository reservationRepo,
                                                       InMemoryDormitoryRepository dormitoryRepo) {
        return new ReservationQueryService(
                userRepo,
                reservationRepo,
                dormitoryRepo,
                new ReservationViewerResolver(userRepo),
                accessPolicy,
                dtoMapper::toDto,
                DormitorySpecification::slotsRoomSpecification
        );
    }

    @Test
    void shouldRejectNullDependenciesInConstructor() {
        InMemoryUserProfileRepository userRepo = new InMemoryUserProfileRepository();
        InMemoryReservationRepository reservationRepo = new InMemoryReservationRepository();
        InMemoryDormitoryRepository dormitoryRepo = new InMemoryDormitoryRepository();
        ReservationViewerResolver resolver = new ReservationViewerResolver(userRepo);

        assertThatThrownBy(() -> new ReservationQueryService(null, reservationRepo, dormitoryRepo, resolver, accessPolicy, dtoMapper::toDto, DormitorySpecification::slotsRoomSpecification))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ReservationQueryService(userRepo, null, dormitoryRepo, resolver, accessPolicy, dtoMapper::toDto, DormitorySpecification::slotsRoomSpecification))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ReservationQueryService(userRepo, reservationRepo, null, resolver, accessPolicy, dtoMapper::toDto, DormitorySpecification::slotsRoomSpecification))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ReservationQueryService(userRepo, reservationRepo, dormitoryRepo, null, accessPolicy, dtoMapper::toDto, DormitorySpecification::slotsRoomSpecification))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ReservationQueryService(userRepo, reservationRepo, dormitoryRepo, resolver, null, dtoMapper::toDto, DormitorySpecification::slotsRoomSpecification))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ReservationQueryService(userRepo, reservationRepo, dormitoryRepo, resolver, accessPolicy, null, DormitorySpecification::slotsRoomSpecification))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ReservationQueryService(userRepo, reservationRepo, dormitoryRepo, resolver, accessPolicy, dtoMapper::toDto, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void shouldValidateDatesBeforeCallingAnyRepository() {
        InMemoryUserProfileRepository userRepo = new InMemoryUserProfileRepository();
        InMemoryReservationRepository reservationRepo = new InMemoryReservationRepository();
        InMemoryDormitoryRepository dormitoryRepo = new InMemoryDormitoryRepository();
        ReservationQueryService service = createQueryService(userRepo, reservationRepo, dormitoryRepo);

        UUID userUuid = UUID.randomUUID();
        List<ReservationStatus> statuses = List.of(ReservationStatus.RESERVED);

        assertThatThrownBy(() -> service.findForRoom(userUuid, null, "211", statuses))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.findForDate(userUuid, null, statuses))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.findForDates(userUuid, null, statuses))
                .isInstanceOf(IllegalArgumentException.class);

        List<LocalDateTime> datesWithNull = new ArrayList<>();
        datesWithNull.add(LocalDateTime.of(2026, 11, 23, 8, 0));
        datesWithNull.add(null);
        assertThatThrownBy(() -> service.findForDates(userUuid, datesWithNull, statuses))
                .isInstanceOf(IllegalArgumentException.class);

        LocalDateTime start = LocalDateTime.of(2026, 11, 1, 0, 0);
        List<LocalDateTime> tooManyDates = IntStream.range(0, AppReservationService.MAX_DATES_PER_REQUEST + 1)
                .mapToObj(start::plusDays)
                .toList();
        assertThatThrownBy(() -> service.findForDates(userUuid, tooManyDates, statuses))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(String.valueOf(AppReservationService.MAX_DATES_PER_REQUEST));

        assertThat(userRepo.findByResidentIdCalls).isZero();
        assertThat(dormitoryRepo.getCalls).isZero();
        assertThat(reservationRepo.findAllTermsCalls).isZero();
    }

    @Test
    void shouldValidateBlankOrNullRoomBeforeCallingAnyRepository() {
        InMemoryUserProfileRepository userRepo = new InMemoryUserProfileRepository();
        InMemoryReservationRepository reservationRepo = new InMemoryReservationRepository();
        InMemoryDormitoryRepository dormitoryRepo = new InMemoryDormitoryRepository();
        ReservationQueryService service = createQueryService(userRepo, reservationRepo, dormitoryRepo);
        LocalDateTime monday = LocalDateTime.of(2026, 11, 23, 8, 0);

        assertThatThrownBy(() -> service.findForRoom(UUID.randomUUID(), monday, null, List.of(ReservationStatus.OPEN)))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> service.findForRoom(UUID.randomUUID(), monday, "   ", List.of(ReservationStatus.OPEN)))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(userRepo.findByResidentIdCalls).isZero();
        assertThat(dormitoryRepo.getCalls).isZero();
        assertThat(reservationRepo.findAllTermsCalls).isZero();
    }

    @Test
    void shouldReturnEmptyMapWithoutQueryingWhenDatesListIsEmpty() {
        InMemoryUserProfileRepository userRepo = new InMemoryUserProfileRepository();
        InMemoryReservationRepository reservationRepo = new InMemoryReservationRepository();
        InMemoryDormitoryRepository dormitoryRepo = new InMemoryDormitoryRepository();
        ReservationQueryService service = createQueryService(userRepo, reservationRepo, dormitoryRepo);

        ReservationByDateDTO result = service.findForDates(UUID.randomUUID(), List.of(), List.of(ReservationStatus.OPEN));

        assertThat(result.dates()).isEmpty();
        assertThat(userRepo.findByResidentIdCalls).isZero();
        assertThat(dormitoryRepo.getCalls).isZero();
        assertThat(reservationRepo.findAllTermsCalls).isZero();
    }

    @Test
    void shouldSkipReservationRepositoryWhenStatusesAreEmptyOrNull() {
        DormitoryId ds1 = dormitoryId("DS1");
        UUID residentUuid = UUID.randomUUID();
        InMemoryUserProfileRepository userRepo = new InMemoryUserProfileRepository()
                .addResident(resident(residentUuid, ds1));
        InMemoryReservationRepository reservationRepo = new InMemoryReservationRepository();
        InMemoryDormitoryRepository dormitoryRepo = new InMemoryDormitoryRepository()
                .add(dormitorySpec(ds1, "211"));
        ReservationQueryService service = createQueryService(userRepo, reservationRepo, dormitoryRepo);
        LocalDateTime monday = LocalDateTime.of(2026, 11, 23, 8, 0);

        ReservationByRoomsDTO emptyList = service.findForDate(residentUuid, monday, List.of());
        ReservationByRoomsDTO nullList = service.findForDate(residentUuid, monday, null);
        ReservationByRoomsDTO nullElement = service.findForDate(residentUuid, monday, Collections.singletonList(null));

        assertThat(emptyList.rooms().get("211")).isEmpty();
        assertThat(nullList.rooms().get("211")).isEmpty();
        assertThat(nullElement.rooms().get("211")).isEmpty();
        assertThat(reservationRepo.findAllTermsCalls).isZero();
        assertThat(userRepo.findByResidentIdsCalls).isZero();
        assertThat(userRepo.findByStaffIdsCalls).isZero();
    }

    @Test
    void shouldPropagateUnknownRoomWithoutCallingReservationRepository() {
        DormitoryId ds1 = dormitoryId("DS1");
        UUID residentUuid = UUID.randomUUID();
        InMemoryUserProfileRepository userRepo = new InMemoryUserProfileRepository()
                .addResident(resident(residentUuid, ds1));
        InMemoryReservationRepository reservationRepo = new InMemoryReservationRepository();
        InMemoryDormitoryRepository dormitoryRepo = new InMemoryDormitoryRepository()
                .add(dormitorySpec(ds1, "211"));
        ReservationQueryService service = createQueryService(userRepo, reservationRepo, dormitoryRepo);

        assertThatThrownBy(() -> service.findForRoom(
                residentUuid, LocalDateTime.of(2026, 11, 23, 8, 0), "999", List.of(ReservationStatus.OPEN)
        ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Unknown room name: 999");

        assertThat(reservationRepo.findAllTermsCalls).isZero();
    }

    @Test
    void shouldBatchMultiDateMultiRoomQueriesIntoSingleRepositoryAndProfileCalls() {
        DormitoryId ds1 = dormitoryId("DS1");
        StaffDto staffDto = staff(UUID.randomUUID(), ds1);
        ResidentDto r1 = resident(UUID.randomUUID(), ds1);
        ResidentDto r2 = resident(UUID.randomUUID(), ds1);

        LocalDateTime day1 = LocalDateTime.of(2026, 11, 23, 8, 0);
        LocalDateTime day2 = LocalDateTime.of(2026, 11, 24, 8, 0);
        LocalDateTime day3 = LocalDateTime.of(2026, 11, 25, 8, 0);

        InMemoryUserProfileRepository userRepo = new InMemoryUserProfileRepository()
                .addStaff(staffDto)
                .addResident(r1)
                .addResident(r2);
        InMemoryDormitoryRepository dormitoryRepo = new InMemoryDormitoryRepository()
                .add(dormitorySpec(ds1, "211", "411"));
        InMemoryReservationRepository reservationRepo = new InMemoryReservationRepository().seed(
                new TermSnapshot(new ReservationId(ds1, new RoomNumber("211"), new SlotNumber(0)), ReservationStatus.ACCEPTED, day1.toLocalDate(), r1.id(), staffDto.id()),
                new TermSnapshot(new ReservationId(ds1, new RoomNumber("411"), new SlotNumber(1)), ReservationStatus.RESERVED, day2.toLocalDate(), r2.id(), null)
        );
        ReservationQueryService service = createQueryService(userRepo, reservationRepo, dormitoryRepo);

        ReservationByDateDTO result = service.findForDates(
                staffDto.id().getIdAsUUID(),
                List.of(day1, day2, day3),
                List.of(ReservationStatus.RESERVED, ReservationStatus.ACCEPTED)
        );

        assertThat(result.dates()).containsOnlyKeys(day1.toLocalDate(), day2.toLocalDate(), day3.toLocalDate());
        assertThat(result.dates().get(day1.toLocalDate()).rooms().get("211")).hasSize(1);
        assertThat(result.dates().get(day2.toLocalDate()).rooms().get("411")).hasSize(1);
        assertThat(result.dates().get(day3.toLocalDate()).rooms().get("211")).isEmpty();

        assertThat(reservationRepo.findAllTermsCalls).isEqualTo(1);
        assertThat(reservationRepo.lastQueriedDates).containsExactly(day1.toLocalDate(), day2.toLocalDate(), day3.toLocalDate());
        assertThat(userRepo.findByResidentIdsCalls).isEqualTo(1);
        assertThat(userRepo.findByStaffIdsCalls).isEqualTo(1);
        assertThat(dormitoryRepo.getCalls).isEqualTo(1);
    }

    @Test
    void shouldAllowMaxDatesPerRequestInSingleBatch() {
        DormitoryId ds1 = dormitoryId("DS1");
        StaffDto staffDto = staff(UUID.randomUUID(), ds1);
        InMemoryUserProfileRepository userRepo = new InMemoryUserProfileRepository().addStaff(staffDto);
        InMemoryDormitoryRepository dormitoryRepo = new InMemoryDormitoryRepository().add(dormitorySpec(ds1, "211"));
        InMemoryReservationRepository reservationRepo = new InMemoryReservationRepository();
        ReservationQueryService service = createQueryService(userRepo, reservationRepo, dormitoryRepo);

        LocalDateTime start = LocalDateTime.of(2026, 11, 1, 8, 0);
        List<LocalDateTime> maxDates = IntStream.range(0, AppReservationService.MAX_DATES_PER_REQUEST)
                .mapToObj(start::plusDays)
                .toList();

        ReservationByDateDTO result = service.findForDates(
                staffDto.id().getIdAsUUID(), maxDates, List.of(ReservationStatus.RESERVED)
        );

        assertThat(result.dates()).hasSize(AppReservationService.MAX_DATES_PER_REQUEST);
        assertThat(reservationRepo.findAllTermsCalls).isEqualTo(1);
        assertThat(reservationRepo.lastQueriedDates).hasSize(AppReservationService.MAX_DATES_PER_REQUEST);
    }

    @Test
    void shouldFindForSingleRoomAndForSingleDate() {
        DormitoryId ds1 = dormitoryId("DS1");
        ResidentDto residentDto = resident(UUID.randomUUID(), ds1);
        InMemoryUserProfileRepository userRepo = new InMemoryUserProfileRepository().addResident(residentDto);
        InMemoryDormitoryRepository dormitoryRepo = new InMemoryDormitoryRepository().add(dormitorySpec(ds1, "211", "411"));
        InMemoryReservationRepository reservationRepo = new InMemoryReservationRepository();
        ReservationQueryService service = createQueryService(userRepo, reservationRepo, dormitoryRepo);

        LocalDateTime monday = LocalDateTime.of(2026, 11, 23, 8, 0);
        List<ReservationDTO> singleRoom = service.findForRoom(
                residentDto.id().getIdAsUUID(), monday, "211", List.of(ReservationStatus.OPEN)
        );
        ReservationByRoomsDTO allRooms = service.findForDate(
                residentDto.id().getIdAsUUID(), monday, List.of(ReservationStatus.OPEN)
        );

        assertThat(singleRoom).hasSize(2);
        assertThat(allRooms.rooms()).containsOnlyKeys("211", "411");
    }
}
