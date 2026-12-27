package org.drda.passport.publicsite;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.drda.passport.common.IndiaTime;
import org.drda.passport.dispute.DisputeService;
import org.drda.passport.report.DefectCategory;
import org.drda.passport.report.Severity;
import org.drda.passport.scoring.ScoreCalculator;
import org.drda.passport.scoring.ScoreService;
import org.drda.passport.scoring.ScoringRules;
import org.drda.passport.scoring.WorkFacts;
import org.drda.passport.scoring.WorkScore;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** Pages that anyone can open. They never show a real contractor or score. */
@Controller
public class PublicController {

    private final ScoreCalculator calculator;
    private final ScoreService scores;

    public PublicController(ScoreCalculator calculator, ScoreService scores) {
        this.calculator = calculator;
        this.scores = scores;
    }

    @GetMapping("/")
    public String home(Model model) {
        ScoringRules rules = scores.currentVersion().getRules();
        model.addAttribute("example", example(rules));
        model.addAttribute("minimumWorks", rules.minimumWorks());
        model.addAttribute("daysToDispute", DisputeService.DAYS_TO_DISPUTE);
        return "public/home";
    }

    @GetMapping("/scoring-method")
    public String scoringMethod(Model model) {
        ScoringRules rules = scores.currentVersion().getRules();
        model.addAttribute("rules", rules);
        model.addAttribute("version", scores.currentVersion().getVersionNumber());
        model.addAttribute("example", example(rules));
        return "public/scoring-method";
    }

    @GetMapping("/help")
    public String help() {
        return "public/help";
    }

    /** Tells visitors that nothing here is a real government record. */
    @GetMapping("/about")
    public String about() {
        return "public/about";
    }

    @GetMapping("/login")
    public String login() {
        return "public/login";
    }

    /** A made-up work, scored by the same code that scores real works. */
    private WorkScore example(ScoringRules rules) {
        LocalDate finished = IndiaTime.today().minusMonths(4);
        WorkFacts work = new WorkFacts(0L, "Panchayat road, example", new BigDecimal("2000000"), 200, finished,
                false, false, true, null,
                List.of(new WorkFacts.Delay(0L, finished, 30, "Labour shortage")),
                List.of(new WorkFacts.DefectFound(0L, DefectCategory.WORKMANSHIP, Severity.MAJOR, false)),
                List.of(new WorkFacts.Extension(0L, 30, "Labour shortage")),
                List.of(new WorkFacts.Penalty(0L, new BigDecimal("20000"), "Late finish")));
        return calculator.scoreWork(work, rules, IndiaTime.today());
    }
}
