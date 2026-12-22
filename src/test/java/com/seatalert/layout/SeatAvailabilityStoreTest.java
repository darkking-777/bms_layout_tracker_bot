package com.seatalert.layout;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.seatalert.layout.common.LayoutDecoder;
import com.seatalert.layout.common.ShowReference;
import com.seatalert.layout.service.BmsLayoutService.LayoutResult;
import com.seatalert.layout.service.SeatAvailabilityStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class SeatAvailabilityStoreTest {
    @TempDir Path directory;

    private LayoutResult layout(String session, String... available) {
        var show = ShowReference.parse("https://in.bookmyshow.com/movies/HYD/seat-layout/ET00526336/ALUC/"
                + session + "/20261220");
        var seats = java.util.Arrays.stream(available)
                .map(label -> new LayoutDecoder.Seat("G", label.substring(1), label, "1", "a1", "AVAILABLE_BY_REFERENCE"))
                .toList();
        return new LayoutResult(show, Instant.now(), seats.size(), seats.size(),
                new LayoutDecoder.Decoded("synthetic", seats));
    }

    @Test
    void returnsOnlyNewSeatsAndReplacesPreviousList() throws Exception {
        var store = new SeatAvailabilityStore(new ObjectMapper(), new com.seatalert.layout.service.CenterSeatFilter(false, 3, 4), directory.resolve("state.json").toString());
        var first = store.update(layout("8032", "G12", "G13"), false);
        assertTrue(first.firstCheck());
        assertEquals(List.of("G12", "G13"), first.newlyAvailableSeats());
        assertEquals(List.of("G14"), store.update(layout("8032", "G13", "G14"), false).newlyAvailableSeats());
        assertTrue(store.update(layout("8032"), false).newlyAvailableSeats().isEmpty());
        assertEquals(List.of("G13"), store.update(layout("8032", "G13"), false).newlyAvailableSeats());
        assertEquals(List.of("G13"), store.update(layout("8031", "G13"), false).newlyAvailableSeats());
    }

    @Test
    void corruptStateIsNotOverwritten() throws Exception {
        Path file = directory.resolve("state.json");
        Files.writeString(file, "invalid json");
        var store = new SeatAvailabilityStore(new ObjectMapper(), new com.seatalert.layout.service.CenterSeatFilter(false, 3, 4), file.toString());
        assertThrows(IOException.class, () -> store.update(layout("8032", "G12"), false));
        assertEquals("invalid json", Files.readString(file));
    }
}