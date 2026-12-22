package com.seatalert.layout;

import com.seatalert.layout.common.LayoutDecoder;
import com.seatalert.layout.common.ShowReference;
import org.junit.jupiter.api.Test;
import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class LayoutDecoderTest {
    @Test
    void parsesReferenceFormat() throws Exception {
        byte[] key = Arrays.copyOf("kYp3s6v9y$B&E)H+MbQeThWmZq4t7w!z".getBytes(StandardCharsets.UTF_8), 32);
        Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
        cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new IvParameterSpec(new byte[16]));
        String encrypted = Base64.getEncoder().encodeToString(
                cipher.doFinal("header||x:G:a1+12:a4+13:a2+14".getBytes(StandardCharsets.UTF_8)));
        var result = LayoutDecoder.decode(encrypted);
        assertEquals(3, result.seats().size());
        assertEquals("G12", result.seats().get(0).label());
        assertEquals("AVAILABLE_BY_REFERENCE", result.seats().get(1).interpretation());
        assertEquals("OTHER_UNVERIFIED", result.seats().get(2).interpretation());
    }

    @Test
    void extractsShowIdentifiers() {
        var show = ShowReference.parse("https://in.bookmyshow.com/movies/HYD/seat-layout/ET00526336/ALUC/8032/20261220");
        assertEquals("ALUC", show.venue());
        assertEquals("8032", show.session());
        assertThrows(IllegalArgumentException.class, () -> ShowReference.parse("https://example.com/"));
    }
}
