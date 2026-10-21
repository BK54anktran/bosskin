package com.bosskin.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TimeTextTest {

    @Test
    void normalizesCommonInputs() {
        assertThat(TimeText.normalize("7")).isEqualTo("07:00");
        assertThat(TimeText.normalize("17")).isEqualTo("17:00");
        assertThat(TimeText.normalize(" 7h ")).isEqualTo("07:00");
        assertThat(TimeText.normalize("7:00")).isEqualTo("07:00");
        assertThat(TimeText.normalize("07:00")).isEqualTo("07:00");
        assertThat(TimeText.normalize("7:5")).isEqualTo("07:05");
        assertThat(TimeText.normalize("17h30")).isEqualTo("17:30");
        assertThat(TimeText.normalize("7.30")).isEqualTo("07:30");
        assertThat(TimeText.normalize("7:00:30")).isEqualTo("07:00");
    }

    @Test
    void keepsInvalidOrBlankAsIs() {
        assertThat(TimeText.normalize("24")).isEqualTo("24");
        assertThat(TimeText.normalize("12:60")).isEqualTo("12:60");
        assertThat(TimeText.normalize("abc")).isEqualTo("abc");
        assertThat(TimeText.normalize("")).isEqualTo("");
        assertThat(TimeText.normalize(null)).isNull();
    }
}
