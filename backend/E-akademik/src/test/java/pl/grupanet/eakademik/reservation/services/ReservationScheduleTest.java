package pl.grupanet.eakademik.reservation.services;

import org.commons.DormitoryId;
import org.commons.RoomNumber;
import org.commons.SlotNumber;
import org.commons.time.TimeSlot;
import org.junit.jupiter.api.Test;
import pl.grupanet.eakademik.dormitory.slots.SlotsRoomSpecification;
import pl.grupanet.eakademik.reservation.ReservationId;
import pl.grupanet.eakademik.reservation.dto.ReservationStatus;
import pl.grupanet.eakademik.reservation.dto.TermSnapshot;
import pl.grupanet.eakademik.reservation.services.dto.ReservationDTO;
import pl.grupanet.eakademik.user.dto.ResidentDto;
import pl.grupanet.eakademik.user.dto.StaffDto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static pl.grupanet.eakademik.reservation.services.ReservationTestFixtures.*;

class ReservationScheduleTest {

    private final ReservationAccessPolicy accessPolicy = new ReservationAccessPolicy();
    private final ReservationDtoMapper dtoMapper = new ReservationDtoMapper();

    @Test
    void shouldPlanSlotsAcrossDatesAndRoomsAndDeduplicateRooms() {
        DormitoryId ds1 = dormitoryId("DS1");
        LocalDateTime day1 = LocalDateTime.of(2026, 11, 23, 8, 0);
        LocalDateTime day2 = LocalDateTime.of(2026, 11, 24, 8, 0);
        Map<LocalDate, LocalDateTime> uniqueDates = new LinkedHashMap<>();
        uniqueDates.put(day1.toLocalDate(), day1);
        uniqueDates.put(day2.toLocalDate(), day2);

        RoomNumber room211 = new RoomNumber("211");
        RoomNumber room411 = new RoomNumber("411");
        SlotsRoomSpecification spec = slotsRoomSpec("211", "411");

        ReservationSchedule schedule = new ReservationSchedule(
                ds1, uniqueDates, List.of(room211, room211, room411), spec, Set.of(ReservationStatus.OPEN)
        );

        assertThat(schedule.hasSlotsToFetch()).isTrue();
        assertThat(schedule.dates()).containsExactly(day1.toLocalDate(), day2.toLocalDate());
        assertThat(schedule.slotNumbers()).containsExactly(new SlotNumber(0), new SlotNumber(1));
        assertThat(schedule.requiredPersistedStatuses())
                .containsExactly(ReservationStatus.RESERVED, ReservationStatus.ACCEPTED);
    }

    @Test
    void shouldRequestOnlyAcceptedFromDbWhenOnlyAcceptedStatusIsRequested() {
        DormitoryId ds1 = dormitoryId("DS1");
        LocalDateTime monday = LocalDateTime.of(2026, 11, 23, 8, 0);
        ReservationSchedule schedule = new ReservationSchedule(
                ds1,
                Map.of(monday.toLocalDate(), monday),
                List.of(new RoomNumber("211")),
                slotsRoomSpec("211"),
                Set.of(ReservationStatus.ACCEPTED)
        );

        assertThat(schedule.requiredPersistedStatuses()).containsExactly(ReservationStatus.ACCEPTED);
    }

    @Test
    void shouldReportNoSlotsToFetchWhenSelectedDateHasNoSlots() {
        DormitoryId ds1 = dormitoryId("DS1");
        LocalDateTime sunday = LocalDateTime.of(2026, 11, 22, 8, 0);
        ReservationSchedule schedule = new ReservationSchedule(
                ds1,
                Map.of(sunday.toLocalDate(), sunday),
                List.of(new RoomNumber("211")),
                slotsRoomSpecWithNoSundaySlots("211"),
                Set.of(ReservationStatus.OPEN)
        );

        assertThat(schedule.hasSlotsToFetch()).isFalse();
        assertThat(schedule.slotNumbers()).isEmpty();
    }

    @Test
    void shouldResolveOpenAndReservedSlotsWithVisibilityFilteringWithoutMutatingSchedule() {
        DormitoryId ds1 = dormitoryId("DS1");
        LocalDateTime monday = LocalDateTime.of(2026, 11, 23, 8, 0);
        LocalDate date = monday.toLocalDate();
        RoomNumber room211 = new RoomNumber("211");
        SlotNumber slot0 = new SlotNumber(0);
        ReservationId slot0Id = new ReservationId(ds1, room211, slot0);

        ResidentDto r1 = resident(UUID.randomUUID(), ds1);
        ResidentDto r2 = resident(UUID.randomUUID(), ds1);
        StaffDto staffDto = staff(UUID.randomUUID(), ds1);

        TermSnapshot snap1 = new TermSnapshot(slot0Id, ReservationStatus.RESERVED, date, r1.id(), null);
        TermSnapshot snap2 = new TermSnapshot(slot0Id, ReservationStatus.RESERVED, date, r2.id(), null);

        ReservationSchedule sharedSchedule = new ReservationSchedule(
                ds1, Map.of(date, monday), List.of(room211), slotsRoomSpec("211"), Set.of(ReservationStatus.values())
        );

        ReservationSchedule.Resolved staffResolved = sharedSchedule.resolve(
                List.of(snap1, snap2), new ReservationViewer(staffDto.id().getIdAsUUID(), ds1, true), accessPolicy
        );
        ReservationSchedule.Resolved residentResolved = sharedSchedule.resolve(
                List.of(snap1, snap2), new ReservationViewer(r1.id().getIdAsUUID(), ds1, false), accessPolicy
        );

        assertThat(staffResolved.requiredResidentIds()).containsExactly(r1.id(), r2.id());
        assertThat(staffResolved.requiredStaffIds()).isEmpty();
        assertThat(residentResolved.requiredResidentIds()).containsExactly(r1.id());

        List<ReservationDTO> staffDtos = staffResolved
                .toResult(Map.of(r1.id(), r1, r2.id(), r2), Map.of(), dtoMapper::toDto)
                .toRoomReservations(date, room211);
        assertThat(staffDtos).hasSize(2);
        assertThat(staffDtos.get(0).status()).isEqualTo(ReservationStatus.RESERVED);
        assertThat(staffDtos.get(0).timeSlot()).isEqualTo(new TimeSlot(LocalTime.of(8, 0), LocalTime.of(10, 0)));
        assertThat(staffDtos.get(0).reservedBy()).containsExactly(r1.toCommonDto(), r2.toCommonDto());
        assertThat(staffDtos.get(1).status()).isEqualTo(ReservationStatus.OPEN);
        assertThat(staffDtos.get(1).reservedBy()).isEmpty();

        List<ReservationDTO> residentDtos = residentResolved
                .toResult(Map.of(r1.id(), r1), Map.of(), dtoMapper::toDto)
                .toRoomReservations(date, room211);
        assertThat(residentDtos.get(0).reservedBy()).containsExactly(r1.toCommonDto());

        ReservationSchedule openOnlySchedule = new ReservationSchedule(
                ds1, Map.of(date, monday), List.of(room211), slotsRoomSpec("211"), Set.of(ReservationStatus.OPEN)
        );
        List<ReservationDTO> openOnlyDtos = openOnlySchedule
                .resolve(List.of(snap1, snap2), new ReservationViewer(staffDto.id().getIdAsUUID(), ds1, true), accessPolicy)
                .toResult(Map.of(), Map.of(), dtoMapper::toDto)
                .toRoomReservations(date, room211);
        assertThat(openOnlyDtos).hasSize(1);
        assertThat(openOnlyDtos.getFirst().slotNumber()).isEqualTo(1);
        assertThat(openOnlyDtos.getFirst().status()).isEqualTo(ReservationStatus.OPEN);
    }

    @Test
    void shouldPreferAcceptedOverLeftoverReservedSnapshots() {
        DormitoryId ds1 = dormitoryId("DS1");
        LocalDateTime monday = LocalDateTime.of(2026, 11, 23, 8, 0);
        LocalDate date = monday.toLocalDate();
        RoomNumber room211 = new RoomNumber("211");
        ReservationId slot0Id = new ReservationId(ds1, room211, new SlotNumber(0));

        ResidentDto acceptedResident = resident(UUID.randomUUID(), ds1);
        ResidentDto rejectedResident = resident(UUID.randomUUID(), ds1);
        StaffDto staffDto = staff(UUID.randomUUID(), ds1);

        TermSnapshot leftoverReserved = new TermSnapshot(slot0Id, ReservationStatus.RESERVED, date, rejectedResident.id(), null);
        TermSnapshot accepted = new TermSnapshot(slot0Id, ReservationStatus.ACCEPTED, date, acceptedResident.id(), staffDto.id());

        ReservationSchedule schedule = new ReservationSchedule(
                ds1, Map.of(date, monday), List.of(room211), slotsRoomSpec("211"), Set.of(ReservationStatus.ACCEPTED, ReservationStatus.RESERVED)
        );
        ReservationSchedule.Resolved staffResolved = schedule.resolve(
                List.of(leftoverReserved, accepted), new ReservationViewer(staffDto.id().getIdAsUUID(), ds1, true), accessPolicy
        );

        assertThat(staffResolved.requiredResidentIds()).containsExactly(acceptedResident.id());
        assertThat(staffResolved.requiredStaffIds()).containsExactly(staffDto.id());

        List<ReservationDTO> staffDtos = staffResolved
                .toResult(Map.of(acceptedResident.id(), acceptedResident), Map.of(staffDto.id(), staffDto), dtoMapper::toDto)
                .toRoomReservations(date, room211);
        assertThat(staffDtos).hasSize(1);
        assertThat(staffDtos.getFirst().status()).isEqualTo(ReservationStatus.ACCEPTED);
        assertThat(staffDtos.getFirst().reservedBy()).containsExactly(acceptedResident.toCommonDto());
        assertThat(staffDtos.getFirst().approvedBy()).isEqualTo(staffDto.toCommonDto());

        ReservationSchedule.Resolved rejectedResolved = schedule.resolve(
                List.of(leftoverReserved, accepted), new ReservationViewer(rejectedResident.id().getIdAsUUID(), ds1, false), accessPolicy
        );
        assertThat(rejectedResolved.requiredResidentIds()).isEmpty();
        assertThat(rejectedResolved.requiredStaffIds()).isEmpty();

        List<ReservationDTO> rejectedDtos = rejectedResolved
                .toResult(Map.of(), Map.of(), dtoMapper::toDto)
                .toRoomReservations(date, room211);
        assertThat(rejectedDtos).hasSize(1);
        assertThat(rejectedDtos.getFirst().status()).isEqualTo(ReservationStatus.ACCEPTED);
        assertThat(rejectedDtos.getFirst().reservedBy()).isEmpty();
        assertThat(rejectedDtos.getFirst().approvedBy()).isNull();
    }

    @Test
    void shouldReturnFullAcceptedSlotForOwner() {
        DormitoryId ds1 = dormitoryId("DS1");
        LocalDateTime monday = LocalDateTime.of(2026, 11, 23, 8, 0);
        LocalDate date = monday.toLocalDate();
        RoomNumber room211 = new RoomNumber("211");
        ReservationId slot0Id = new ReservationId(ds1, room211, new SlotNumber(0));

        ResidentDto owner = resident(UUID.randomUUID(), ds1);
        StaffDto staffDto = staff(UUID.randomUUID(), ds1);
        TermSnapshot accepted = new TermSnapshot(slot0Id, ReservationStatus.ACCEPTED, date, owner.id(), staffDto.id());

        ReservationSchedule schedule = new ReservationSchedule(
                ds1, Map.of(date, monday), List.of(room211), slotsRoomSpec("211"), Set.of(ReservationStatus.ACCEPTED)
        );
        ReservationSchedule.Resolved resolved = schedule.resolve(
                List.of(accepted), new ReservationViewer(owner.id().getIdAsUUID(), ds1, false), accessPolicy
        );

        assertThat(resolved.requiredResidentIds()).containsExactly(owner.id());
        assertThat(resolved.requiredStaffIds()).containsExactly(staffDto.id());
        List<ReservationDTO> dtos = resolved
                .toResult(Map.of(owner.id(), owner), Map.of(staffDto.id(), staffDto), dtoMapper::toDto)
                .toRoomReservations(date, room211);
        assertThat(dtos).hasSize(1);
        assertThat(dtos.getFirst().status()).isEqualTo(ReservationStatus.ACCEPTED);
        assertThat(dtos.getFirst().reservedBy()).containsExactly(owner.toCommonDto());
        assertThat(dtos.getFirst().approvedBy()).isEqualTo(staffDto.toCommonDto());
    }

    @Test
    void shouldReturnFullAcceptedSlotForStaff() {
        DormitoryId ds1 = dormitoryId("DS1");
        LocalDateTime monday = LocalDateTime.of(2026, 11, 23, 8, 0);
        LocalDate date = monday.toLocalDate();
        RoomNumber room211 = new RoomNumber("211");
        ReservationId slot0Id = new ReservationId(ds1, room211, new SlotNumber(0));

        ResidentDto owner = resident(UUID.randomUUID(), ds1);
        StaffDto staffDto = staff(UUID.randomUUID(), ds1);
        TermSnapshot accepted = new TermSnapshot(slot0Id, ReservationStatus.ACCEPTED, date, owner.id(), staffDto.id());

        ReservationSchedule schedule = new ReservationSchedule(
                ds1, Map.of(date, monday), List.of(room211), slotsRoomSpec("211"), Set.of(ReservationStatus.ACCEPTED)
        );
        ReservationSchedule.Resolved resolved = schedule.resolve(
                List.of(accepted), new ReservationViewer(staffDto.id().getIdAsUUID(), ds1, true), accessPolicy
        );

        assertThat(resolved.requiredResidentIds()).containsExactly(owner.id());
        assertThat(resolved.requiredStaffIds()).containsExactly(staffDto.id());
        List<ReservationDTO> dtos = resolved
                .toResult(Map.of(owner.id(), owner), Map.of(staffDto.id(), staffDto), dtoMapper::toDto)
                .toRoomReservations(date, room211);
        assertThat(dtos).hasSize(1);
        assertThat(dtos.getFirst().status()).isEqualTo(ReservationStatus.ACCEPTED);
        assertThat(dtos.getFirst().reservedBy()).containsExactly(owner.toCommonDto());
        assertThat(dtos.getFirst().approvedBy()).isEqualTo(staffDto.toCommonDto());
    }

    @Test
    void shouldReturnAnonymizedAcceptedSlotForOtherResident() {
        DormitoryId ds1 = dormitoryId("DS1");
        LocalDateTime monday = LocalDateTime.of(2026, 11, 23, 8, 0);
        LocalDate date = monday.toLocalDate();
        RoomNumber room211 = new RoomNumber("211");
        ReservationId slot0Id = new ReservationId(ds1, room211, new SlotNumber(0));

        ResidentDto owner = resident(UUID.randomUUID(), ds1);
        ResidentDto otherResident = resident(UUID.randomUUID(), ds1);
        StaffDto staffDto = staff(UUID.randomUUID(), ds1);
        TermSnapshot accepted = new TermSnapshot(slot0Id, ReservationStatus.ACCEPTED, date, owner.id(), staffDto.id());

        ReservationSchedule schedule = new ReservationSchedule(
                ds1, Map.of(date, monday), List.of(room211), slotsRoomSpec("211"), Set.of(ReservationStatus.ACCEPTED)
        );
        ReservationSchedule.Resolved resolved = schedule.resolve(
                List.of(accepted), new ReservationViewer(otherResident.id().getIdAsUUID(), ds1, false), accessPolicy
        );

        assertThat(resolved.requiredResidentIds()).isEmpty();
        assertThat(resolved.requiredStaffIds()).isEmpty();
        List<ReservationDTO> dtos = resolved
                .toResult(Map.of(), Map.of(), dtoMapper::toDto)
                .toRoomReservations(date, room211);
        assertThat(dtos).hasSize(1);
        assertThat(dtos.getFirst().status()).isEqualTo(ReservationStatus.ACCEPTED);
        assertThat(dtos.getFirst().reservedBy()).isEmpty();
        assertThat(dtos.getFirst().approvedBy()).isNull();
    }

    @Test
    void shouldRejectInvalidPlanArgumentsAndMismatchedDateEntries() {
        DormitoryId ds1 = dormitoryId("DS1");
        LocalDateTime monday = LocalDateTime.of(2026, 11, 23, 8, 0);
        RoomNumber room211 = new RoomNumber("211");
        SlotsRoomSpecification spec = slotsRoomSpec("211");

        assertThatThrownBy(() -> new ReservationSchedule(ds1, Map.of(), List.of(room211), spec, Set.of(ReservationStatus.OPEN)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("empty");

        assertThatThrownBy(() -> new ReservationSchedule(ds1, Map.of(monday.toLocalDate(), monday), List.of(room211), spec, Set.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("empty");

        assertThatThrownBy(() -> new ReservationSchedule(ds1, Map.of(monday.toLocalDate(), monday), Collections.singletonList(null), spec, Set.of(ReservationStatus.OPEN)))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> new ReservationSchedule(ds1, Map.of(monday.toLocalDate(), monday), List.of(room211), spec, Collections.singleton(null)))
                .isInstanceOf(IllegalArgumentException.class);

        Map<LocalDate, LocalDateTime> mismatchedDates = Map.of(monday.toLocalDate(), monday.plusDays(1));
        assertThatThrownBy(() -> new ReservationSchedule(ds1, mismatchedDates, List.of(room211), spec, Set.of(ReservationStatus.OPEN)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("does not match");

        Map<LocalDate, LocalDateTime> tooManyDates = new LinkedHashMap<>();
        for (int i = 0; i <= AppReservationService.MAX_DATES_PER_REQUEST; i++) {
            LocalDateTime dt = monday.plusDays(i);
            tooManyDates.put(dt.toLocalDate(), dt);
        }
        assertThatThrownBy(() -> new ReservationSchedule(ds1, tooManyDates, List.of(room211), spec, Set.of(ReservationStatus.OPEN)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(String.valueOf(AppReservationService.MAX_DATES_PER_REQUEST));
    }

    @Test
    void shouldEnforceDormitoryBoundaryInResolve() {
        DormitoryId ds1 = dormitoryId("DS1");
        DormitoryId ds2 = dormitoryId("DS2");
        LocalDateTime monday = LocalDateTime.of(2026, 11, 23, 8, 0);
        LocalDate date = monday.toLocalDate();
        RoomNumber room211 = new RoomNumber("211");

        ReservationSchedule schedule = new ReservationSchedule(
                ds1, Map.of(date, monday), List.of(room211), slotsRoomSpec("211"), Set.of(ReservationStatus.OPEN)
        );

        ReservationViewer wrongDormViewer = new ReservationViewer(UUID.randomUUID(), ds2, true);
        assertThatThrownBy(() -> schedule.resolve(List.of(), wrongDormViewer, accessPolicy))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("dormitory");

        TermSnapshot wrongDormSnapshot = new TermSnapshot(
                new ReservationId(ds2, room211, new SlotNumber(0)),
                ReservationStatus.RESERVED,
                date,
                resident(UUID.randomUUID(), ds2).id(),
                null
        );
        ReservationViewer validViewer = new ReservationViewer(UUID.randomUUID(), ds1, true);
        assertThatThrownBy(() -> schedule.resolve(List.of(wrongDormSnapshot), validViewer, accessPolicy))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("dormitory");

        assertThatThrownBy(() -> schedule.resolve(Collections.singletonList(null), validViewer, accessPolicy))
                .isInstanceOf(IllegalArgumentException.class);

        TermSnapshot openSnapshot = TermSnapshot.createOpenTerm(
                new ReservationId(ds1, room211, new SlotNumber(0)), date
        );
        assertThatThrownBy(() -> schedule.resolve(List.of(openSnapshot), validViewer, accessPolicy))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("OPEN");
    }
}
