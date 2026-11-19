package com.bosskin;

import com.bosskin.core.FaceMatcher;
import com.bosskin.core.SecretBox;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/** So khớp khuôn mặt (hàm thuần, không cần Docker). */
class FaceMatcherTest {

    private static double[] vec(long seed) {
        Random r = new Random(seed);
        double[] v = new double[FaceMatcher.DIM];
        for (int i = 0; i < v.length; i++) v[i] = r.nextGaussian() * 0.1;
        return v;
    }

    @Test
    void validRejectsBadVectors() {
        assertTrue(FaceMatcher.isValid(vec(1)));
        assertFalse(FaceMatcher.isValid(null));
        assertFalse(FaceMatcher.isValid(new double[127]));
        assertFalse(FaceMatcher.isValid(new double[FaceMatcher.DIM]));          // toàn 0
        double[] nan = vec(2); nan[5] = Double.NaN;
        assertFalse(FaceMatcher.isValid(nan));
        double[] big = vec(3); big[0] = 50;
        assertFalse(FaceMatcher.isValid(big));
    }

    @Test
    void distanceAndEvaluate() {
        double[] a = vec(1);
        assertEquals(0.0, FaceMatcher.distance(a, a.clone()), 1e-12);
        double[] b = a.clone();
        b[0] += 0.3;
        assertEquals(0.3, FaceMatcher.distance(a, b), 1e-9);
        assertEquals(FaceMatcher.Result.MATCH, FaceMatcher.evaluate(0.3, 0.5));
        assertEquals(FaceMatcher.Result.MATCH, FaceMatcher.evaluate(0.5, 0.5));
        assertEquals(FaceMatcher.Result.MISMATCH, FaceMatcher.evaluate(0.51, 0.5));
        assertThrows(IllegalArgumentException.class, () -> FaceMatcher.distance(a, new double[3]));
    }

    @Test
    void differentPeopleFarSamePersonNear() {
        double[] me = vec(1);
        double[] meAgain = me.clone();
        for (int i = 0; i < meAgain.length; i++) meAgain[i] += 0.005;      // nhiễu nhỏ giữa hai lần chụp
        assertEquals(FaceMatcher.Result.MATCH, FaceMatcher.evaluate(FaceMatcher.distance(me, meAgain), 0.5));
        assertEquals(FaceMatcher.Result.MISMATCH, FaceMatcher.evaluate(FaceMatcher.distance(me, vec(99)), 0.5));
    }

    @Test
    void thresholdRange() {
        assertTrue(FaceMatcher.thresholdValid(0.30));
        assertTrue(FaceMatcher.thresholdValid(0.80));
        assertFalse(FaceMatcher.thresholdValid(0.29));
        assertFalse(FaceMatcher.thresholdValid(0.81));
    }

    @Test
    void serializeRoundTripAndEncryption() {
        double[] v = vec(7);
        assertArrayEquals(v, FaceMatcher.parse(FaceMatcher.serialize(v)), 0.0);
        assertNull(FaceMatcher.parse("1,2,3"));
        assertNull(FaceMatcher.parse(null));
        assertNull(FaceMatcher.parse("a,b"));

        String key = "0123456789abcdef0123456789abcdef";
        String boxed = SecretBox.encrypt(FaceMatcher.serialize(v), key, "face");
        assertFalse(boxed.contains(","), "bản mã không được lộ vector");
        assertArrayEquals(v, FaceMatcher.parse(SecretBox.decrypt(boxed, key, "face")), 0.0);
        assertNull(SecretBox.decrypt(boxed, "fedcba9876543210fedcba9876543210", "face"), "sai khoá thì không giải mã được");
        assertNull(SecretBox.decrypt(boxed, key, "other"), "sai nhãn mục đích thì không giải mã được");
    }
}
