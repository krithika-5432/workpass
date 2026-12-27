package org.drda.passport.summary;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

class CsvWriterTest {

    @Test
    void quotesTextAndStopsFormulas() {
        SummaryTable table = new SummaryTable("t", "T", "", List.of("Name", "Value"), Set.of(),
                List.of(List.of("A \"good\" road, long", "=1+1"), List.of("Plain", "-5")));

        assertThat(CsvWriter.write(table)).isEqualTo("\uFEFF\"Name\",\"Value\"\r\n"
                + "\"A \"\"good\"\" road, long\",\"'=1+1\"\r\n"
                + "\"Plain\",\"'-5\"\r\n");
    }
}
