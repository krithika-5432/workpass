package org.drda.passport.risk;

import java.util.List;

/** One pattern that an official should look at, with the records that show it. It never changes a score. */
public record RiskAlert(AlertKind kind, String key, String sentence, List<Source> sources) {

    /** Where to look: a record or a work. */
    public record Source(String label, String href) {

        static Source record(Long id, String label) {
            return new Source(label, "/reports/" + id);
        }

        static Source work(Long id, String title) {
            return new Source(title, "/works/" + id);
        }
    }

    /**
     * The key changes when the pattern grows, so an alert that was already
     * reviewed opens again when a new record is added to it.
     */
    static RiskAlert of(AlertKind kind, Object about, String sentence, List<Source> sources) {
        return new RiskAlert(kind, kind.name() + ":" + about + ":" + sources.size(), sentence, sources);
    }
}
