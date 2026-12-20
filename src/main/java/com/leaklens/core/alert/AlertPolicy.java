package com.leaklens.core.alert;

/**
 * Paper-level aggregation. A single matching question can be coincidence (a textbook
 * classic); several questions of the same sealed paper surfacing together is a leak.
 *
 * <ul>
 *   <li>matched &lt; k: no alert ({@link Severity#NONE}, or {@link Severity#WATCH} if any matched)</li>
 *   <li>matched &ge; k and matched/n &ge; 0.5: {@link Severity#CRITICAL}</li>
 *   <li>matched &ge; k and matched/n &ge; 0.25: {@link Severity#HIGH}</li>
 *   <li>otherwise matched &ge; k: {@link Severity#MEDIUM}</li>
 * </ul>
 */
public final class AlertPolicy {

    private AlertPolicy() {
    }

    public static Severity evaluate(int matched, int total, int k) {
        
        if (total <= 0 || k <= 0) {
            throw new IllegalArgumentException("total and k must be positive");
        }
        if (matched < k) {
            return matched > 0 ? Severity.WATCH : Severity.NONE;
        }
        
        double ratio = (double) matched / total;
        if (ratio >= 0.5) {
            return Severity.CRITICAL;
            
        }
        if (ratio >= 0.25) {
            return Severity.HIGH;
        }
        return Severity.MEDIUM;
    }
}
