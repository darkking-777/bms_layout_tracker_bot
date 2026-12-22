package com.seatalert.layout.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.seatalert.layout.common.ShowReference;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.io.IOException;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;

@Component
public class SeatAvailabilityStore {
    public record State(int version, Map<String, List<String>> watches) {}
    public record Change(ShowReference show, Instant checkedAt, boolean firstCheck,
                         List<String> newlyAvailableSeats, List<String> availableSeats, int availableSeatCount, int preferredAvailableSeatCount) {}
    private final ObjectMapper mapper;
    private final CenterSeatFilter centerFilter;
    private final Path stateFile;

    public SeatAvailabilityStore(ObjectMapper mapper, CenterSeatFilter centerFilter,
            @Value("${bms.state-file:./data/state.json}") String stateFile) {
        this.mapper = mapper;
        this.centerFilter = centerFilter;
        this.stateFile = Path.of(stateFile).toAbsolutePath().normalize();
    }

    @FunctionalInterface
    public interface BeforeSave { void accept(Change change) throws Exception; }

    public synchronized Change update(BmsLayoutService.LayoutResult layout, boolean centerOnly) throws IOException {
        try {
            return update(layout, centerOnly, false, change -> {});
        } catch (IOException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IOException(ex);
        }
    }

    public synchronized Change update(BmsLayoutService.LayoutResult layout, boolean centerOnly,
            boolean scheduled, BeforeSave beforeSave) throws Exception {
        State state = load();
        ShowReference show = layout.show();
        String key = String.join("|", show.event(), show.venue(), show.session(), show.date()) + (centerOnly ? "|center" : "|all") + (scheduled ? "|telegram" : "");
        List<String> current = layout.layout().seats().stream()
                .filter(s -> s.label() != null && "AVAILABLE_BY_REFERENCE".equals(s.interpretation()))
                .map(s -> s.label()).distinct().sorted().toList();
        Set<String> preferred = centerOnly ? centerFilter.select(layout.layout()) : new HashSet<>(current);
        int preferredCount = (int) current.stream().filter(preferred::contains).count();
        boolean first = !state.watches().containsKey(key);
        Set<String> previous = new HashSet<>(state.watches().getOrDefault(key, List.of()));
        List<String> opened = current.stream().filter(preferred::contains).filter(s -> !previous.contains(s)).toList();
        Map<String, List<String>> watches = new LinkedHashMap<>(state.watches());
        watches.put(key, current);

        Change change = new Change(show, layout.checkedAt(), first, opened,
                current.stream().filter(preferred::contains).toList(), current.size(), preferredCount);
        beforeSave.accept(change);
        save(new State(1, watches));
        return change;
    }

    private State load() throws IOException {
        if (!Files.exists(stateFile)) return new State(1, new LinkedHashMap<>());
        State state = mapper.readValue(stateFile.toFile(), State.class);
        if (state == null || state.version() != 1 || state.watches() == null
                || state.watches().entrySet().stream().anyMatch(e -> e.getKey() == null
                || e.getValue() == null || e.getValue().stream().anyMatch(Objects::isNull))) {
            throw new IOException("Invalid seat state file");
        }
        return state;
    }

    private void save(State state) throws IOException {
        Files.createDirectories(stateFile.getParent());
        Path temporary = Files.createTempFile(stateFile.getParent(), "seat-state-", ".tmp");
        try {
            mapper.writerWithDefaultPrettyPrinter().writeValue(temporary.toFile(), state);
            try {
                Files.move(temporary, stateFile, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(temporary, stateFile, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}