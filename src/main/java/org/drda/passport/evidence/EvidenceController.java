package org.drda.passport.evidence;

import java.nio.charset.StandardCharsets;

import org.drda.passport.report.ReportService;
import org.drda.passport.user.AppUser;
import org.drda.passport.work.AccessPolicy;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class EvidenceController {

    private final AccessPolicy access;
    private final EvidenceService evidence;
    private final ReportService reports;

    public EvidenceController(AccessPolicy access, EvidenceService evidence, ReportService reports) {
        this.access = access;
        this.evidence = evidence;
        this.reports = reports;
    }

    /** Pictures open in the page. A PDF is always downloaded. */
    @GetMapping("/evidence/{id}")
    public ResponseEntity<Resource> open(@AuthenticationPrincipal AppUser me, @PathVariable Long id) {
        EvidenceFile file = access.evidence(me, id);
        ContentDisposition disposition = (file.isImage()
                ? ContentDisposition.inline() : ContentDisposition.attachment())
                .filename(file.getOriginalName(), StandardCharsets.UTF_8).build();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.getContentType()))
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(evidence.open(file));
    }

    @PostMapping("/evidence/{id}/remove")
    public String remove(@AuthenticationPrincipal AppUser me, @PathVariable Long id, RedirectAttributes flash) {
        Long reportId = reports.removeEvidence(me, id);
        flash.addFlashAttribute("success", "The file was removed.");
        return "redirect:/reports/" + reportId + "/edit";
    }
}
