package org.drda.passport.block;

import org.drda.passport.audit.AuditService;
import org.drda.passport.common.NotFoundException;
import org.drda.passport.common.RuleException;
import org.drda.passport.user.Role;
import org.drda.passport.user.User;
import org.drda.passport.user.UserRepository;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/blocks")
public class BlockController {

    private final BlockRepository blocks;
    private final UserRepository users;
    private final AuditService audit;

    public BlockController(BlockRepository blocks, UserRepository users, AuditService audit) {
        this.blocks = blocks;
        this.users = users;
        this.audit = audit;
    }

    @GetMapping
    public String list(Model model) {
        model.addAttribute("blocks", blocks.findAllByOrderByName());
        model.addAttribute("officers", users.findByRoleAndActiveTrueOrderByName(Role.REVIEWING_OFFICER));
        return "blocks/list";
    }

    @PostMapping
    @Transactional
    public String add(@RequestParam String name, @RequestParam Long officerId, RedirectAttributes flash) {
        String cleanName = name.trim();
        if (cleanName.isEmpty() || cleanName.length() > 100) {
            throw new RuleException("Enter a block name of up to 100 characters.");
        }
        if (blocks.existsByNameIgnoreCase(cleanName)) {
            throw new RuleException("A block with this name already exists.");
        }
        Block block = new Block();
        block.setName(cleanName);
        block.setReviewingOfficer(officer(officerId));
        blocks.save(block);
        audit.record("Added block", "Block", block.getId(), null, cleanName);
        flash.addFlashAttribute("success", cleanName + " block was added.");
        return "redirect:/admin/blocks";
    }

    @PostMapping("/{id}")
    @Transactional
    public String changeOfficer(@PathVariable Long id, @RequestParam Long officerId, RedirectAttributes flash) {
        Block block = blocks.findById(id).orElseThrow(NotFoundException::new);
        String before = block.getReviewingOfficer() == null ? "None" : block.getReviewingOfficer().getName();
        User officer = officer(officerId);
        block.setReviewingOfficer(officer);
        audit.record("Changed reviewing officer", "Block", id, before, officer.getName());
        flash.addFlashAttribute("success", officer.getName() + " now reviews " + block.getName() + " block.");
        return "redirect:/admin/blocks";
    }

    private User officer(Long id) {
        return users.findById(id)
                .filter(user -> user.getRole() == Role.REVIEWING_OFFICER && user.isActive())
                .orElseThrow(() -> new RuleException("Choose an active reviewing officer."));
    }
}
