package org.drda.passport.contractor;

import org.drda.passport.common.NotFoundException;
import org.drda.passport.user.AppUser;
import org.drda.passport.work.AccessPolicy;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** The QR code: its picture, the card to print, and the address it opens. */
@Controller
public class PassportCodeController {

    private final ContractorRepository contractors;
    private final AccessPolicy access;
    private final PassportQr qr;

    public PassportCodeController(ContractorRepository contractors, AccessPolicy access, PassportQr qr) {
        this.contractors = contractors;
        this.access = access;
        this.qr = qr;
    }

    /** A scanned code. SecurityConfig asks for a sign-in first and then comes back here. */
    @GetMapping("/p/{code}")
    public String scanned(@AuthenticationPrincipal AppUser me, @PathVariable String code, RedirectAttributes flash) {
        Contractor found = contractors.findByPassportCode(code).orElseThrow(NotFoundException::new);
        Contractor contractor = access.contractor(me, found.getId());
        flash.addFlashAttribute("success", "This QR code is genuine. It belongs to " + contractor.getName() + ".");
        return "redirect:/contractors/" + contractor.getId();
    }

    @GetMapping("/contractors/{id}/card")
    public String card(@AuthenticationPrincipal AppUser me, @PathVariable Long id, Model model) {
        Contractor contractor = access.contractor(me, id);
        model.addAttribute("contractor", contractor);
        model.addAttribute("address", qr.address(contractor));
        model.addAttribute("onlyLocal", qr.isOnlyLocal());
        return "contractors/card";
    }

    @GetMapping("/contractors/{id}/qr.svg")
    public ResponseEntity<String> picture(@AuthenticationPrincipal AppUser me, @PathVariable Long id) {
        return ResponseEntity.ok().contentType(MediaType.valueOf("image/svg+xml"))
                .body(qr.svg(qr.address(access.contractor(me, id))));
    }
}
