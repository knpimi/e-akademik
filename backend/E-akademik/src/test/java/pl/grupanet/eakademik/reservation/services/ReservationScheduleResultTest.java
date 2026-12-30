package pl.grupanet.eakademik.reservation.services;

import org.commons.RoomNumber;
import org.commons.time.TimeSlot;
import org.junit.jupiter.api.Test;
import pl.grupanet.eakademik.reservation.dto.ReservationStatus;
import pl.grupanet.eakademik.reservation.services.dto.ReservationByDateDTO;
import pl.grupanet.eakademik.reservation.services.dto.ReservationByRoomsDTO;
import pl.grupanet.eakademik.reservation.services.dto.ReservationDTO;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReservationScheduleResultTest {

    private ReservationDTO sampleDto(String room, int slot) {
        return new ReservationDTO(
                room,
                new TimeSlot(LocalTime.of(8, 0), LocalTime.of(10, 0)),
                slot,
                ReservationStatus.OPEN,
                List.of(),
                null
        );
    }

    @Test
    void shouldProjectByDateByRoomsAndBySingleRoom() {
        LocalDate day1 = LocalDate.of(2026, 11, 21);
        LocalDate missingDay = LocalDate.of(2026, 11, 22);
        ReservationDTO dto = sampleDto("211", 0);

        HashMap<String, List<ReservationDTO>> rooms = new HashMap<>();
        rooms.put("211", List.of(dto));
        HashMap<LocalDate, ReservationByRoomsDTO> dates = new HashMap<>();
        dates.put(day1, new ReservationByRoomsDTO(rooms));

        ReservationScheduleResult result = new ReservationScheduleResult(dates);

        ReservationByDateDTO byDate = result.toByDateDto();
        assertThat(byDate.dates()).containsOnlyKeys(day1);
        assertThat(result.toByRoomsDto(day1).rooms()).containsEntry("211", List.of(dto));
        assertThat(result.toByRoomsDto(missingDay).rooms()).isEmpty();
        assertThat(result.toRoomReservations(day1, new RoomNumber("211"))).containsExactly(dto);
        assertThat(result.toRoomReservations(day1, new RoomNumber("411"))).isEmpty();
        assertThat(result.toRoomReservations(missingDay, new RoomNumber("211"))).isEmpty();
    }

    @Test
    void shouldBuildEmptyAndEmptyForResults() {
        LocalDate day1 = LocalDate.of(2026, 11, 21);
        RoomNumber room1 = new RoomNumber("211");
        RoomNumber room2 = new RoomNumber("411");

        assertThat(ReservationScheduleResult.empty().toByDateDto().dates()).isEmpty();

        ReservationScheduleResult emptyFor = ReservationScheduleResult.emptyFor(
                Set.of(day1), List.of(room1, room2)
        );
        assertThat(emptyFor.toByRoomsDto(day1).rooms())
                .containsOnlyKeys("211", "411")
                .containsEntry("211", List.of())
                .containsEntry("411", List.of());
    }

    @Test
    void shouldRejectInvalidConstructorEntriesAndNullArguments() {
        LocalDate day = LocalDate.of(2026, 11, 21);

        assertThatThrownBy(() -> new ReservationScheduleResult(null))
                .isInstanceOf(NullPointerException.class);

        HashMap<LocalDate, ReservationByRoomsDTO> nullKeyMap = new HashMap<>();
        nullKeyMap.put(null, new ReservationByRoomsDTO(new HashMap<>()));
        assertThatThrownBy(() -> new ReservationScheduleResult(nullKeyMap))
                .isInstanceOf(IllegalArgumentException.class);

        HashMap<LocalDate, ReservationByRoomsDTO> nullValueMap = new HashMap<>();
        nullValueMap.put(day, null);
        assertThatThrownBy(() -> new ReservationScheduleResult(nullValueMap))
                .isInstanceOf(IllegalArgumentException.class);

        HashMap<LocalDate, ReservationByRoomsDTO> nullRoomsMap = new HashMap<>();
        nullRoomsMap.put(day, new ReservationByRoomsDTO(null));
        assertThatThrownBy(() -> new ReservationScheduleResult(nullRoomsMap))
                .isInstanceOf(IllegalArgumentException.class);

        HashMap<String, List<ReservationDTO>> blankRoomKey = new HashMap<>();
        blankRoomKey.put("   ", List.of());
        HashMap<LocalDate, ReservationByRoomsDTO> withBlankRoom = new HashMap<>();
        withBlankRoom.put(day, new ReservationByRoomsDTO(blankRoomKey));
        assertThatThrownBy(() -> new ReservationScheduleResult(withBlankRoom))
                .isInstanceOf(IllegalArgumentException.class);

        HashMap<String, List<ReservationDTO>> nullListMap = new HashMap<>();
        nullListMap.put("211", null);
        HashMap<LocalDate, ReservationByRoomsDTO> withNullList = new HashMap<>();
        withNullList.put(day, new ReservationByRoomsDTO(nullListMap));
        assertThatThrownBy(() -> new ReservationScheduleResult(withNullList))
                .isInstanceOf(IllegalArgumentException.class);

        HashMap<String, List<ReservationDTO>> listWithNull = new HashMap<>();
        listWithNull.put("211", Collections.singletonList(null));
        HashMap<LocalDate, ReservationByRoomsDTO> withNullElement = new HashMap<>();
        withNullElement.put(day, new ReservationByRoomsDTO(listWithNull));
        assertThatThrownBy(() -> new ReservationScheduleResult(withNullElement))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRejectNullArgumentsInEmptyForAndProjections() {
        LocalDate day = LocalDate.of(2026, 11, 21);
        ReservationScheduleResult empty = ReservationScheduleResult.empty();

        assertThatThrownBy(() -> ReservationScheduleResult.emptyFor(null, List.of()))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> ReservationScheduleResult.emptyFor(Set.of(), null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> ReservationScheduleResult.emptyFor(Collections.singleton(null), List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ReservationScheduleResult.emptyFor(Set.of(day), Collections.singletonList(null)))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> empty.toByRoomsDto(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> empty.toRoomReservations(null, new RoomNumber("211")))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> empty.toRoomReservations(day, null))
                .isInstanceOf(NullPointerException.class);
    }
}
