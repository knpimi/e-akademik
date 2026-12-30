package pl.grupanet.eakademik.reservation.services;

import lombok.NonNull;
import org.commons.DormitoryId;
import org.commons.Name;
import org.commons.RoomNumber;
import org.commons.SlotNumber;
import org.commons.time.TimeSlot;
import org.commons.users.ResidentId;
import org.commons.users.StaffId;
import pl.grupanet.eakademik.dormitory.DormitorySpecification;
import pl.grupanet.eakademik.dormitory.repositories.DormitoryRepository;
import pl.grupanet.eakademik.dormitory.slots.ChooseSlotsCalculator;
import pl.grupanet.eakademik.dormitory.slots.SlotsCalculator;
import pl.grupanet.eakademik.dormitory.slots.SlotsRoomSpecification;
import pl.grupanet.eakademik.dormitory.spec.pk.UniversityNames;
import pl.grupanet.eakademik.reservation.ReservationId;
import pl.grupanet.eakademik.reservation.ReservationRepository;
import pl.grupanet.eakademik.reservation.dto.ReservationStatus;
import pl.grupanet.eakademik.reservation.dto.TermSnapshot;
import pl.grupanet.eakademik.user.UserProfileNotFoundException;
import pl.grupanet.eakademik.user.UserProfileRepository;
import pl.grupanet.eakademik.user.dto.ResidentDto;
import pl.grupanet.eakademik.user.dto.StaffDto;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;

final class ReservationTestFixtures {

    private ReservationTestFixtures() {
    }

    static DormitoryId dormitoryId(String name) {
        return new DormitoryId(UniversityNames.POLITECHNIKA_KRAKOWSKA, new Name(name));
    }

    static ResidentDto resident(UUID uuid, DormitoryId dormitoryId) {
        return new ResidentDto(
                new ResidentId(uuid),
                new Name("Jan"),
                new Name("Kowalski"),
                dormitoryId,
                new RoomNumber("101A")
        );
    }

    static StaffDto staff(UUID uuid, DormitoryId dormitoryId) {
        return new StaffDto(
                new StaffId(uuid),
                new Name("Anna"),
                new Name("Nowak"),
                dormitoryId
        );
    }

    static SlotsCalculator twoSlotCalculator() {
        return new SlotsCalculator(
                new TimeSlot(LocalTime.of(8, 0), LocalTime.of(12, 0)),
                Duration.ofHours(2),
                Duration.ZERO
        );
    }

    static SlotsRoomSpecification slotsRoomSpec(String... roomNames) {
        ChooseSlotsCalculator chooseCalculator = new ChooseSlotsCalculator.Builder(twoSlotCalculator()).build();
        SlotsRoomSpecification.Builder builder = new SlotsRoomSpecification.Builder();
        for (String roomName : roomNames) {
            builder.add(roomName, chooseCalculator);
        }
        return builder.build();
    }

    static SlotsRoomSpecification slotsRoomSpecWithNoSundaySlots(String roomName) {
        ChooseSlotsCalculator chooseCalculator = new ChooseSlotsCalculator.Builder(new SlotsCalculator())
                .add(DayOfWeek.MONDAY, twoSlotCalculator())
                .add(DayOfWeek.TUESDAY, twoSlotCalculator())
                .add(DayOfWeek.WEDNESDAY, twoSlotCalculator())
                .add(DayOfWeek.THURSDAY, twoSlotCalculator())
                .add(DayOfWeek.FRIDAY, twoSlotCalculator())
                .add(DayOfWeek.SATURDAY, twoSlotCalculator())
                .build();
        return new SlotsRoomSpecification.Builder()
                .add(roomName, chooseCalculator)
                .build();
    }

    static DormitorySpecification dormitorySpec(DormitoryId dormitoryId, String... roomNames) {
        return new DormitorySpecification(dormitoryId, slotsRoomSpec(roomNames));
    }

    static class InMemoryUserProfileRepository implements UserProfileRepository {
        private final Map<ResidentId, ResidentDto> residents = new LinkedHashMap<>();
        private final Map<StaffId, StaffDto> staffMembers = new LinkedHashMap<>();

        int findByResidentIdCalls;
        int findByResidentIdsCalls;
        int findByStaffIdCalls;
        int findByStaffIdsCalls;

        InMemoryUserProfileRepository addResident(ResidentDto residentDto) {
            residents.put(residentDto.id(), residentDto);
            return this;
        }

        InMemoryUserProfileRepository addStaff(StaffDto staffDto) {
            staffMembers.put(staffDto.id(), staffDto);
            return this;
        }

        @Override
        public ResidentDto findByResidentId(@NonNull ResidentId residentId) {
            findByResidentIdCalls++;
            ResidentDto found = residents.get(residentId);
            if (found == null) {
                throw new UserProfileNotFoundException("Resident not found: " + residentId);
            }
            return found;
        }

        @Override
        public Map<ResidentId, ResidentDto> findByResidentIds(@NonNull List<ResidentId> residentIds) {
            findByResidentIdsCalls++;
            Map<ResidentId, ResidentDto> result = new LinkedHashMap<>();
            for (ResidentId id : residentIds) {
                if (residents.containsKey(id)) {
                    result.put(id, residents.get(id));
                }
            }
            return result;
        }

        @Override
        public StaffDto findByStaffId(@NonNull StaffId staffId) {
            findByStaffIdCalls++;
            StaffDto found = staffMembers.get(staffId);
            if (found == null) {
                throw new UserProfileNotFoundException("Staff not found: " + staffId);
            }
            return found;
        }

        @Override
        public Map<StaffId, StaffDto> findByStaffIds(@NonNull List<StaffId> staffIds) {
            findByStaffIdsCalls++;
            Map<StaffId, StaffDto> result = new LinkedHashMap<>();
            for (StaffId id : staffIds) {
                if (staffMembers.containsKey(id)) {
                    result.put(id, staffMembers.get(id));
                }
            }
            return result;
        }

        @Override
        public ResidentDto registerResident(@NonNull ResidentDto residentDto) {
            residents.put(residentDto.id(), residentDto);
            return residentDto;
        }

        @Override
        public StaffDto registerStaff(@NonNull StaffDto staffDto) {
            staffMembers.put(staffDto.id(), staffDto);
            return staffDto;
        }

        @Override
        public ResidentDto updateResident(@NonNull ResidentDto residentDto) {
            residents.put(residentDto.id(), residentDto);
            return residentDto;
        }

        @Override
        public StaffDto updateStaff(@NonNull StaffDto staffDto) {
            staffMembers.put(staffDto.id(), staffDto);
            return staffDto;
        }
    }

    static class InMemoryDormitoryRepository implements DormitoryRepository {
        private final Map<DormitoryId, DormitorySpecification> dormitories = new LinkedHashMap<>();
        int getCalls;

        InMemoryDormitoryRepository add(DormitorySpecification specification) {
            dormitories.put(specification.dormitoryId(), specification);
            return this;
        }

        @Override
        public DormitorySpecification get(DormitoryId dormitoryId) {
            getCalls++;
            DormitorySpecification spec = dormitories.get(dormitoryId);
            if (spec == null) {
                throw new IllegalStateException("Dormitory not found: " + dormitoryId);
            }
            return spec;
        }

        @Override
        public List<DormitoryId> getAllId() {
            return new ArrayList<>(dormitories.keySet());
        }
    }

    static class InMemoryReservationRepository implements ReservationRepository {
        private final List<TermSnapshot> stored = new ArrayList<>();

        int findAllTermsCalls;
        int reserveCalls;
        int acceptCalls;
        int cancelByStaffCalls;
        int cancelByOwnerCalls;

        List<LocalDate> lastQueriedDates = List.of();
        List<SlotNumber> lastQueriedSlots = List.of();
        List<ReservationStatus> lastQueriedStatuses = List.of();

        InMemoryReservationRepository seed(TermSnapshot... snapshots) {
            stored.addAll(Arrays.asList(snapshots));
            return this;
        }

        @Override
        public List<TermSnapshot> findAllTermsForSlotAndDate(@NonNull DormitoryId dormitoryId,
                                                             List<SlotNumber> slotNumbers,
                                                             List<ReservationStatus> statuses,
                                                             List<LocalDate> dates) {
            findAllTermsCalls++;
            lastQueriedSlots = slotNumbers == null ? List.of() : List.copyOf(slotNumbers);
            lastQueriedStatuses = statuses == null ? List.of() : List.copyOf(statuses);
            lastQueriedDates = dates == null ? List.of() : List.copyOf(dates);

            if (statuses != null && statuses.contains(ReservationStatus.OPEN)) {
                throw new IllegalArgumentException("OPEN terms are not stored in the database");
            }
            if (slotNumbers == null || slotNumbers.isEmpty()
                    || statuses == null || statuses.isEmpty()
                    || dates == null || dates.isEmpty()) {
                return List.of();
            }

            Set<SlotNumber> slotSet = new HashSet<>(slotNumbers);
            Set<ReservationStatus> statusSet = new HashSet<>(statuses);
            Set<LocalDate> dateSet = new HashSet<>(dates);

            return stored.stream()
                    .filter(s -> s.id().dormitoryId().equals(dormitoryId))
                    .filter(s -> slotSet.contains(s.id().slotNumber()))
                    .filter(s -> statusSet.contains(s.status()))
                    .filter(s -> dateSet.contains(s.startDate()))
                    .toList();
        }

        @Override
        public TermSnapshot reserve(@NonNull ReservationId id,
                                    @NonNull ResidentId residentId,
                                    @NonNull LocalDate reservationDate) {
            reserveCalls++;
            TermSnapshot snapshot = new TermSnapshot(id, ReservationStatus.RESERVED, reservationDate, residentId, null);
            stored.add(snapshot);
            return snapshot;
        }

        @Override
        public TermSnapshot accept(@NonNull ReservationId id,
                                   @NonNull ResidentId residentId,
                                   @NonNull StaffId staffId,
                                   @NonNull LocalDate reservationDate) {
            acceptCalls++;
            TermSnapshot snapshot = new TermSnapshot(id, ReservationStatus.ACCEPTED, reservationDate, residentId, staffId);
            stored.add(snapshot);
            return snapshot;
        }

        @Override
        public TermSnapshot cancelByStaff(@NonNull ReservationId id,
                                          @NonNull ResidentId residentId,
                                          @NonNull StaffId staffId,
                                          @NonNull LocalDate reservationDate) {
            cancelByStaffCalls++;
            return new TermSnapshot(id, ReservationStatus.OPEN, reservationDate, null, null);
        }

        @Override
        public TermSnapshot cancelByOwner(@NonNull ReservationId id,
                                          @NonNull ResidentId residentId,
                                          @NonNull LocalDate reservationDate) {
            cancelByOwnerCalls++;
            return new TermSnapshot(id, ReservationStatus.OPEN, reservationDate, null, null);
        }
    }
}
