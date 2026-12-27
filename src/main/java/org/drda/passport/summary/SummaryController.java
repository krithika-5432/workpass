package org.drda.passport.summary;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

import org.drda.passport.block.BlockRepository;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/summaries")
public class SummaryController {

    private static final Map<String, String> NAMES = new LinkedHashMap<>();

    static {
        NAMES.put("delays", "Delays by block");
        NAMES.put("defects", "Repeated defects");
        NAMES.put("abandoned", "Abandoned works");
        NAMES.put("contractors", "Contractor summary");
    }

    private final SummaryService service;
    private final BlockRepository blocks;

    public SummaryController(SummaryService service, BlockRepository blocks) {
        this.service = service;
        this.blocks = blocks;
    }

    @GetMapping
    public String first() {
        return "redirect:/summaries/delays";
    }

    @GetMapping("/{name}")
    public String show(@PathVariable String name, SummaryFilter filter, Model model) {
        model.addAttribute("table", service.byName(name, filter));
        model.addAttribute("filter", filter);
        model.addAttribute("names", NAMES);
        model.addAttribute("blocks", blocks.findAllByOrderByName());
        return "summaries/show";
    }

    @GetMapping("/{name}/csv")
    public ResponseEntity<byte[]> csv(@PathVariable String name, SummaryFilter filter) {
        SummaryTable table = service.byName(name, filter);
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(table.key() + ".csv").build().toString())
                .body(CsvWriter.write(table).getBytes(StandardCharsets.UTF_8));
    }
}
