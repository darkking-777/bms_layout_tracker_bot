package com.seatalert.layout.controller;

import com.seatalert.layout.service.SeatChangeService;
import com.seatalert.layout.common.ShowReference;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/bms")
public class LayoutController {
    private final SeatChangeService service;
    private final String defaultUrl;

    public LayoutController(SeatChangeService service, @Value("${bms.show-url}") String defaultUrl) {
        this.service = service;
        this.defaultUrl = defaultUrl;
    }

    public record LayoutRequest(String showUrl) {}

    @GetMapping({"/seat-layout", "/seat-layout/center"})
    public ResponseEntity<?> getDefault() {
        return fetch(defaultUrl, true);
    }

    @PostMapping({"/seat-layout", "/seat-layout/center"})
    public ResponseEntity<?> getShow(@RequestBody LayoutRequest request) {
        return fetch(request.showUrl(), true);
    }

    @GetMapping("/seat-layout/all")
    public ResponseEntity<?> getAll() {
        return fetch(defaultUrl, false);
    }

    @PostMapping("/seat-layout/all")
    public ResponseEntity<?> postAll(@RequestBody LayoutRequest request) {
        return fetch(request.showUrl(), false);
    }

    private ResponseEntity<?> fetch(String url, boolean centerOnly) {
        ShowReference show;
        try {
            show = ShowReference.parse(url);
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        }
        try {
            return ResponseEntity.ok(service.check(show, centerOnly));
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error", "BMS request interrupted"));
        } catch (Exception ex) {
            String message = ex instanceof IllegalStateException ? ex.getMessage()
                    : "BMS request, decoding or state persistence failed";
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error", message));
        }
    }
}
