package org.drda.passport.ai;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

class DefectSuggesterTest {

    @Test
    void withoutAKeyItIsOffAndNothingIsSent() {
        DefectSuggester suggester = new DefectSuggester("");

        assertThat(suggester.isAvailable()).isFalse();
        assertThat(suggester.suggest("Cracks in the wall", List.of())).isEmpty();
    }

    @Test
    void personalDetailsAreRemovedBeforeSending() {
        String text = DefectSuggester.removePersonalDetails(
                "Met Mr. Kumar Raja and T. Selvam. Call 98765 43210 or a.b@example.com. Crack is 12 mm wide.",
                List.of("T. Selvam"));

        assertThat(text).doesNotContain("Kumar", "Raja", "Selvam", "98765", "example.com")
                .contains("Crack is 12 mm wide.");
    }
}
