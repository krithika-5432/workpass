package org.drda.passport.dispute;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.drda.passport.common.RuleException;
import org.drda.passport.evidence.EvidenceFile;
import org.drda.passport.evidence.EvidenceRepository;
import org.drda.passport.report.Cause;
import org.drda.passport.report.Report;
import org.drda.passport.report.Severity;
import org.drda.passport.user.AppUser;
import org.drda.passport.user.Role;
import org.drda.passport.work.AccessPolicy;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class DisputeController {

    private final DisputeService service;
    private final DisputeRepository disputes;
    private final MessageRepository messages;
    private final EvidenceRepository evidence;
    private final AccessPolicy access;

    public DisputeController(DisputeService service, DisputeRepository disputes, MessageRepository messages,
                             EvidenceRepository evidence, AccessPolicy access) {
        this.service = service;
        this.disputes = disputes;
        this.messages = messages;
        this.evidence = evidence;
        this.access = access;
    }

    @GetMapping("/disputes")
    public String list(@AuthenticationPrincipal AppUser me, @RequestParam(required = false) DisputeStatus status,
                       @RequestParam(defaultValue = "false") boolean waiting,
                       @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("disputes", disputes.search(
                me.is(Role.CONTRACTOR) ? me.contractorId() : null,
                me.is(Role.FIELD_ENGINEER) ? me.id() : null,
                status, waiting, PageRequest.of(Math.max(page, 0), 15)));
        model.addAttribute("statuses", DisputeStatus.values());
        return "disputes/list";
    }

    @GetMapping("/disputes/{id}")
    public String show(@AuthenticationPrincipal AppUser me, @PathVariable Long id, Model model) {
        Dispute dispute = access.dispute(me, id);
        List<RecordMessage> thread = messages.findByDisputeIdOrderById(id);
        Map<Long, List<EvidenceFile>> files = evidence
                .findByMessageIdInOrderById(thread.stream().map(RecordMessage::getId).toList()).stream()
                .collect(Collectors.groupingBy(file -> file.getMessage().getId()));
        boolean canDecide = service.canDecide(me, dispute);
        boolean mine = dispute.getDecidedBy() != null && dispute.getDecidedBy().getId().equals(me.id());

        model.addAttribute("dispute", dispute);
        model.addAttribute("report", dispute.getReport());
        model.addAttribute("evidence", evidence.findByReportIdOrderById(dispute.getReport().getId()));
        model.addAttribute("fixedDefects", List.of());
        model.addAttribute("messages", thread);
        model.addAttribute("files", files);
        model.addAttribute("canStart", canDecide && !mine);
        model.addAttribute("canDecide", canDecide && mine);
        model.addAttribute("verifiedByMe", me.is(Role.REVIEWING_OFFICER) && !dispute.getStatus().isDecided() && !canDecide);
        model.addAttribute("canAnswer", !dispute.getStatus().isDecided() && !me.is(Role.REVIEWING_OFFICER));
        model.addAttribute("causes", Cause.values());
        model.addAttribute("severities", Severity.values());
        return "disputes/view";
    }

    @GetMapping("/reports/{id}/dispute")
    public String raiseForm(@AuthenticationPrincipal AppUser me, @PathVariable Long id, Model model) {
        Report report = access.report(me, id);
        if (!service.canRaise(me, report)) {
            throw new RuleException("This record can no longer be disputed.");
        }
        model.addAttribute("explanation", "");
        return raisePage(model, report);
    }

    @PostMapping("/reports/{id}/dispute")
    public String raise(@AuthenticationPrincipal AppUser me, @PathVariable Long id, @RequestParam String explanation,
                        @RequestParam(required = false) List<MultipartFile> files, Model model,
                        RedirectAttributes flash) {
        try {
            Dispute dispute = service.raise(me, id, explanation, files);
            flash.addFlashAttribute("success", "Your dispute was sent. Another officer will review it.");
            return "redirect:/disputes/" + dispute.getId();
        } catch (RuleException e) {
            model.addAttribute("error", e.getMessage());
            model.addAttribute("explanation", explanation);
            return raisePage(model, access.report(me, id));
        }
    }

    @PostMapping("/disputes/{id}/answer")
    public String answer(@AuthenticationPrincipal AppUser me, @PathVariable Long id, @RequestParam String body,
                         @RequestParam(required = false) List<MultipartFile> files, RedirectAttributes flash) {
        if (me.is(Role.REVIEWING_OFFICER)) {
            throw new RuleException("Use \"Ask for information\" to write in a dispute.");
        }
        service.answer(me, id, body, files);
        return back(id, "Your answer was added.", flash);
    }

    @PostMapping("/disputes/{id}/start")
    public String start(@AuthenticationPrincipal AppUser me, @PathVariable Long id, RedirectAttributes flash) {
        service.startReview(me, id);
        return back(id, "You are now reviewing this dispute.", flash);
    }

    @PostMapping("/disputes/{id}/ask")
    public String ask(@AuthenticationPrincipal AppUser me, @PathVariable Long id, @RequestParam String body,
                      RedirectAttributes flash) {
        service.askForInformation(me, id, body);
        return back(id, "Your question was sent to both sides.", flash);
    }

    @PostMapping("/disputes/{id}/accept")
    public String accept(@AuthenticationPrincipal AppUser me, @PathVariable Long id, @RequestParam String reason,
                         @ModelAttribute Correction correction, BindingResult errors, RedirectAttributes flash) {
        if (errors.hasErrors()) {
            throw new RuleException("Check the corrected values. Use numbers only for days and amounts.");
        }
        service.accept(me, id, reason, correction);
        return back(id, "The dispute was accepted and the score was recalculated.", flash);
    }

    @PostMapping("/disputes/{id}/reject")
    public String reject(@AuthenticationPrincipal AppUser me, @PathVariable Long id, @RequestParam String reason,
                         RedirectAttributes flash) {
        service.reject(me, id, reason);
        return back(id, "The dispute was rejected.", flash);
    }

    private static String raisePage(Model model, Report report) {
        model.addAttribute("report", report);
        return "disputes/new";
    }

    private static String back(Long id, String message, RedirectAttributes flash) {
        flash.addFlashAttribute("success", message);
        return "redirect:/disputes/" + id;
    }
}
