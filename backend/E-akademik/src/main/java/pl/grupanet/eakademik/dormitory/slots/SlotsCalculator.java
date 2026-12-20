package pl.grupanet.eakademik.dormitory.slots;

import lombok.NonNull;
import org.commons.SlotNumber;
import org.commons.time.TimeSlot;

import java.time.Duration;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class SlotsCalculator {
    private final TimeSlot timeSlot;
    private final Duration slotDuration;
    private final Duration breakDuration;

    public SlotsCalculator() {
        this(new TimeSlot(LocalTime.of(1, 0), LocalTime.of(1, 1))
                , Duration.ofMinutes(10),
                Duration.ofMinutes(10));
    }

    public SlotsCalculator(@NonNull final TimeSlot timeSlot,
                           @NonNull final Duration slotDuration,
                           @NonNull final Duration breakDuration) {
        this.timeSlot = timeSlot;
        this.slotDuration = slotDuration;
        this.breakDuration = breakDuration;
    }

    public List<SlotNumber> generateSlotIds() {
        List<SlotNumber> slotIds = new ArrayList<>();

        Duration totalDuration = Duration.between(timeSlot.startTime(), timeSlot.endTime());
        Duration stepDuration = slotDuration.plus(breakDuration);

        if (totalDuration.isZero() || totalDuration.isNegative()
                || slotDuration.isZero() || slotDuration.isNegative()
                || stepDuration.isZero() || stepDuration.isNegative()) {
            return slotIds;
        }

        int slotIndex = 0;
        Duration currentOffset = Duration.ZERO;

        while (currentOffset.plus(slotDuration).compareTo(totalDuration) <= 0) {
            slotIds.add(new SlotNumber(slotIndex));
            currentOffset = currentOffset.plus(stepDuration);
            slotIndex++;
        }

        return slotIds;
    }

    public TimeSlot calculateSlotHoursById(@NonNull SlotNumber slotNumber) {
        List<SlotNumber> slotIds = generateSlotIds();
        if (slotIds.isEmpty()) return null;

        int index = slotNumber.getNumberAsInt();
        if (index >= slotIds.size()) {
            throw new IllegalArgumentException(
                    "Slot number " + index + " is out of range. Maximum allowed slot number is " + (slotIds.size() - 1)
            );
        }

        Duration stepDuration = slotDuration.plus(breakDuration);
        Duration offset = stepDuration.multipliedBy(index);

        LocalTime calculatedStart = timeSlot.startTime().plus(offset);
        LocalTime calculatedEnd = calculatedStart.plus(slotDuration);

        return new TimeSlot(calculatedStart, calculatedEnd);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        SlotsCalculator that = (SlotsCalculator) o;
        return Objects.equals(timeSlot, that.timeSlot) && Objects.equals(slotDuration, that.slotDuration) && Objects.equals(breakDuration, that.breakDuration);
    }

    @Override
    public int hashCode() {
        return Objects.hash(timeSlot, slotDuration, breakDuration);
    }
}