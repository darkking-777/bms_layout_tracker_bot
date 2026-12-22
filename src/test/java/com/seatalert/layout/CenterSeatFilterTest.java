package com.seatalert.layout;

import com.seatalert.layout.common.LayoutDecoder;
import com.seatalert.layout.service.CenterSeatFilter;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class CenterSeatFilterTest {
    private LayoutDecoder.Decoded grid() {
        List<LayoutDecoder.Seat> seats = new ArrayList<>();
        for (String row : List.of("A", "B", "C", "D", "E")) {
            for (int n = 1; n <= 6; n++) {
                String number = String.valueOf(n);
                seats.add(new LayoutDecoder.Seat(row, number, row + number, "2", "a2", "OTHER_UNVERIFIED"));
            }
        }
        return new LayoutDecoder.Decoded("", seats);
    }

    @Test
    void selectsMiddleRowsAndSeatsFromFullLayout() {
        var selected = new CenterSeatFilter(true, 3, 4).select(grid());
        assertEquals(Set.of("B2", "B3", "B4", "B5", "C2", "C3", "C4", "C5",
                "D2", "D3", "D4", "D5"), selected);
    }

    @Test
    void disabledFilterIncludesAllSeats() {
        assertEquals(30, new CenterSeatFilter(false, 1, 1).select(grid()).size());
    }

    @Test
    void rejectsInvalidConfiguration() {
        assertThrows(IllegalArgumentException.class, () -> new CenterSeatFilter(true, 0, 4));
    }
}