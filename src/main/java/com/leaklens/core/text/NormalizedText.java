package com.leaklens.core.text;

import java.util.List;
import java.util.Set;

/**
 * Output of {@link TextNormalizer}.
 *
 * @param surface  folded, lower-cased content words (stopwords removed)
 * @param keys     phonetic keys of {@code surface}, same order
 * @param numbers  numeric tokens ("20", "0.001") found in the text
 */
public record NormalizedText(List<String> surface, List<String> keys, Set<String> numbers) {

    public String canonical() {
        return String.join(" ", keys);
    }

    public boolean isEmpty() {
        return keys.isEmpty() && numbers.isEmpty();
    }
}
