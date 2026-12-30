package pl.grupanet.eakademik.reservation.services;

import org.commons.DormitoryId;
import org.commons.RoomNumber;
import org.commons.SlotNumber;
import org.commons.time.TimeSlot;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import pl.grupanet.eakademik.reservation.ReservationId;
import pl.grupanet.eakademik.reservation.dto.ReservationStatus;
import pl.grupanet.eakademik.reservation.services.dto.BaseReservationContextDto;
import pl.grupanet.eakademik.reservation.services.dto.ReservationDTO;
import pl.grupanet.eakademik.user.dto.ResidentDto;
import pl.grupanet.eakademik.user.dto.StaffDto;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static pl.grupanet.eakademik.reservation.services.ReservationTestFixtures.*;

class ReservationCommandServiceTest {

    private final ReservationDtoMapper dtoMapper = new ReservationDtoMapper();

    @Test
    void shouldRejectNullDependenciesInConstructor() {
        InMemoryUserProfileRepository userRepo = new InMemoryUserProfileRepository();
        InMemoryReservationRepository reservationRepo = new InMemoryReservationRepository();
        ReservationCommandService.ContextPreparer preparer = (u, d, r, s) -> null;

        assertThatThrownBy(() -> new ReservationCommandService(null, reservationRepo, preparer, (s, d) -> {}, dtoMapper::toDto))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ReservationCommandService(userRepo, null, preparer, (s, d) -> {}, dtoMapper::toDto))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ReservationCommandService(userRepo, reservationRepo, null, (s, d) -> {}, dtoMapper::toDto))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ReservationCommandService(userRepo, reservationRepo, preparer, null, dtoMapper::toDto))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ReservationCommandService(userRepo, reservationRepo, preparer, (s, d) -> {}, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void shouldReserveAndCancelByOwnerWithoutQueryingStaffProfiles() {
        DormitoryId ds1 = dormitoryId("DS1");
        ResidentDto residentDto = resident(UUID.randomUUID(), ds1);
        ReservationId reservationId = new ReservationId(ds1, new RoomNumber("211"), new SlotNumber(0));
        TimeSlot timeSlot = new TimeSlot(LocalTime.of(8, 0), LocalTime.of(10, 0));
        LocalDateTime dateTime = LocalDateTime.of(2026, 11, 23, 8, 0);

        InMemoryUserProfileRepository userRepo = new InMemoryUserProfileRepository();
        InMemoryReservationRepository reservationRepo = new InMemoryReservationRepository();
        AtomicInteger prepareCalls = new AtomicInteger();

        ReservationCommandService service = new ReservationCommandService(
                userRepo,
                reservationRepo,
                (u, d, r, s) -> {
                    prepareCalls.incrementAndGet();
                    return new BaseReservationContextDto(residentDto, reservationId, timeSlot);
                },
                (staffDto, dormId) -> {},
                dtoMapper::toDto
        );

        ReservationDTO reserved = service.reserve(residentDto.id().getIdAsUUID(), dateTime, "211", 0);
        ReservationDTO cancelled = service.cancelByOwner(residentDto.id().getIdAsUUID(), dateTime, "211", 0);

        assertThat(reserved.status()).isEqualTo(ReservationStatus.RESERVED);
        assertThat(reserved.approvedBy()).isNull();
        assertThat(reserved.reservedBy()).containsExactly(residentDto.toCommonDto());

        assertThat(cancelled.status()).isEqualTo(ReservationStatus.OPEN);
        assertThat(cancelled.approvedBy()).isNull();

        assertThat(prepareCalls.get()).isEqualTo(2);
        assertThat(reservationRepo.reserveCalls).isEqualTo(1);
        assertThat(reservationRepo.cancelByOwnerCalls).isEqualTo(1);
        assertThat(userRepo.findByStaffIdCalls).isZero();
    }

    @Test
    void shouldLoadStaffValidateDormitoryAndExecuteStaffMutations() {
        DormitoryId ds1 = dormitoryId("DS1");
        ResidentDto residentDto = resident(UUID.randomUUID(), ds1);
        StaffDto staffDto = staff(UUID.randomUUID(), ds1);
        ReservationId reservationId = new ReservationId(ds1, new RoomNumber("211"), new SlotNumber(1));
        TimeSlot timeSlot = new TimeSlot(LocalTime.of(10, 0), LocalTime.of(12, 0));
        LocalDateTime dateTime = LocalDateTime.of(2026, 11, 23, 10, 0);

        InMemoryUserProfileRepository userRepo = new InMemoryUserProfileRepository().addStaff(staffDto);
        InMemoryReservationRepository reservationRepo = new InMemoryReservationRepository();
        AtomicInteger validatorCalls = new AtomicInteger();

        ReservationCommandService service = new ReservationCommandService(
                userRepo,
                reservationRepo,
                (u, d, r, s) -> new BaseReservationContextDto(residentDto, reservationId, timeSlot),
                (loadedStaff, dormId) -> {
                    assertThat(loadedStaff).isEqualTo(staffDto);
                    assertThat(dormId).isEqualTo(ds1);
                    validatorCalls.incrementAndGet();
                },
                dtoMapper::toDto
        );

        ReservationDTO accepted = service.accept(residentDto.id().getIdAsUUID(), staffDto.id().getIdAsUUID(), dateTime, "211", 1);
        ReservationDTO cancelled = service.cancelByStaff(residentDto.id().getIdAsUUID(), staffDto.id().getIdAsUUID(), dateTime, "211", 1);

        assertThat(accepted.status()).isEqualTo(ReservationStatus.ACCEPTED);
        assertThat(accepted.approvedBy()).isEqualTo(staffDto.toCommonDto());
        assertThat(cancelled.status()).isEqualTo(ReservationStatus.OPEN);
        assertThat(cancelled.approvedBy()).isEqualTo(staffDto.toCommonDto());

        assertThat(validatorCalls.get()).isEqualTo(2);
        assertThat(reservationRepo.acceptCalls).isEqualTo(1);
        assertThat(reservationRepo.cancelByStaffCalls).isEqualTo(1);
    }

    @Test
    void shouldNotCallRepositoryWhenStaffValidatorDeniesAccess() {
        DormitoryId ds1 = dormitoryId("DS1");
        ResidentDto residentDto = resident(UUID.randomUUID(), ds1);
        StaffDto otherStaff = staff(UUID.randomUUID(), dormitoryId("DS2"));
        ReservationId reservationId = new ReservationId(ds1, new RoomNumber("211"), new SlotNumber(0));
        TimeSlot timeSlot = new TimeSlot(LocalTime.of(8, 0), LocalTime.of(10, 0));
        LocalDateTime dateTime = LocalDateTime.of(2026, 11, 23, 8, 0);

        InMemoryUserProfileRepository userRepo = new InMemoryUserProfileRepository().addStaff(otherStaff);
        InMemoryReservationRepository reservationRepo = new InMemoryReservationRepository();

        ReservationCommandService service = new ReservationCommandService(
                userRepo,
                reservationRepo,
                (u, d, r, s) -> new BaseReservationContextDto(residentDto, reservationId, timeSlot),
                (loadedStaff, dormId) -> {
                    throw new AccessDeniedException("Denied");
                },
                dtoMapper::toDto
        );

        assertThatThrownBy(() -> service.accept(residentDto.id().getIdAsUUID(), otherStaff.id().getIdAsUUID(), dateTime, "211", 0))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> service.cancelByStaff(residentDto.id().getIdAsUUID(), otherStaff.id().getIdAsUUID(), dateTime, "211", 0))
                .isInstanceOf(AccessDeniedException.class);

        assertThat(reservationRepo.acceptCalls).isZero();
        assertThat(reservationRepo.cancelByStaffCalls).isZero();
    }

    @Test
    void shouldRejectNullReservationDateBeforeCallingContextOrRepositories() {
        InMemoryUserProfileRepository userRepo = new InMemoryUserProfileRepository();
        InMemoryReservationRepository reservationRepo = new InMemoryReservationRepository();
        AtomicInteger prepareCalls = new AtomicInteger();

        ReservationCommandService service = new ReservationCommandService(
                userRepo,
                reservationRepo,
                (u, d, r, s) -> {
                    prepareCalls.incrementAndGet();
                    return null;
                },
                (loadedStaff, dormId) -> {},
                dtoMapper::toDto
        );

        UUID residentUuid = UUID.randomUUID();
        UUID staffUuid = UUID.randomUUID();

        assertThatThrownBy(() -> service.reserve(residentUuid, null, "211", 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.accept(residentUuid, staffUuid, null, "211", 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.cancelByStaff(residentUuid, staffUuid, null, "211", 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.cancelByOwner(residentUuid, null, "211", 0))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(prepareCalls.get()).isZero();
        assertThat(userRepo.findByStaffIdCalls).isZero();
        assertThat(reservationRepo.reserveCalls).isZero();
        assertThat(reservationRepo.acceptCalls).isZero();
        assertThat(reservationRepo.cancelByStaffCalls).isZero();
        assertThat(reservationRepo.cancelByOwnerCalls).isZero();
    }
}
