package pl.grupanet.eakademik.reservation.services;

import org.commons.DormitoryId;
import org.commons.RoomNumber;
import org.commons.SlotNumber;
import org.commons.time.TimeSlot;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import pl.grupanet.eakademik.dormitory.DormitorySpecification;
import pl.grupanet.eakademik.dormitory.repositories.DormitoryRepository;
import pl.grupanet.eakademik.dormitory.slots.SlotsRoomSpecification;
import pl.grupanet.eakademik.reservation.ReservationId;
import pl.grupanet.eakademik.reservation.ReservationRepository;
import pl.grupanet.eakademik.reservation.dto.ReservationStatus;
import pl.grupanet.eakademik.reservation.dto.TermSnapshot;
import pl.grupanet.eakademik.reservation.services.dto.ReservationByDateDTO;
import pl.grupanet.eakademik.reservation.services.dto.ReservationByRoomsDTO;
import pl.grupanet.eakademik.reservation.services.dto.ReservationDTO;
import pl.grupanet.eakademik.user.UserProfileRepository;
import pl.grupanet.eakademik.user.dto.ResidentDto;
import pl.grupanet.eakademik.user.dto.StaffDto;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static pl.grupanet.eakademik.reservation.services.ReservationTestFixtures.*;

class AppReservationServiceTest {

    private static class ConcreteReservationService extends AppReservationService {
        ConcreteReservationService(UserProfileRepository userProfileRepository,
                                   ReservationRepository reservationRepository,
                                   BaseReservationContext reservationContext,
                                   DormitoryRepository dormitoryRepository) {
            super(userProfileRepository, reservationRepository, reservationContext, dormitoryRepository);
        }

        ConcreteReservationService(UserProfileRepository userProfileRepository,
                                   ReservationRepository reservationRepository,
                                   DormitoryRepository dormitoryRepository) {
            super(userProfileRepository, reservationRepository, dormitoryRepository);
        }
    }

    @Test
    void shouldRejectNullArgumentsInBothConstructors() {
        InMemoryUserProfileRepository userRepo = new InMemoryUserProfileRepository();
        InMemoryReservationRepository reservationRepo = new InMemoryReservationRepository();
        InMemoryDormitoryRepository dormitoryRepo = new InMemoryDormitoryRepository();
        BaseReservationContext context = new BaseReservationContext(userRepo, dormitoryRepo);

        assertThatThrownBy(() -> new ConcreteReservationService(null, reservationRepo, context, dormitoryRepo))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ConcreteReservationService(userRepo, null, context, dormitoryRepo))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ConcreteReservationService(userRepo, reservationRepo, null, dormitoryRepo))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ConcreteReservationService(userRepo, reservationRepo, context, null))
                .isInstanceOf(NullPointerException.class);

        assertThatThrownBy(() -> new ConcreteReservationService(null, reservationRepo, dormitoryRepo))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ConcreteReservationService(userRepo, null, dormitoryRepo))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ConcreteReservationService(userRepo, reservationRepo, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void shouldDelegateAllReservationServiceOperationsThroughFacade() {
        DormitoryId ds1 = dormitoryId("DS1");
        ResidentDto residentDto = resident(UUID.randomUUID(), ds1);
        StaffDto staffDto = staff(UUID.randomUUID(), ds1);

        InMemoryUserProfileRepository userRepo = new InMemoryUserProfileRepository()
                .addResident(residentDto)
                .addStaff(staffDto);
        InMemoryDormitoryRepository dormitoryRepo = new InMemoryDormitoryRepository()
                .add(dormitorySpec(ds1, "211"));
        InMemoryReservationRepository reservationRepo = new InMemoryReservationRepository();

        AppReservationService service = new ConcreteReservationService(userRepo, reservationRepo, dormitoryRepo);
        LocalDateTime monday = LocalDateTime.of(2026, 11, 23, 8, 0);

        ReservationDTO reserved = service.reserve(residentDto.id().getIdAsUUID(), monday, "211", 0);
        ReservationDTO accepted = service.accept(residentDto.id().getIdAsUUID(), staffDto.id().getIdAsUUID(), monday, "211", 0);
        ReservationDTO cancelledByStaff = service.cancelByStaff(residentDto.id().getIdAsUUID(), staffDto.id().getIdAsUUID(), monday, "211", 0);
        ReservationDTO cancelledByOwner = service.cancelByOwner(residentDto.id().getIdAsUUID(), monday, "211", 0);

        List<ReservationDTO> forRoom = service.findReservations(residentDto.id().getIdAsUUID(), monday, "211", List.of(ReservationStatus.values()));
        ReservationByRoomsDTO forDate = service.findReservations(residentDto.id().getIdAsUUID(), monday, List.of(ReservationStatus.values()));
        ReservationByDateDTO forDates = service.findReservations(residentDto.id().getIdAsUUID(), List.of(monday), List.of(ReservationStatus.values()));

        assertThat(reserved.status()).isEqualTo(ReservationStatus.RESERVED);
        assertThat(accepted.status()).isEqualTo(ReservationStatus.ACCEPTED);
        assertThat(cancelledByStaff.status()).isEqualTo(ReservationStatus.OPEN);
        assertThat(cancelledByOwner.status()).isEqualTo(ReservationStatus.OPEN);
        assertThat(forRoom).hasSize(2);
        assertThat(forDate.rooms()).containsOnlyKeys("211");
        assertThat(forDates.dates()).containsOnlyKeys(monday.toLocalDate());
    }

    @Test
    void shouldHonorOverriddenSlotsRoomSpecificationHookInQueriesAndDefaultContext() {
        DormitoryId ds1 = dormitoryId("DS1");
        ResidentDto residentDto = resident(UUID.randomUUID(), ds1);
        SlotsRoomSpecification cinemaSpec = slotsRoomSpec("CINEMA-1");

        InMemoryUserProfileRepository userRepo = new InMemoryUserProfileRepository().addResident(residentDto);
        InMemoryDormitoryRepository dormitoryRepo = new InMemoryDormitoryRepository()
                .add(dormitorySpec(ds1, "211"));
        InMemoryReservationRepository reservationRepo = new InMemoryReservationRepository();

        AppReservationService cinemaService = new ConcreteReservationService(userRepo, reservationRepo, dormitoryRepo) {
            @Override
            protected SlotsRoomSpecification getSlotsRoomSpecification(DormitorySpecification specification) {
                return cinemaSpec;
            }
        };

        LocalDateTime monday = LocalDateTime.of(2026, 11, 23, 8, 0);
        ReservationDTO reserved = cinemaService.reserve(residentDto.id().getIdAsUUID(), monday, "CINEMA-1", 0);
        ReservationByRoomsDTO byRooms = cinemaService.findReservations(residentDto.id().getIdAsUUID(), monday, List.of(ReservationStatus.values()));

        assertThat(reserved.reservedRoomNumber()).isEqualTo("CINEMA-1");
        assertThat(byRooms.rooms()).containsOnlyKeys("CINEMA-1");
    }

    @Test
    void shouldHonorOverriddenContextValidationAndDtoHooks() {
        DormitoryId ds1 = dormitoryId("DS1");
        ResidentDto residentDto = resident(UUID.randomUUID(), ds1);
        StaffDto staffDto = staff(UUID.randomUUID(), ds1);
        InMemoryUserProfileRepository userRepo = new InMemoryUserProfileRepository()
                .addResident(residentDto)
                .addStaff(staffDto);
        InMemoryDormitoryRepository dormitoryRepo = new InMemoryDormitoryRepository()
                .add(dormitorySpec(ds1, "211"));
        InMemoryReservationRepository reservationRepo = new InMemoryReservationRepository();

        AtomicBoolean customPrepareCalled = new AtomicBoolean();
        AtomicBoolean customValidateCalled = new AtomicBoolean();
        AtomicBoolean customToDtoCalled = new AtomicBoolean();

        AppReservationService customService = new ConcreteReservationService(userRepo, reservationRepo, dormitoryRepo) {
            @Override
            protected ReservationContextSnapshot prepareContext(UUID residentUUID, LocalDateTime reservationDate,
                                                                String roomToReserveId, int slotNumberId) {
                customPrepareCalled.set(true);
                return new BaseReservationContextDto(
                        residentDto,
                        new ReservationId(ds1, new RoomNumber(roomToReserveId), new SlotNumber(slotNumberId)),
                        new TimeSlot(LocalTime.of(8, 0), LocalTime.of(10, 0))
                );
            }

            @Override
            protected void validateStaffDormitoryAccess(StaffDto staff, DormitoryId reservationDormitoryId) {
                customValidateCalled.set(true);
                throw new AccessDeniedException("Custom denial");
            }

            @Override
            protected ReservationDTO toDto(TermSnapshot termSnapshot, TimeSlot timeSlot,
                                           List<ResidentDto> residentDtos, StaffDto approvedBy) {
                customToDtoCalled.set(true);
                return super.toDto(termSnapshot, timeSlot, residentDtos, approvedBy);
            }
        };

        LocalDateTime monday = LocalDateTime.of(2026, 11, 23, 8, 0);
        customService.reserve(residentDto.id().getIdAsUUID(), monday, "211", 0);
        assertThat(customPrepareCalled).isTrue();
        assertThat(customToDtoCalled).isTrue();

        assertThatThrownBy(() -> customService.accept(
                residentDto.id().getIdAsUUID(), staffDto.id().getIdAsUUID(), monday, "211", 0
        ))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("Custom denial");
        assertThat(customValidateCalled).isTrue();
    }
}
