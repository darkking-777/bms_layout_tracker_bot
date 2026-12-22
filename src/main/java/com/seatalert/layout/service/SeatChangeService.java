package com.seatalert.layout.service;

import com.seatalert.layout.common.ShowReference;
import org.springframework.stereotype.Service;

@Service
public class SeatChangeService {
    private final BmsLayoutService layouts;
    private final SeatAvailabilityStore store;

    public SeatChangeService(BmsLayoutService layouts, SeatAvailabilityStore store) {
        this.layouts = layouts;
        this.store = store;
    }

    // Serialize fetching and saving to keep overlapping calls in order.
    public synchronized SeatAvailabilityStore.Change check(ShowReference show, boolean centerOnly) throws Exception {
        return store.update(layouts.fetch(show), centerOnly);
    }

    public synchronized void checkAndNotify(ShowReference show, boolean centerOnly,
            SeatAvailabilityStore.BeforeSave notify) throws Exception {
        store.update(layouts.fetch(show), centerOnly, true, notify);
    }
}