package org.drda.passport.scoring;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Validation;
import jakarta.validation.Validator;

import org.junit.jupiter.api.Test;

class ScoringRulesTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void theFirstVersionIsValid() {
        assertThat(validator.validate(TestRules.firstVersion())).isEmpty();
    }

    @Test
    void weightsMustTotalOneHundred() {
        assertThat(validator.validate(TestRules.withWeights("40", "30", "20", "10", "10")))
                .extracting(problem -> problem.getMessage())
                .containsExactly("The five weights must total 100.");
    }
}
