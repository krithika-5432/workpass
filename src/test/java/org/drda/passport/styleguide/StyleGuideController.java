package org.drda.passport.styleguide;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** A reference page for our design. It exists only in the demo profile. */
@Controller
@Profile("demo & !public")
public class StyleGuideController {

    record ExampleWork(String title, String block, BigDecimal value, LocalDate dueDate,
                       String status, String statusStyle) {
    }

    record ExampleScorePart(String name, int value, int weight, BigDecimal points) {
    }

    @GetMapping("/style-guide")
    public String show(Model model) {
        model.addAttribute("works", List.of(
                new ExampleWork("Check dam near Keelur tank", "Melur", new BigDecimal("1250000"),
                        LocalDate.of(2027, 3, 5), "In progress", "status-neutral"),
                new ExampleWork("Panchayat road, 1.2 km", "Vadipatti", new BigDecimal("5840000"),
                        LocalDate.of(2026, 8, 14), "Completed", "status-success"),
                new ExampleWork("Anganwadi building repair", "Usilampatti", new BigDecimal("745500"),
                        LocalDate.of(2026, 11, 30), "Overdue", "status-danger")));

        model.addAttribute("scoreParts", List.of(
                new ExampleScorePart("Time", 70, 30, new BigDecimal("21.0")),
                new ExampleScorePart("Quality", 85, 30, new BigDecimal("25.5")),
                new ExampleScorePart("Completion", 100, 20, new BigDecimal("20.0")),
                new ExampleScorePart("Extensions", 75, 10, new BigDecimal("7.5")),
                new ExampleScorePart("Penalties", 90, 10, new BigDecimal("9.0"))));
        return "styleguide/index";
    }
}
