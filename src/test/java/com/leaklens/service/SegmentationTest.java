package com.leaklens.service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SegmentationTest {

    @Test
    void singleParagraphIsOneSegment() {
        assertThat(LeakLensService.segments("Find the derivative of x^2 + 3x")).containsExactly("Find the derivative of x^2 + 3x");
    }

    @Test
    void blankLinesSplitAndWholeMessageIsAppended() {
        String msg = "first question here\n\nsecond question here";
        List<String> segs = LeakLensService.segments(msg);
        assertThat(segs).containsExactly("first question here", "second question here", msg);
    }

    @Test
    void numberedQuestionsSplitWithoutBlankLines() {
        String msg = "paper leaked\n1. what is velocity\n2) define momentum\nQ3. state Ohm's law";
        assertThat(LeakLensService.segments(msg))
                .contains("paper leaked", "1. what is velocity", "2) define momentum", "Q3. state Ohm's law");
    }

    @Test
    void whitespaceOnlySegmentsAreDropped() {
        assertThat(LeakLensService.segments("alpha\n\n   \n\nbeta")).doesNotContain("", "   ");
    }

    @Test
    void segmentCountIsCappedButWholeMessageIsKept() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 1000; i++) {
            sb.append("question number ").append(i).append("\n\n");
        }
        String msg = sb.toString();
        List<String> segs = LeakLensService.segments(msg);
        assertThat(segs).hasSize(LeakLensService.MAX_SEGMENTS + 1);
        assertThat(segs.get(segs.size() - 1)).isEqualTo(msg);
    }
}
