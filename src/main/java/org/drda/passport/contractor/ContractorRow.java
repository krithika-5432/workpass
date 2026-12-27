package org.drda.passport.contractor;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.drda.passport.scoring.Grade;

/** One line of the contractor list. */
public record ContractorRow(Long id, String name, String nameTamil, String registrationNumber,
                            String contractorClass, long finishedWorks, BigDecimal score, Grade grade,
                            Boolean abandonmentFlag, Boolean delayFlag, Boolean defectFlag) {

    public String flags() {
        List<String> words = new ArrayList<>();
        if (Boolean.TRUE.equals(abandonmentFlag)) {
            words.add("Abandoned work");
        }
        if (Boolean.TRUE.equals(delayFlag)) {
            words.add("Repeated delays");
        }
        if (Boolean.TRUE.equals(defectFlag)) {
            words.add("Repeated defects");
        }
        return String.join(", ", words);
    }
}
