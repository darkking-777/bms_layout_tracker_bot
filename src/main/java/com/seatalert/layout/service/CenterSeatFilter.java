package com.seatalert.layout.service;

import com.seatalert.layout.common.LayoutDecoder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.util.*;
import java.util.stream.IntStream;

@Component
public class CenterSeatFilter {
    private final boolean enabled;
    private final int rows;
    private final int seatsPerRow;

    public CenterSeatFilter(@Value("${bms.center-filter.enabled:true}") boolean enabled,
                            @Value("${bms.center-filter.rows:3}") int rows,
                            @Value("${bms.center-filter.seats-per-row:4}") int seatsPerRow) {
        if (rows < 1 || seatsPerRow < 1) throw new IllegalArgumentException("Center filter sizes must be positive");
        this.enabled = enabled;
        this.rows = rows;
        this.seatsPerRow = seatsPerRow;
    }

    // Layout order is used as an approximation of physical position.
    // Include unavailable seats and unnumbered placeholders when locating the center.
    public Set<String> select(LayoutDecoder.Decoded layout) {
        Map<String, List<LayoutDecoder.Seat>> byRow = new LinkedHashMap<>();
        for (var seat : layout.seats()) {
            byRow.computeIfAbsent(seat.row(), ignored -> new ArrayList<>()).add(seat);
        }
        if (!enabled) {
            Set<String> all = new HashSet<>();
            for (var seat : layout.seats()) if (seat.label() != null) all.add(seat.label());
            return all;
        }
        List<List<LayoutDecoder.Seat>> orderedRows = new ArrayList<>(byRow.values());
        Set<String> selected = new HashSet<>();
        for (int rowIndex : nearestIndexes(orderedRows.size(), rows)) {
            var row = orderedRows.get(rowIndex);
            double center = (row.size() - 1) / 2.0;
            IntStream.range(0, row.size()).boxed()
                    .filter(i -> row.get(i).label() != null)
                    .sorted(Comparator.<Integer>comparingDouble(i -> Math.abs(i - center)).thenComparingInt(i -> i))
                    .limit(seatsPerRow)
                    .map(i -> row.get(i).label()).forEach(selected::add);
        }
        return selected;
    }

    private static List<Integer> nearestIndexes(int size, int limit) {
        double center = (size - 1) / 2.0;
        return IntStream.range(0, size).boxed()
                .sorted(Comparator.<Integer>comparingDouble(i -> Math.abs(i - center)).thenComparingInt(i -> i))
                .limit(limit).toList();
    }
}