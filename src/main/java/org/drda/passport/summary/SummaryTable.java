package org.drda.passport.summary;

import java.util.List;
import java.util.Set;

/** A finished table. The page and the CSV file are both made from it, so they always match. */
public record SummaryTable(String key, String title, String about, List<String> headers,
                           Set<Integer> numberColumns, List<List<String>> rows) {
}
