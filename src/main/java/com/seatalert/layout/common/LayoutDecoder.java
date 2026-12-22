package com.seatalert.layout.common;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/** Compatibility with the reference implementation. Status meanings are unverified. */
public final class LayoutDecoder {
    private LayoutDecoder() {}

    public record Seat(String row, String number, String label, String rawStatus,
                       String rawCode, String interpretation) {}
    public record Decoded(String decodedText, List<Seat> seats) {}

    public static Decoded decode(String encoded) throws GeneralSecurityException {
        byte[] key = java.util.Arrays.copyOf(
                "kYp3s6v9y$B&E)H+MbQeThWmZq4t7w!z".getBytes(StandardCharsets.UTF_8), 32);
        Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
        cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new IvParameterSpec(new byte[16]));
        String decoded = new String(cipher.doFinal(Base64.getDecoder().decode(encoded)), StandardCharsets.UTF_8);

        int separator = decoded.indexOf("||");
        if (separator < 0) throw new IllegalArgumentException("Unrecognized decoded layout");
        List<Seat> seats = new ArrayList<>();
        // rows are separated by '|'
        for (String rowBlob : decoded.substring(separator + 2).split("\\|")) {
            String[] columns = rowBlob.split(":", -1);
            if (columns.length < 3) continue;
            String row = columns[1].trim().toUpperCase(java.util.Locale.ROOT);
            if (row.isEmpty() || row.equals("-")) continue;
            for (int i = 2; i < columns.length; i++) {
                String[] pieces = columns[i].split("\\+", -1);
                String code = pieces[0];
                if (code.length() < 2) continue;
                String status = code.substring(1, 2);
                String number = pieces.length > 1 ? pieces[1] : code.substring(2);
                if (!number.matches("[0-9]+")) continue;
                number = number.replaceFirst("^0+(?!$)", "");
                String label = number.equals("0") ? null : row + number;
                String interpretation = status.equals("1") || status.equals("4")
                        ? "AVAILABLE_BY_REFERENCE" : "OTHER_UNVERIFIED";
                seats.add(new Seat(row, number, label, status, code, interpretation));
            }
        }
        if (seats.stream().noneMatch(s -> s.label() != null)) {
            throw new IllegalArgumentException("No numbered seats found in decoded layout");
        }
        return new Decoded(decoded, List.copyOf(seats));
    }
}
