package org.drda.passport.analytics;

import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class AnalyticsController {

    private final BlockAnalytics analytics;

    public AnalyticsController(BlockAnalytics analytics) {
        this.analytics = analytics;
    }

    @GetMapping("/analytics")
    public String show(Model model) {
        List<BlockFigures> blocks = analytics.compare();
        // A block without a score has no bar. The table under the charts says so in words.
        List<BlockFigures> scored = blocks.stream().filter(block -> block.averageScore() != null).toList();
        model.addAttribute("blocks", blocks);
        model.addAttribute("scoreLabels", joined(scored, BlockFigures::name));
        model.addAttribute("scoreValues", joined(scored, BlockFigures::averageScore));
        model.addAttribute("delayLabels", joined(blocks, BlockFigures::name));
        model.addAttribute("delayValues", joined(blocks, BlockFigures::delayDays));
        return "analytics/blocks";
    }

    // charts.js reads the numbers of a chart as "a|b|c".
    private static String joined(List<BlockFigures> blocks, Function<BlockFigures, Object> value) {
        return blocks.stream().map(value).map(String::valueOf).collect(Collectors.joining("|"));
    }
}
