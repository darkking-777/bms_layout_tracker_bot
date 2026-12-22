package com.seatalert.layout.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.seatalert.layout.common.LayoutDecoder;
import com.seatalert.layout.common.ShowReference;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class BmsLayoutService {
    private static final URI ENDPOINT = URI.create("https://services-in.bookmyshow.com/doTrans.aspx");
    private static final String USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/130 Safari/537.36";
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NEVER).build();
    private final ObjectMapper mapper;

    public BmsLayoutService(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    public record LayoutResult(ShowReference show, Instant checkedAt, int numberedSeats,
                               long availableByReference, LayoutDecoder.Decoded layout) {}

    public LayoutResult fetch(ShowReference show) throws Exception {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("strCommand", "GETSEATLAYOUT");
        fields.put("strAppCode", "WEB");
        fields.put("strVenueCode", show.venue());
        fields.put("lngTransactionIdentifier", "0");
        fields.put("strParam1", show.session());
        fields.put("strParam2", "WEB");
        fields.put("strParam3", "");
        fields.put("strParam4", "");
        fields.put("strParam5", "Y");
        for (int i = 6; i <= 10; i++) fields.put("strParam" + i, "");
        fields.put("strFormat", "json");
        String form = fields.entrySet().stream().map(e -> encode(e.getKey()) + "=" + encode(e.getValue()))
                .collect(Collectors.joining("&"));
        HttpRequest request = HttpRequest.newBuilder(ENDPOINT).timeout(Duration.ofSeconds(20))
                .header("User-Agent", USER_AGENT)
                .header("Referer", show.url())
                .header("Origin", "https://in.bookmyshow.com")
                .header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                .header("Accept", "application/json, text/plain, */*")
                .POST(HttpRequest.BodyPublishers.ofString(form)).build();
        HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
        try (InputStream body = response.body()) {
            if (response.statusCode() != 200) {
                throw new IllegalStateException("BMS returned HTTP " + response.statusCode());
            }
            byte[] bytes = body.readNBytes(2_000_001);
            if (bytes.length > 2_000_000) throw new IllegalStateException("BMS response exceeded size limit");
            JsonNode data = mapper.readTree(bytes).path("BookMyShow");
            if (!"true".equalsIgnoreCase(data.path("blnSuccess").asText()) || !data.path("strData").isTextual()) {
                throw new IllegalStateException("BMS did not return a successful layout");
            }
            LayoutDecoder.Decoded decoded = LayoutDecoder.decode(data.path("strData").asText());
            long numbered = decoded.seats().stream().filter(s -> s.label() != null).count();
            long available = decoded.seats().stream().filter(s -> s.label() != null
                    && s.interpretation().equals("AVAILABLE_BY_REFERENCE")).count();
            return new LayoutResult(show, Instant.now(), (int) numbered, available, decoded);
        }
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
