package com.leaklens.core.text;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ShinglerTest {

    @Test
    void charAndWordShingles() {
        assertThat(Shingler.charShingles("abcde", 4)).containsExactly("c:abcd", "c:bcde");
        assertThat(Shingler.charShingles("ab", 4)).containsExactly("c:ab");
        assertThat(Shingler.wordShingles(List.of("a", "b", "c"), 2)).containsExactly("w2:a_b", "w2:b_c");
    }
}
