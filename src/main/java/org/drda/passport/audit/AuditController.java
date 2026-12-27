package org.drda.passport.audit;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class AuditController {

    private static final List<String> RECORD_TYPES =
            List.of("Block", "Contractor", "Dispute", "Report", "Scoring rules", "User", "Work");

    private final AuditLogRepository logs;

    public AuditController(AuditLogRepository logs) {
        this.logs = logs;
    }

    @GetMapping("/admin/audit")
    public String list(@RequestParam(defaultValue = "") String q,
                       @RequestParam(defaultValue = "") String recordType,
                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                       @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("entries", logs.search(q.trim(), recordType, null,
                from == null ? null : from.atStartOfDay(),
                to == null ? null : to.plusDays(1).atStartOfDay(),
                PageRequest.of(Math.max(page, 0), 25)));
        model.addAttribute("recordTypes", RECORD_TYPES);
        return "audit/list";
    }
}
