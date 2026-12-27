package org.drda.passport.common;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.springframework.stereotype.Component;

/** Writes money, numbers and dates the same way on every page. */
@Component("indianFormat")
public class IndianFormat {

    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("dd MMM yyyy, h:mm a", Locale.ENGLISH);

    /** 1250000 becomes "Rs 12,50,000". Paise are shown only when there are some. */
    public String money(BigDecimal amount) {
        return rupees(amount);
    }

    public static String rupees(BigDecimal amount) {
        if (amount == null) {
            return "amount not entered";
        }
        BigDecimal rounded = amount.setScale(2, RoundingMode.HALF_UP);
        String[] parts = rounded.abs().toPlainString().split("\\.");

        String sign = rounded.signum() < 0 ? "-" : "";
        String paise = parts[1].equals("00") ? "" : "." + parts[1];
        return sign + "Rs " + groupDigits(parts[0]) + paise;
    }

    /** 83.0 becomes "83" and 72.350 becomes "72.35". */
    public String number(BigDecimal value) {
        BigDecimal rounded = value.setScale(2, RoundingMode.HALF_UP).stripTrailingZeros();
        return rounded.toPlainString();
    }

    /** 5 March 2027 becomes "05 Mar 2027". */
    public String date(LocalDate date) {
        return date == null ? "Not set" : DATE.format(date);
    }

    public String dateTime(LocalDateTime time) {
        return time == null ? "Not set" : DATE_TIME.format(time);
    }

    // Indian grouping keeps the last three digits together, then groups in twos.
    private static String groupDigits(String digits) {
        if (digits.length() <= 3) {
            return digits;
        }
        int split = digits.length() - 3;
        String beforeLastThree = digits.substring(0, split)
                .replaceAll("(?<=\\d)(?=(\\d\\d)+$)", ",");
        return beforeLastThree + "," + digits.substring(split);
    }
}
