package com.seatalert.layout.common;

import java.net.URI;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public record ShowReference(String url, String event, String venue, String session, String date) {
    private static final Pattern PATH = Pattern.compile(
            "/movies/[A-Za-z0-9_-]+/seat-layout/([A-Za-z0-9_-]+)/([A-Za-z0-9_-]+)/([0-9]+)/([0-9]{8})/?");

    public static ShowReference parse(String value) {
        URI uri;
        try {
            uri = URI.create(value);
        } catch (RuntimeException ex) {
            throw new IllegalArgumentException("Invalid show URL");
        }
        if (!"https".equalsIgnoreCase(uri.getScheme())
                || !"in.bookmyshow.com".equalsIgnoreCase(uri.getHost())
                || uri.getPort() != -1 || uri.getUserInfo() != null
                || uri.getQuery() != null || uri.getFragment() != null) {
            throw new IllegalArgumentException("Expected an HTTPS in.bookmyshow.com seat-layout URL");
        }
        Matcher match = PATH.matcher(uri.getPath());
        if (!match.matches()) throw new IllegalArgumentException("Unrecognized seat-layout URL path");
        return new ShowReference(value, match.group(1), match.group(2), match.group(3), match.group(4));
    }
}
