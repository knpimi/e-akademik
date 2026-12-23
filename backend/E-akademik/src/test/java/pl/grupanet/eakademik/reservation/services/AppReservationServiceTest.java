package pl.grupanet.eakademik.reservation.services;

import org.commons.DormitoryId;
import org.commons.Name;
import org.commons.RoomNumber;
import org.commons.SlotNumber;
import org.commons.time.TimeSlot;
import org.commons.users.ResidentId;
import org.commons.users.StaffId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Answers;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import pl.grupanet.eakademik.dormitory.DormitorySpecification;
import pl.grupanet.eakademik.dormitory.repositories.DormitoryRepository;
import pl.grupanet.eakademik.dormitory.slots.SlotsCalculator;
import pl.grupanet.eakademik.dormitory.slots.SlotsRoomSpecification;
import pl.grupanet.eakademik.dormitory.spec.pk.UniversityNames;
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

import java.lang.reflect.Constructor;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AppReservationServiceTest {

    private static class TestReservationService extends AppReservationService {
        TestReservationService(UserProfileRepository userProfileRepository,
                               ReservationRepository reservationRepository,
                               BaseReservationContext reservationContext,
                               DormitoryRepository dormitoryRepository) {
            super(userProfileRepository, reservationRepository, reservationContext, dormitoryRepository);
        }

        TestReservationService(UserProfileRepository userProfileRepository,
                               ReservationRepository reservationRepository,
                               DormitoryRepository dormitoryRepository) {
            super(userProfileRepository, reservationRepository, dormitoryRepository);
        }
    }

    @Mock
    private UserProfileRepository userProfileRepository;

    @Mock
    private ReservationRepository reservationRepository;

    @Mock
    private BaseReservationContext reservationContext;

    @Mock
    private DormitoryRepository dormitoryRepository;

    @Mock(answer = Answers.RETURNS_DEEP_STUBS)
    private DormitorySpecification dormitorySpecification;

    @Mock(answer = Answers.RETURNS_DEEP_STUBS)
    private SlotsRoomSpecification slotsRoomSpecification;

    @Mock
    private SlotsCalculator slotsCalculator;

    private AppReservationService service;

    @BeforeEach
    void setUp() {
        service = new TestReservationService(
                userProfileRepository,
                reservationRepository,
                reservationContext,
                dormitoryRepository
        );
    }

    private DormitoryId createDormitoryId() {
        return new DormitoryId(UniversityNames.values()[0], new Name("DS1"));
    }

    private ResidentDto createResidentDto(ResidentId residentId, DormitoryId dormitoryId) {
        return instantiateRecord(ResidentDto.class, residentId, dormitoryId);
    }

    private StaffDto createStaffDto(StaffId staffId, DormitoryId dormitoryId) {
        return instantiateRecord(StaffDto.class, staffId, dormitoryId);
    }

    private TermSnapshot createTermSnapshot(ReservationId reservationId,
                                            ResidentId ownerId,
                                            StaffId acceptedById,
                                            ReservationStatus status,
                                            LocalDate date) {
        return instantiateRecord(TermSnapshot.class, reservationId, ownerId, acceptedById, status, date);
    }

    @SuppressWarnings("unchecked")
    private <T> T instantiateRecord(Class<T> clazz, Object... customArgs) {
        try {
            Constructor<?> constructor = clazz.getDeclaredConstructors()[0];
            constructor.setAccessible(true);
            Class<?>[] paramTypes = constructor.getParameterTypes();
            Object[] args = new Object[paramTypes.length];

            for (int i = 0; i < paramTypes.length; i++) {
                Class<?> type = paramTypes[i];
                for (Object customArg : customArgs) {
                    if (customArg != null && type.isAssignableFrom(customArg.getClass())) {
                        args[i] = customArg;
                        break;
                    }
                }
                if (args[i] == null) {
                    if (type.equals(String.class)) args[i] = "test";
                    else if (type.equals(RoomNumber.class)) args[i] = new RoomNumber("101A");
                    else if (type.equals(Name.class)) args[i] = new Name("Jan");
                    else if (type.equals(int.class) || type.equals(Integer.class)) args[i] = 1;
                    else if (type.equals(boolean.class) || type.equals(Boolean.class)) args[i] = false;
                }
            }
            return (T) constructor.newInstance(args);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to create instance of " + clazz.getSimpleName(), e);
        }
    }

    @Test
    void shouldUseOverriddenSlotsRoomSpecificationInDefaultContextConstructor() {
        UUID residentUuid = UUID.randomUUID();
        DormitoryId dormitoryId = createDormitoryId();
        ResidentId residentId = new ResidentId(residentUuid);
        ResidentDto residentDto = createResidentDto(residentId, dormitoryId);
        RoomNumber roomNumber = new RoomNumber("CINEMA-1");
        SlotNumber slotNumber = new SlotNumber(0);
        ReservationId reservationId = new ReservationId(dormitoryId, roomNumber, slotNumber);
        TimeSlot timeSlot = new TimeSlot(LocalTime.of(18, 0), LocalTime.of(20, 0));
        LocalDateTime dateTime = LocalDateTime.of(2026, 11, 21, 18, 0);
        TermSnapshot snapshot = createTermSnapshot(reservationId, residentId, null, ReservationStatus.RESERVED, dateTime.toLocalDate());

        AppReservationService customService = new TestReservationService(
                userProfileRepository,
                reservationRepository,
                dormitoryRepository
        ) {
            @Override
            protected SlotsRoomSpecification getSlotsRoomSpecification(DormitorySpecification specification) {
                return slotsRoomSpecification;
            }
        };

        when(userProfileRepository.findByResidentId(residentId)).thenReturn(residentDto);
        when(dormitoryRepository.get(dormitoryId)).thenReturn(dormitorySpecification);
        when(slotsRoomSpecification.getCalculatorByRoomName(roomNumber).choose(dateTime)).thenReturn(slotsCalculator);
        when(slotsCalculator.calculateSlotHoursById(slotNumber)).thenReturn(timeSlot);
        when(reservationRepository.reserve(reservationId, residentId, dateTime.toLocalDate())).thenReturn(snapshot);

        ReservationDTO result = customService.reserve(residentUuid, dateTime, "CINEMA-1", 0);

        assertThat(result.reservedRoomNumber()).isEqualTo("CINEMA-1");
        assertThat(result.timeSlot()).isEqualTo(timeSlot);
        verify(dormitorySpecification, never()).slotsRoomSpecification();
    }

    @Test
    void shouldReserveSlotAndReturnDtoWithoutApprovedBy() {
        UUID residentUuid = UUID.randomUUID();
        DormitoryId dormitoryId = createDormitoryId();
        ResidentId residentId = new ResidentId(residentUuid);
        ResidentDto residentDto = createResidentDto(residentId, dormitoryId);
        RoomNumber roomNumber = new RoomNumber("101A");
        SlotNumber slotNumber = new SlotNumber(1);
        ReservationId reservationId = new ReservationId(dormitoryId, roomNumber, slotNumber);
        TimeSlot timeSlot = new TimeSlot(LocalTime.of(10, 0), LocalTime.of(12, 0));
        LocalDateTime dateTime = LocalDateTime.of(2026, 11, 21, 10, 0);
        ReservationStatus expectedStatus = ReservationStatus.values()[0];

        BaseReservationContextDto contextDto = new BaseReservationContextDto(residentDto, reservationId, timeSlot);
        TermSnapshot snapshot = createTermSnapshot(reservationId, residentId, null, expectedStatus, dateTime.toLocalDate());

        when(reservationContext.prepareContext(residentUuid, dateTime, "101A", 1)).thenReturn(contextDto);
        when(reservationRepository.reserve(reservationId, residentDto.id(), dateTime.toLocalDate()))
                .thenReturn(snapshot);

        ReservationDTO result = service.reserve(residentUuid, dateTime, "101A", 1);

        assertThat(result.reservedRoomNumber()).isEqualTo(roomNumber.toString());
        assertThat(result.timeSlot()).isEqualTo(timeSlot);
        assertThat(result.slotNumber()).isEqualTo(1);
        assertThat(result.status()).isEqualTo(expectedStatus);
        assertThat(result.reservedBy()).containsExactly(residentDto.toCommonDto());
        assertThat(result.approvedBy()).isNull();

        InOrder inOrder = inOrder(reservationContext, reservationRepository);
        inOrder.verify(reservationContext).prepareContext(residentUuid, dateTime, "101A", 1);
        inOrder.verify(reservationRepository).reserve(reservationId, residentDto.id(), dateTime.toLocalDate());
        verifyNoMoreInteractions(reservationContext, reservationRepository);
        verifyNoInteractions(userProfileRepository, dormitoryRepository);
    }

    @Test
    void shouldAcceptReservationAndIncludeStaffInDto() {
        UUID residentUuid = UUID.randomUUID();
        UUID staffUuid = UUID.randomUUID();
        DormitoryId dormitoryId = createDormitoryId();
        ResidentId residentId = new ResidentId(residentUuid);
        StaffId staffId = new StaffId(staffUuid);
        ResidentDto residentDto = createResidentDto(residentId, dormitoryId);
        StaffDto staffDto = createStaffDto(staffId, dormitoryId);
        RoomNumber roomNumber = new RoomNumber("101A");
        SlotNumber slotNumber = new SlotNumber(2);
        ReservationId reservationId = new ReservationId(dormitoryId, roomNumber, slotNumber);
        TimeSlot timeSlot = new TimeSlot(LocalTime.of(12, 0), LocalTime.of(14, 0));
        LocalDateTime dateTime = LocalDateTime.of(2026, 11, 21, 12, 0);
        ReservationStatus expectedStatus = ReservationStatus.values()[0];

        BaseReservationContextDto contextDto = new BaseReservationContextDto(residentDto, reservationId, timeSlot);
        TermSnapshot snapshot = createTermSnapshot(reservationId, residentId, staffId, expectedStatus, dateTime.toLocalDate());

        when(reservationContext.prepareContext(residentUuid, dateTime, "101A", 2)).thenReturn(contextDto);
        when(userProfileRepository.findByStaffId(staffId)).thenReturn(staffDto);
        when(reservationRepository.accept(reservationId, residentDto.id(), staffDto.id(), dateTime.toLocalDate()))
                .thenReturn(snapshot);

        ReservationDTO result = service.accept(residentUuid, staffUuid, dateTime, "101A", 2);

        assertThat(result.reservedRoomNumber()).isEqualTo(roomNumber.toString());
        assertThat(result.slotNumber()).isEqualTo(2);
        assertThat(result.reservedBy()).containsExactly(residentDto.toCommonDto());
        assertThat(result.approvedBy()).isEqualTo(staffDto.toCommonDto());

        InOrder inOrder = inOrder(reservationContext, userProfileRepository, reservationRepository);
        inOrder.verify(reservationContext).prepareContext(residentUuid, dateTime, "101A", 2);
        inOrder.verify(userProfileRepository).findByStaffId(staffId);
        inOrder.verify(reservationRepository).accept(reservationId, residentDto.id(), staffDto.id(), dateTime.toLocalDate());
    }

    @Test
    void shouldCancelByStaffAndReturnDtoWithStaffInfo() {
        UUID residentUuid = UUID.randomUUID();
        UUID staffUuid = UUID.randomUUID();
        DormitoryId dormitoryId = createDormitoryId();
        ResidentId residentId = new ResidentId(residentUuid);
        StaffId staffId = new StaffId(staffUuid);
        ResidentDto residentDto = createResidentDto(residentId, dormitoryId);
        StaffDto staffDto = createStaffDto(staffId, dormitoryId);
        RoomNumber roomNumber = new RoomNumber("101A");
        SlotNumber slotNumber = new SlotNumber(1);
        ReservationId reservationId = new ReservationId(dormitoryId, roomNumber, slotNumber);
        TimeSlot timeSlot = new TimeSlot(LocalTime.of(10, 0), LocalTime.of(12, 0));
        LocalDateTime dateTime = LocalDateTime.of(2026, 11, 21, 10, 0);
        ReservationStatus expectedStatus = ReservationStatus.values()[0];

        BaseReservationContextDto contextDto = new BaseReservationContextDto(residentDto, reservationId, timeSlot);
        TermSnapshot snapshot = createTermSnapshot(reservationId, residentId, staffId, expectedStatus, dateTime.toLocalDate());

        when(reservationContext.prepareContext(residentUuid, dateTime, "101A", 1)).thenReturn(contextDto);
        when(userProfileRepository.findByStaffId(staffId)).thenReturn(staffDto);
        when(reservationRepository.cancelByStaff(reservationId, residentDto.id(), staffDto.id(), dateTime.toLocalDate()))
                .thenReturn(snapshot);

        ReservationDTO result = service.cancelByStaff(residentUuid, staffUuid, dateTime, "101A", 1);

        assertThat(result.approvedBy()).isEqualTo(staffDto.toCommonDto());
        verify(reservationRepository).cancelByStaff(reservationId, residentDto.id(), staffDto.id(), dateTime.toLocalDate());
    }

    @Test
    void shouldThrowAccessDeniedWhenAcceptingReservationFromDifferentDormitory() {
        UUID residentUuid = UUID.randomUUID();
        UUID staffUuid = UUID.randomUUID();
        DormitoryId residentDormitoryId = new DormitoryId(UniversityNames.values()[0], new Name("DS1"));
        DormitoryId otherDormitoryId = new DormitoryId(UniversityNames.values()[0], new Name("DS2"));
        ResidentId residentId = new ResidentId(residentUuid);
        StaffId staffId = new StaffId(staffUuid);
        ResidentDto residentDto = createResidentDto(residentId, residentDormitoryId);
        StaffDto staffDto = createStaffDto(staffId, otherDormitoryId);
        RoomNumber roomNumber = new RoomNumber("101A");
        SlotNumber slotNumber = new SlotNumber(2);
        ReservationId reservationId = new ReservationId(residentDormitoryId, roomNumber, slotNumber);
        TimeSlot timeSlot = new TimeSlot(LocalTime.of(12, 0), LocalTime.of(14, 0));
        LocalDateTime dateTime = LocalDateTime.of(2026, 11, 21, 12, 0);

        BaseReservationContextDto contextDto = new BaseReservationContextDto(residentDto, reservationId, timeSlot);

        when(reservationContext.prepareContext(residentUuid, dateTime, "101A", 2)).thenReturn(contextDto);
        when(userProfileRepository.findByStaffId(staffId)).thenReturn(staffDto);

        assertThatThrownBy(() -> service.accept(residentUuid, staffUuid, dateTime, "101A", 2))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("dormitory");

        verifyNoInteractions(reservationRepository);
    }

    @Test
    void shouldThrowAccessDeniedWhenCancellingReservationFromDifferentDormitory() {
        UUID residentUuid = UUID.randomUUID();
        UUID staffUuid = UUID.randomUUID();
        DormitoryId residentDormitoryId = new DormitoryId(UniversityNames.values()[0], new Name("DS1"));
        DormitoryId otherDormitoryId = new DormitoryId(UniversityNames.values()[0], new Name("DS2"));
        ResidentId residentId = new ResidentId(residentUuid);
        StaffId staffId = new StaffId(staffUuid);
        ResidentDto residentDto = createResidentDto(residentId, residentDormitoryId);
        StaffDto staffDto = createStaffDto(staffId, otherDormitoryId);
        RoomNumber roomNumber = new RoomNumber("101A");
        SlotNumber slotNumber = new SlotNumber(1);
        ReservationId reservationId = new ReservationId(residentDormitoryId, roomNumber, slotNumber);
        TimeSlot timeSlot = new TimeSlot(LocalTime.of(10, 0), LocalTime.of(12, 0));
        LocalDateTime dateTime = LocalDateTime.of(2026, 11, 21, 10, 0);

        BaseReservationContextDto contextDto = new BaseReservationContextDto(residentDto, reservationId, timeSlot);

        when(reservationContext.prepareContext(residentUuid, dateTime, "101A", 1)).thenReturn(contextDto);
        when(userProfileRepository.findByStaffId(staffId)).thenReturn(staffDto);

        assertThatThrownBy(() -> service.cancelByStaff(residentUuid, staffUuid, dateTime, "101A", 1))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("dormitory");

        verifyNoInteractions(reservationRepository);
    }

    @Test
    void shouldCancelByOwnerAndReturnDtoWithoutStaffInfo() {
        UUID residentUuid = UUID.randomUUID();
        DormitoryId dormitoryId = createDormitoryId();
        ResidentId residentId = new ResidentId(residentUuid);
        ResidentDto residentDto = createResidentDto(residentId, dormitoryId);
        RoomNumber roomNumber = new RoomNumber("101A");
        SlotNumber slotNumber = new SlotNumber(1);
        ReservationId reservationId = new ReservationId(dormitoryId, roomNumber, slotNumber);
        TimeSlot timeSlot = new TimeSlot(LocalTime.of(10, 0), LocalTime.of(12, 0));
        LocalDateTime dateTime = LocalDateTime.of(2026, 11, 21, 10, 0);
        ReservationStatus expectedStatus = ReservationStatus.values()[0];

        BaseReservationContextDto contextDto = new BaseReservationContextDto(residentDto, reservationId, timeSlot);
        TermSnapshot snapshot = createTermSnapshot(reservationId, residentId, null, expectedStatus, dateTime.toLocalDate());

        when(reservationContext.prepareContext(residentUuid, dateTime, "101A", 1)).thenReturn(contextDto);
        when(reservationRepository.cancelByOwner(reservationId, residentDto.id(), dateTime.toLocalDate()))
                .thenReturn(snapshot);

        ReservationDTO result = service.cancelByOwner(residentUuid, dateTime, "101A", 1);

        assertThat(result.approvedBy()).isNull();
        verify(reservationRepository).cancelByOwner(reservationId, residentDto.id(), dateTime.toLocalDate());
        verifyNoInteractions(userProfileRepository);
    }

    @Test
    void shouldFindReservationsForSingleRoomAndFilterOtherResidentsWhenFinderIsResident() {
        UUID finderUuid = UUID.randomUUID();
        UUID otherResidentUuid = UUID.randomUUID();
        DormitoryId dormitoryId = createDormitoryId();
        ResidentId finderId = new ResidentId(finderUuid);
        ResidentId otherResidentId = new ResidentId(otherResidentUuid);

        ResidentDto finderDto = createResidentDto(finderId, dormitoryId);

        RoomNumber roomNumber = new RoomNumber("101A");
        SlotNumber slot1 = new SlotNumber(1);
        SlotNumber slot2 = new SlotNumber(2);
        SlotNumber slot3 = new SlotNumber(3);

        LocalDateTime dateTime = LocalDateTime.of(2026, 11, 21, 10, 0);
        LocalDate date = dateTime.toLocalDate();
        List<ReservationStatus> allStatuses = List.of(ReservationStatus.values());

        ReservationId resId1 = new ReservationId(dormitoryId, roomNumber, slot1);
        ReservationId resId2 = new ReservationId(dormitoryId, roomNumber, slot2);

        ReservationStatus occupiedStatus = ReservationStatus.RESERVED;
        List<ReservationStatus> persistedStatuses = List.of(ReservationStatus.RESERVED, ReservationStatus.ACCEPTED);
        TermSnapshot snap1 = createTermSnapshot(resId1, finderId, null, occupiedStatus, date);
        TermSnapshot snap2 = createTermSnapshot(resId2, otherResidentId, null, occupiedStatus, date);

        when(userProfileRepository.findByResidentId(finderId)).thenReturn(finderDto);
        when(userProfileRepository.findByResidentIds(List.of(finderId))).thenReturn(Map.of(finderId, finderDto));
        when(dormitoryRepository.get(dormitoryId)).thenReturn(dormitorySpecification);
        when(dormitorySpecification.slotsRoomSpecification().getCalculatorByRoomName(roomNumber).choose(dateTime))
                .thenReturn(slotsCalculator);
        when(slotsCalculator.generateSlotIds()).thenReturn(List.of(slot1, slot2, slot3));
        when(slotsCalculator.calculateSlotHoursById(any())).thenReturn(new TimeSlot(LocalTime.of(10, 0), LocalTime.of(12, 0)));

        when(reservationRepository.findAllTermsForSlotAndDate(
                dormitoryId, List.of(slot1, slot2, slot3), persistedStatuses, List.of(date)
        )).thenReturn(List.of(snap1, snap2));

        List<ReservationDTO> results = service.findReservations(finderUuid, dateTime, "101A", allStatuses);

        assertThat(results).hasSize(3);
        assertThat(results).extracting(ReservationDTO::slotNumber).containsExactly(1, 2, 3);
        assertThat(results.get(0).status()).isEqualTo(ReservationStatus.RESERVED);
        assertThat(results.get(0).reservedBy()).containsExactly(finderDto.toCommonDto());
        assertThat(results.get(1).status()).isEqualTo(ReservationStatus.RESERVED);
        assertThat(results.get(1).reservedBy()).isEmpty();
        assertThat(results.get(2).status()).isEqualTo(ReservationStatus.OPEN);
        assertThat(results.get(2).reservedBy()).isEmpty();
        verify(userProfileRepository).findByResidentIds(List.of(finderId));
        verify(userProfileRepository, never()).findByResidentId(otherResidentId);
        verifyNoMoreInteractions(userProfileRepository);
    }

    @Test
    void shouldReturnAllReservationsWithoutFilteringWhenFinderIsStaff() {
        UUID staffUuid = UUID.randomUUID();
        UUID resident1Uuid = UUID.randomUUID();
        UUID resident2Uuid = UUID.randomUUID();
        DormitoryId dormitoryId = createDormitoryId();

        StaffId staffId = new StaffId(staffUuid);
        ResidentId resident1Id = new ResidentId(resident1Uuid);
        ResidentId resident2Id = new ResidentId(resident2Uuid);

        StaffDto staffDto = createStaffDto(staffId, dormitoryId);
        ResidentDto resident1Dto = createResidentDto(resident1Id, dormitoryId);
        ResidentDto resident2Dto = createResidentDto(resident2Id, dormitoryId);

        RoomNumber roomNumber = new RoomNumber("101A");
        SlotNumber slot1 = new SlotNumber(1);
        SlotNumber slot2 = new SlotNumber(2);
        LocalDateTime dateTime = LocalDateTime.of(2026, 11, 21, 10, 0);
        LocalDate date = dateTime.toLocalDate();
        List<ReservationStatus> allStatuses = List.of(ReservationStatus.values());
        List<ReservationStatus> persistedStatuses = List.of(ReservationStatus.RESERVED, ReservationStatus.ACCEPTED);

        ReservationStatus occupiedStatus = ReservationStatus.RESERVED;
        TermSnapshot snap1 = createTermSnapshot(new ReservationId(dormitoryId, roomNumber, slot1), resident1Id, staffId, occupiedStatus, date);
        TermSnapshot snap2 = createTermSnapshot(new ReservationId(dormitoryId, roomNumber, slot2), resident2Id, null, occupiedStatus, date);

        when(userProfileRepository.findByResidentId(new ResidentId(staffUuid)))
                .thenThrow(new IllegalStateException("Not a resident"));
        when(userProfileRepository.findByStaffId(staffId)).thenReturn(staffDto);
        when(userProfileRepository.findByResidentIds(List.of(resident1Id, resident2Id)))
                .thenReturn(Map.of(resident1Id, resident1Dto, resident2Id, resident2Dto));
        when(userProfileRepository.findByStaffIds(List.of(staffId)))
                .thenReturn(Map.of(staffId, staffDto));

        when(dormitoryRepository.get(dormitoryId)).thenReturn(dormitorySpecification);
        when(dormitorySpecification.slotsRoomSpecification().getCalculatorByRoomName(roomNumber).choose(dateTime))
                .thenReturn(slotsCalculator);
        when(slotsCalculator.generateSlotIds()).thenReturn(List.of(slot1, slot2));
        when(slotsCalculator.calculateSlotHoursById(any())).thenReturn(new TimeSlot(LocalTime.of(10, 0), LocalTime.of(12, 0)));

        when(reservationRepository.findAllTermsForSlotAndDate(
                dormitoryId, List.of(slot1, slot2), persistedStatuses, List.of(date)
        )).thenReturn(List.of(snap1, snap2));

        List<ReservationDTO> results = service.findReservations(staffUuid, dateTime, "101A", allStatuses);

        assertThat(results).hasSize(2);
        assertThat(results).extracting(ReservationDTO::slotNumber).containsExactly(1, 2);
        verify(userProfileRepository, times(1)).findByStaffId(staffId);
        verify(userProfileRepository, times(1)).findByResidentIds(List.of(resident1Id, resident2Id));
        verify(userProfileRepository, times(1)).findByStaffIds(List.of(staffId));
    }

    @Test
    void shouldFindReservationsGroupedByRoomsAndDates() {
        UUID staffUuid = UUID.randomUUID();
        DormitoryId dormitoryId = createDormitoryId();
        StaffId staffId = new StaffId(staffUuid);
        StaffDto staffDto = createStaffDto(staffId, dormitoryId);

        RoomNumber room1 = new RoomNumber("101A");
        RoomNumber room2 = new RoomNumber("202B");
        SlotNumber slot1 = new SlotNumber(1);
        LocalDateTime day1 = LocalDateTime.of(2026, 11, 21, 10, 0);
        LocalDateTime day2 = LocalDateTime.of(2026, 11, 22, 10, 0);
        List<ReservationStatus> allStatuses = List.of(ReservationStatus.values());
        List<ReservationStatus> persistedStatuses = List.of(ReservationStatus.RESERVED, ReservationStatus.ACCEPTED);

        when(userProfileRepository.findByResidentId(new ResidentId(staffUuid)))
                .thenThrow(new IllegalStateException("Not a resident"));
        when(userProfileRepository.findByStaffId(staffId)).thenReturn(staffDto);
        when(dormitoryRepository.get(dormitoryId)).thenReturn(dormitorySpecification);
        when(dormitorySpecification.slotsRoomSpecification()).thenReturn(slotsRoomSpecification);
        when(slotsRoomSpecification.getRooms()).thenReturn(List.of(room1, room2));
        when(slotsRoomSpecification.getCalculatorByRoomName(any()).choose(any())).thenReturn(slotsCalculator);
        when(slotsCalculator.generateSlotIds()).thenReturn(List.of(slot1));
        when(slotsCalculator.calculateSlotHoursById(slot1)).thenReturn(new TimeSlot(LocalTime.of(10, 0), LocalTime.of(12, 0)));
        when(reservationRepository.findAllTermsForSlotAndDate(eq(dormitoryId), any(), eq(persistedStatuses), any()))
                .thenReturn(List.of());

        ReservationByDateDTO result = service.findReservations(staffUuid, List.of(day1, day2), allStatuses);

        assertThat(result.dates()).containsOnlyKeys(day1.toLocalDate(), day2.toLocalDate());
        ReservationByRoomsDTO day1Rooms = result.dates().get(day1.toLocalDate());
        assertThat(day1Rooms.rooms()).containsOnlyKeys(room1.toString(), room2.toString());

        verify(userProfileRepository, times(1)).findByStaffId(staffId);
        verify(dormitoryRepository, times(1)).get(dormitoryId);
        verify(userProfileRepository, never()).findByResidentIds(any());
        verify(userProfileRepository, never()).findByStaffIds(any());
    }

    @Test
    void shouldFindReservationsGroupedByRoomsForSingleDate() {
        UUID residentUuid = UUID.randomUUID();
        UUID otherResidentUuid = UUID.randomUUID();
        DormitoryId dormitoryId = createDormitoryId();
        ResidentId residentId = new ResidentId(residentUuid);
        ResidentId otherResidentId = new ResidentId(otherResidentUuid);

        ResidentDto residentDto = createResidentDto(residentId, dormitoryId);

        RoomNumber room1 = new RoomNumber("101A");
        RoomNumber room2 = new RoomNumber("202B");
        SlotNumber slot1 = new SlotNumber(1);
        SlotNumber slot2 = new SlotNumber(2);
        LocalDateTime dateTime = LocalDateTime.of(2026, 11, 21, 10, 0);
        LocalDate date = dateTime.toLocalDate();
        List<ReservationStatus> allStatuses = List.of(ReservationStatus.values());
        List<ReservationStatus> persistedStatuses = List.of(ReservationStatus.RESERVED, ReservationStatus.ACCEPTED);

        ReservationStatus occupiedStatus = ReservationStatus.RESERVED;
        TermSnapshot ownSnap = createTermSnapshot(new ReservationId(dormitoryId, room1, slot1), residentId, null, occupiedStatus, date);
        TermSnapshot otherSnap = createTermSnapshot(new ReservationId(dormitoryId, room2, slot2), otherResidentId, null, occupiedStatus, date);

        when(userProfileRepository.findByResidentId(residentId)).thenReturn(residentDto);
        when(userProfileRepository.findByResidentIds(List.of(residentId))).thenReturn(Map.of(residentId, residentDto));
        when(dormitoryRepository.get(dormitoryId)).thenReturn(dormitorySpecification);
        when(dormitorySpecification.slotsRoomSpecification()).thenReturn(slotsRoomSpecification);
        when(slotsRoomSpecification.getRooms()).thenReturn(List.of(room1, room2));
        when(slotsRoomSpecification.getCalculatorByRoomName(any()).choose(dateTime)).thenReturn(slotsCalculator);
        when(slotsCalculator.generateSlotIds()).thenReturn(List.of(slot1, slot2));
        when(slotsCalculator.calculateSlotHoursById(any())).thenReturn(new TimeSlot(LocalTime.of(10, 0), LocalTime.of(12, 0)));
        when(reservationRepository.findAllTermsForSlotAndDate(eq(dormitoryId), any(), eq(persistedStatuses), eq(List.of(date))))
                .thenReturn(List.of(ownSnap, otherSnap));

        ReservationByRoomsDTO result = service.findReservations(residentUuid, dateTime, allStatuses);

        assertThat(result.rooms()).containsOnlyKeys(room1.toString(), room2.toString());
        assertThat(result.rooms().get(room1.toString()))
                .extracting(ReservationDTO::slotNumber)
                .containsExactly(1, 2);
        assertThat(result.rooms().get(room2.toString()))
                .extracting(ReservationDTO::slotNumber)
                .containsExactly(1, 2);
        assertThat(result.rooms().get(room2.toString()).get(0).status()).isEqualTo(ReservationStatus.OPEN);
        assertThat(result.rooms().get(room2.toString()).get(1).status()).isEqualTo(ReservationStatus.RESERVED);
        assertThat(result.rooms().get(room2.toString()).get(1).reservedBy()).isEmpty();

        verify(userProfileRepository, times(1)).findByResidentId(residentId);
        verify(userProfileRepository, times(1)).findByResidentIds(List.of(residentId));
        verify(userProfileRepository, never()).findByResidentId(otherResidentId);
        verify(dormitoryRepository, times(1)).get(dormitoryId);
    }

    @Test
    void shouldThrowIllegalArgumentExceptionWhenFindingReservationsForNonExistentRoom() {
        UUID residentUuid = UUID.randomUUID();
        DormitoryId dormitoryId = createDormitoryId();
        ResidentId residentId = new ResidentId(residentUuid);
        ResidentDto residentDto = createResidentDto(residentId, dormitoryId);
        RoomNumber unknownRoom = new RoomNumber("999");
        LocalDateTime dateTime = LocalDateTime.of(2026, 11, 21, 10, 0);

        when(userProfileRepository.findByResidentId(residentId)).thenReturn(residentDto);
        when(dormitoryRepository.get(dormitoryId)).thenReturn(dormitorySpecification);
        when(dormitorySpecification.slotsRoomSpecification().getCalculatorByRoomName(unknownRoom))
                .thenThrow(new IllegalArgumentException("Unknown room name: 999"));

        assertThatThrownBy(() -> service.findReservations(
                residentUuid, dateTime, "999", List.of(ReservationStatus.RESERVED)
        ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Unknown room name: 999");

        verifyNoInteractions(reservationRepository);
    }

    @Test
    void shouldThrowIllegalArgumentExceptionWhenFindingReservationsWithNullDate() {
        UUID residentUuid = UUID.randomUUID();
        List<ReservationStatus> statuses = List.of(ReservationStatus.RESERVED);

        assertThatThrownBy(() -> service.findReservations(residentUuid, (LocalDateTime) null, "211", statuses))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> service.findReservations(residentUuid, (LocalDateTime) null, statuses))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> service.findReservations(residentUuid, (List<LocalDateTime>) null, statuses))
                .isInstanceOf(IllegalArgumentException.class);

        verifyNoInteractions(userProfileRepository, dormitoryRepository, reservationRepository);
    }

    @Test
    void shouldGroupMultipleResidentsIntoSingleSlotDtoForStaffAndFilterForEachResident() {
        UUID staffUuid = UUID.randomUUID();
        UUID resident1Uuid = UUID.randomUUID();
        UUID resident2Uuid = UUID.randomUUID();
        DormitoryId dormitoryId = createDormitoryId();
        StaffId staffId = new StaffId(staffUuid);
        ResidentId resident1Id = new ResidentId(resident1Uuid);
        ResidentId resident2Id = new ResidentId(resident2Uuid);

        StaffDto staffDto = createStaffDto(staffId, dormitoryId);
        ResidentDto resident1Dto = createResidentDto(resident1Id, dormitoryId);
        ResidentDto resident2Dto = createResidentDto(resident2Id, dormitoryId);

        RoomNumber roomNumber = new RoomNumber("211");
        SlotNumber slot0 = new SlotNumber(0);
        SlotNumber slot1 = new SlotNumber(1);
        LocalDateTime dateTime = LocalDateTime.of(2026, 12, 12, 0, 0);
        LocalDate date = dateTime.toLocalDate();
        List<ReservationStatus> persistedStatuses = List.of(ReservationStatus.RESERVED, ReservationStatus.ACCEPTED);

        ReservationId sharedSlotId = new ReservationId(dormitoryId, roomNumber, slot0);
        TermSnapshot snap1 = createTermSnapshot(sharedSlotId, resident1Id, null, ReservationStatus.RESERVED, date);
        TermSnapshot snap2 = createTermSnapshot(sharedSlotId, resident2Id, null, ReservationStatus.RESERVED, date);

        when(userProfileRepository.findByResidentId(new ResidentId(staffUuid)))
                .thenThrow(new IllegalStateException("Not a resident"));
        when(userProfileRepository.findByStaffId(staffId)).thenReturn(staffDto);
        when(userProfileRepository.findByResidentId(resident1Id)).thenReturn(resident1Dto);
        when(userProfileRepository.findByResidentId(resident2Id)).thenReturn(resident2Dto);
        when(userProfileRepository.findByResidentIds(List.of(resident1Id, resident2Id)))
                .thenReturn(Map.of(resident1Id, resident1Dto, resident2Id, resident2Dto));
        when(userProfileRepository.findByResidentIds(List.of(resident1Id)))
                .thenReturn(Map.of(resident1Id, resident1Dto));
        when(userProfileRepository.findByResidentIds(List.of(resident2Id)))
                .thenReturn(Map.of(resident2Id, resident2Dto));
        when(dormitoryRepository.get(dormitoryId)).thenReturn(dormitorySpecification);
        when(dormitorySpecification.slotsRoomSpecification().getCalculatorByRoomName(roomNumber).choose(dateTime))
                .thenReturn(slotsCalculator);
        when(slotsCalculator.generateSlotIds()).thenReturn(List.of(slot0, slot1));
        when(slotsCalculator.calculateSlotHoursById(any())).thenReturn(new TimeSlot(LocalTime.of(7, 0), LocalTime.of(9, 0)));
        when(reservationRepository.findAllTermsForSlotAndDate(
                dormitoryId, List.of(slot0, slot1), persistedStatuses, List.of(date)
        )).thenReturn(List.of(snap1, snap2));

        List<ReservationDTO> staffView = service.findReservations(
                staffUuid, dateTime, "211", List.of(ReservationStatus.values())
        );
        assertThat(staffView).hasSize(2);
        assertThat(staffView.get(0).slotNumber()).isEqualTo(0);
        assertThat(staffView.get(0).status()).isEqualTo(ReservationStatus.RESERVED);
        assertThat(staffView.get(0).reservedBy()).containsExactly(resident1Dto.toCommonDto(), resident2Dto.toCommonDto());
        assertThat(staffView.get(1).slotNumber()).isEqualTo(1);
        assertThat(staffView.get(1).status()).isEqualTo(ReservationStatus.OPEN);
        assertThat(staffView.get(1).reservedBy()).isEmpty();

        List<ReservationDTO> resident1View = service.findReservations(
                resident1Uuid, dateTime, "211", List.of(ReservationStatus.values())
        );
        assertThat(resident1View).hasSize(2);
        assertThat(resident1View.get(0).reservedBy()).containsExactly(resident1Dto.toCommonDto());

        List<ReservationDTO> resident2View = service.findReservations(
                resident2Uuid, dateTime, "211", List.of(ReservationStatus.values())
        );
        assertThat(resident2View).hasSize(2);
        assertThat(resident2View.get(0).reservedBy()).containsExactly(resident2Dto.toCommonDto());

        List<ReservationDTO> openOnly = service.findReservations(
                staffUuid, dateTime, "211", List.of(ReservationStatus.OPEN)
        );
        assertThat(openOnly).hasSize(1);
        assertThat(openOnly.getFirst().slotNumber()).isEqualTo(1);
        assertThat(openOnly.getFirst().status()).isEqualTo(ReservationStatus.OPEN);
        assertThat(openOnly.getFirst().reservedBy()).isEmpty();
    }

    @Test
    void shouldPreferAcceptedSnapshotOverLeftoverReservedSnapshotsForSameSlot() {
        UUID staffUuid = UUID.randomUUID();
        UUID resident1Uuid = UUID.randomUUID();
        UUID resident2Uuid = UUID.randomUUID();
        DormitoryId dormitoryId = createDormitoryId();
        StaffId staffId = new StaffId(staffUuid);
        ResidentId resident1Id = new ResidentId(resident1Uuid);
        ResidentId resident2Id = new ResidentId(resident2Uuid);

        StaffDto staffDto = createStaffDto(staffId, dormitoryId);
        ResidentDto resident1Dto = createResidentDto(resident1Id, dormitoryId);
        ResidentDto resident2Dto = createResidentDto(resident2Id, dormitoryId);

        RoomNumber roomNumber = new RoomNumber("211");
        SlotNumber slot0 = new SlotNumber(0);
        LocalDateTime dateTime = LocalDateTime.of(2026, 12, 12, 0, 0);
        LocalDate date = dateTime.toLocalDate();
        List<ReservationStatus> persistedStatuses = List.of(ReservationStatus.RESERVED, ReservationStatus.ACCEPTED);

        ReservationId slotId = new ReservationId(dormitoryId, roomNumber, slot0);
        TermSnapshot acceptedSnap = createTermSnapshot(slotId, resident1Id, staffId, ReservationStatus.ACCEPTED, date);
        TermSnapshot leftoverReservedSnap = createTermSnapshot(slotId, resident2Id, null, ReservationStatus.RESERVED, date);

        when(userProfileRepository.findByResidentId(new ResidentId(staffUuid)))
                .thenThrow(new IllegalStateException("Not a resident"));
        when(userProfileRepository.findByStaffId(staffId)).thenReturn(staffDto);
        when(userProfileRepository.findByResidentId(resident2Id)).thenReturn(resident2Dto);
        when(userProfileRepository.findByResidentIds(List.of(resident1Id)))
                .thenReturn(Map.of(resident1Id, resident1Dto));
        when(userProfileRepository.findByStaffIds(List.of(staffId)))
                .thenReturn(Map.of(staffId, staffDto));
        when(dormitoryRepository.get(dormitoryId)).thenReturn(dormitorySpecification);
        when(dormitorySpecification.slotsRoomSpecification().getCalculatorByRoomName(roomNumber).choose(dateTime))
                .thenReturn(slotsCalculator);
        when(slotsCalculator.generateSlotIds()).thenReturn(List.of(slot0));
        when(slotsCalculator.calculateSlotHoursById(slot0)).thenReturn(new TimeSlot(LocalTime.of(7, 0), LocalTime.of(9, 0)));
        when(reservationRepository.findAllTermsForSlotAndDate(
                dormitoryId, List.of(slot0), persistedStatuses, List.of(date)
        )).thenReturn(List.of(leftoverReservedSnap, acceptedSnap));

        List<ReservationDTO> staffView = service.findReservations(
                staffUuid, dateTime, "211", List.of(ReservationStatus.values())
        );
        assertThat(staffView).hasSize(1);
        assertThat(staffView.getFirst().status()).isEqualTo(ReservationStatus.ACCEPTED);
        assertThat(staffView.getFirst().reservedBy()).containsExactly(resident1Dto.toCommonDto());
        assertThat(staffView.getFirst().approvedBy()).isEqualTo(staffDto.toCommonDto());

        List<ReservationDTO> resident2View = service.findReservations(
                resident2Uuid, dateTime, "211", List.of(ReservationStatus.values())
        );
        assertThat(resident2View).isEmpty();
        assertThat(service.findReservations(
                resident2Uuid, dateTime, "211", List.of(ReservationStatus.RESERVED)
        )).isEmpty();
        assertThat(service.findReservations(
                staffUuid, dateTime, "211", List.of(ReservationStatus.RESERVED)
        )).isEmpty();
    }

    @Test
    void shouldBatchQueriesAcrossMultipleDatesAndRoomsIntoSingleCalls() {
        UUID staffUuid = UUID.randomUUID();
        UUID resident1Uuid = UUID.randomUUID();
        UUID resident2Uuid = UUID.randomUUID();
        DormitoryId dormitoryId = createDormitoryId();

        StaffId staffId = new StaffId(staffUuid);
        ResidentId resident1Id = new ResidentId(resident1Uuid);
        ResidentId resident2Id = new ResidentId(resident2Uuid);

        StaffDto staffDto = createStaffDto(staffId, dormitoryId);
        ResidentDto resident1Dto = createResidentDto(resident1Id, dormitoryId);
        ResidentDto resident2Dto = createResidentDto(resident2Id, dormitoryId);

        RoomNumber room1 = new RoomNumber("211");
        RoomNumber room2 = new RoomNumber("411");
        SlotNumber slot0 = new SlotNumber(0);
        SlotNumber slot1 = new SlotNumber(1);

        LocalDateTime day1 = LocalDateTime.of(2026, 11, 21, 0, 0);
        LocalDateTime day2 = LocalDateTime.of(2026, 11, 22, 0, 0);
        LocalDateTime day3 = LocalDateTime.of(2026, 11, 23, 0, 0);
        List<ReservationStatus> statuses = List.of(ReservationStatus.RESERVED, ReservationStatus.ACCEPTED);

        TermSnapshot snapDay1Room1 = createTermSnapshot(
                new ReservationId(dormitoryId, room1, slot0), resident1Id, staffId, ReservationStatus.ACCEPTED, day1.toLocalDate()
        );
        TermSnapshot snapDay2Room2 = createTermSnapshot(
                new ReservationId(dormitoryId, room2, slot1), resident2Id, null, ReservationStatus.RESERVED, day2.toLocalDate()
        );

        when(userProfileRepository.findByResidentId(new ResidentId(staffUuid)))
                .thenThrow(new IllegalStateException("Not a resident"));
        when(userProfileRepository.findByStaffId(staffId)).thenReturn(staffDto);
        when(dormitoryRepository.get(dormitoryId)).thenReturn(dormitorySpecification);
        when(dormitorySpecification.slotsRoomSpecification()).thenReturn(slotsRoomSpecification);
        when(slotsRoomSpecification.getRooms()).thenReturn(List.of(room1, room2));
        when(slotsRoomSpecification.getCalculatorByRoomName(any()).choose(any())).thenReturn(slotsCalculator);
        when(slotsCalculator.generateSlotIds()).thenReturn(List.of(slot0, slot1));
        when(slotsCalculator.calculateSlotHoursById(any())).thenReturn(new TimeSlot(LocalTime.of(7, 0), LocalTime.of(9, 0)));

        when(reservationRepository.findAllTermsForSlotAndDate(
                dormitoryId,
                List.of(slot0, slot1),
                statuses,
                List.of(day1.toLocalDate(), day2.toLocalDate(), day3.toLocalDate())
        )).thenReturn(List.of(snapDay1Room1, snapDay2Room2));

        when(userProfileRepository.findByResidentIds(List.of(resident1Id, resident2Id)))
                .thenReturn(Map.of(resident1Id, resident1Dto, resident2Id, resident2Dto));
        when(userProfileRepository.findByStaffIds(List.of(staffId)))
                .thenReturn(Map.of(staffId, staffDto));

        ReservationByDateDTO result = service.findReservations(staffUuid, List.of(day1, day2, day3), statuses);

        assertThat(result.dates()).containsOnlyKeys(day1.toLocalDate(), day2.toLocalDate(), day3.toLocalDate());
        assertThat(result.dates().get(day1.toLocalDate()).rooms().get("211")).hasSize(1);
        assertThat(result.dates().get(day1.toLocalDate()).rooms().get("411")).isEmpty();
        assertThat(result.dates().get(day2.toLocalDate()).rooms().get("211")).isEmpty();
        assertThat(result.dates().get(day2.toLocalDate()).rooms().get("411")).hasSize(1);
        assertThat(result.dates().get(day3.toLocalDate()).rooms().get("211")).isEmpty();
        assertThat(result.dates().get(day3.toLocalDate()).rooms().get("411")).isEmpty();

        verify(reservationRepository, times(1)).findAllTermsForSlotAndDate(
                dormitoryId,
                List.of(slot0, slot1),
                statuses,
                List.of(day1.toLocalDate(), day2.toLocalDate(), day3.toLocalDate())
        );
        verify(userProfileRepository, times(1)).findByResidentIds(List.of(resident1Id, resident2Id));
        verify(userProfileRepository, times(1)).findByStaffIds(List.of(staffId));
    }

    @Test
    void shouldThrowIllegalArgumentExceptionWhenDatesExceedMaxLimit() {
        UUID userUuid = UUID.randomUUID();
        LocalDateTime start = LocalDateTime.of(2026, 11, 1, 0, 0);
        List<LocalDateTime> tooManyDates = IntStream.range(0, AppReservationService.MAX_DATES_PER_REQUEST + 1)
                .mapToObj(start::plusDays)
                .toList();

        assertThatThrownBy(() -> service.findReservations(userUuid, tooManyDates, List.of(ReservationStatus.RESERVED)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(String.valueOf(AppReservationService.MAX_DATES_PER_REQUEST));

        verifyNoInteractions(userProfileRepository, dormitoryRepository, reservationRepository);
    }

    @Test
    void shouldAllowMaxDatesPerRequestInSingleBatchedQuery() {
        UUID staffUuid = UUID.randomUUID();
        DormitoryId dormitoryId = createDormitoryId();
        StaffId staffId = new StaffId(staffUuid);
        StaffDto staffDto = createStaffDto(staffId, dormitoryId);
        RoomNumber room1 = new RoomNumber("211");
        SlotNumber slot0 = new SlotNumber(0);
        LocalDateTime start = LocalDateTime.of(2026, 11, 1, 0, 0);
        List<LocalDateTime> maxDates = IntStream.range(0, AppReservationService.MAX_DATES_PER_REQUEST)
                .mapToObj(start::plusDays)
                .toList();
        List<ReservationStatus> statuses = List.of(ReservationStatus.RESERVED);
        List<ReservationStatus> expectedDbStatuses = List.of(ReservationStatus.RESERVED, ReservationStatus.ACCEPTED);

        when(userProfileRepository.findByResidentId(new ResidentId(staffUuid)))
                .thenThrow(new IllegalStateException("Not a resident"));
        when(userProfileRepository.findByStaffId(staffId)).thenReturn(staffDto);
        when(dormitoryRepository.get(dormitoryId)).thenReturn(dormitorySpecification);
        when(dormitorySpecification.slotsRoomSpecification()).thenReturn(slotsRoomSpecification);
        when(slotsRoomSpecification.getRooms()).thenReturn(List.of(room1));
        when(slotsRoomSpecification.getCalculatorByRoomName(any()).choose(any())).thenReturn(slotsCalculator);
        when(slotsCalculator.generateSlotIds()).thenReturn(List.of(slot0));
        when(reservationRepository.findAllTermsForSlotAndDate(eq(dormitoryId), any(), eq(expectedDbStatuses), any()))
                .thenReturn(List.of());

        ReservationByDateDTO result = service.findReservations(staffUuid, maxDates, statuses);

        assertThat(result.dates()).hasSize(AppReservationService.MAX_DATES_PER_REQUEST);
        verify(reservationRepository, times(1)).findAllTermsForSlotAndDate(
                eq(dormitoryId), eq(List.of(slot0)), eq(expectedDbStatuses), argThat(dates -> dates.size() == AppReservationService.MAX_DATES_PER_REQUEST)
        );
    }

    @Test
    void shouldReturnEmptyMapWithoutQueryingWhenDatesListIsEmpty() {
        UUID userUuid = UUID.randomUUID();

        ReservationByDateDTO result = service.findReservations(userUuid, List.of(), List.of(ReservationStatus.RESERVED));

        assertThat(result.dates()).isEmpty();
        verifyNoInteractions(userProfileRepository, dormitoryRepository, reservationRepository);
    }

    @Test
    void shouldThrowIllegalArgumentExceptionWhenDatesListIsNullOrContainsNull() {
        UUID userUuid = UUID.randomUUID();
        List<ReservationStatus> statuses = List.of(ReservationStatus.RESERVED);

        assertThatThrownBy(() -> service.findReservations(userUuid, (List<LocalDateTime>) null, statuses))
                .isInstanceOf(IllegalArgumentException.class);

        List<LocalDateTime> datesWithNull = new java.util.ArrayList<>();
        datesWithNull.add(LocalDateTime.of(2026, 11, 1, 0, 0));
        datesWithNull.add(null);

        assertThatThrownBy(() -> service.findReservations(userUuid, datesWithNull, statuses))
                .isInstanceOf(IllegalArgumentException.class);

        verifyNoInteractions(userProfileRepository, dormitoryRepository, reservationRepository);
    }

    @Test
    void shouldSkipRepositoryCallWhenStatusesListIsEmptyOrNull() {
        UUID residentUuid = UUID.randomUUID();
        DormitoryId dormitoryId = createDormitoryId();
        ResidentId residentId = new ResidentId(residentUuid);
        ResidentDto residentDto = createResidentDto(residentId, dormitoryId);
        RoomNumber room1 = new RoomNumber("211");
        LocalDateTime dateTime = LocalDateTime.of(2026, 11, 21, 0, 0);

        when(userProfileRepository.findByResidentId(residentId)).thenReturn(residentDto);
        when(dormitoryRepository.get(dormitoryId)).thenReturn(dormitorySpecification);
        when(dormitorySpecification.slotsRoomSpecification()).thenReturn(slotsRoomSpecification);
        when(slotsRoomSpecification.getRooms()).thenReturn(List.of(room1));

        ReservationByRoomsDTO emptyListResult = service.findReservations(residentUuid, dateTime, List.of());
        ReservationByRoomsDTO nullListResult = service.findReservations(residentUuid, dateTime, null);
        ReservationByRoomsDTO nullElementResult = service.findReservations(
                residentUuid, dateTime, java.util.Collections.singletonList(null)
        );

        assertThat(emptyListResult.rooms().get("211")).isEmpty();
        assertThat(nullListResult.rooms().get("211")).isEmpty();
        assertThat(nullElementResult.rooms().get("211")).isEmpty();
        verifyNoInteractions(reservationRepository);
        verify(userProfileRepository, never()).findByResidentIds(any());
        verify(userProfileRepository, never()).findByStaffIds(any());
    }
}
