package com.seatalert.layout.service;

import com.seatalert.layout.common.ShowReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

@Component
public class SeatSchedulers {
    private static final Logger log = LoggerFactory.getLogger(SeatSchedulers.class);
    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private final SeatChangeService changes;
    private final TelegramNotifier telegram;
    private final String showUrl, venueName, showTime;

    public SeatSchedulers(SeatChangeService changes, TelegramNotifier telegram,
            @Value("${bms.show-url}") String showUrl,
            @Value("${bms.venue-name:}") String venueName,
            @Value("${bms.show-time:}") String showTime) {
        this.changes = changes;
        this.telegram = telegram;
        this.showUrl = showUrl;
        this.venueName = venueName;
        this.showTime = showTime;
    }

    @Scheduled(fixedDelayString = "${bms.scheduler.delay-ms:180000}",
               initialDelayString = "${bms.scheduler.center-initial-delay-ms:0}")
    public void center() { poll(true); }

    @Scheduled(fixedDelayString = "${bms.scheduler.delay-ms:180000}",
               initialDelayString = "${bms.scheduler.all-initial-delay-ms:0}")
    public void all() { poll(false); }

    private void poll(boolean center) {
        if (!telegram.configured()) {
            log.warn("Seat scheduler skipped because Telegram credentials are missing");
            return;
        }
        try {
            changes.checkAndNotify(ShowReference.parse(showUrl), center, change -> {
                if (change.newlyAvailableSeats().isEmpty()) return;
                String date = LocalDate.parse(change.show().date(), DateTimeFormatter.BASIC_ISO_DATE)
                        .format(DateTimeFormatter.ofPattern("dd MMM uuuu", Locale.ENGLISH));
                String venue = venueName.isBlank() ? change.show().venue() : venueName;
                String title = center ? "🎯 Center seats opened" : "🎟️ Seats opened";
                String time = showTime.isBlank() ? "Not configured" : showTime + " IST";
                String message = title + "\n\nVenue: " + venue + "\nShow date: " + date
                        + "\nShow time: " + time + "\nNew seats: " + String.join(", ", change.newlyAvailableSeats())
                        + "\nChecked: " + change.checkedAt().atZone(IST).format(DateTimeFormatter.ofPattern("dd MMM HH:mm 'IST'", Locale.ENGLISH))
                        + "\n" + change.show().url();
                telegram.send(message);
            });
        } catch (Exception ex) {
            log.warn("{} seat check failed ({})", center ? "Center" : "All", ex.getClass().getSimpleName());
        }
    }
}