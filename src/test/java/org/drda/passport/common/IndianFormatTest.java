package org.drda.passport.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class IndianFormatTest {

    private final IndianFormat format = new IndianFormat();

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            0           | Rs 0
            950         | Rs 950
            1000        | Rs 1,000
            99999       | Rs 99,999
            100000      | Rs 1,00,000
            1250000     | Rs 12,50,000
            123456789   | Rs 12,34,56,789
            1500.5      | Rs 1,500.50
            999.999     | Rs 1,000
            -250000     | -Rs 2,50,000
            """)
    void writesMoneyInIndianFormat(BigDecimal amount, String expected) {
        assertThat(format.money(amount)).isEqualTo(expected);
    }

    @Test
    void writesDateWithShortMonth() {
        assertThat(format.date(LocalDate.of(2027, 3, 5))).isEqualTo("05 Mar 2027");
        assertThat(format.date(LocalDate.of(2026, 9, 30))).isEqualTo("30 Sep 2026");
    }
}
