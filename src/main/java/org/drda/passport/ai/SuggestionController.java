package org.drda.passport.ai;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.drda.passport.contractor.Contractor;
import org.drda.passport.contractor.ContractorRepository;
import org.drda.passport.user.AppUser;
import org.drda.passport.user.User;
import org.drda.passport.user.UserRepository;
import org.drda.passport.work.AccessPolicy;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SuggestionController {

    private final DefectSuggester suggester;
    private final AccessPolicy access;
    private final UserRepository users;
    private final ContractorRepository contractors;

    public SuggestionController(DefectSuggester suggester, AccessPolicy access, UserRepository users,
                                ContractorRepository contractors) {
        this.suggester = suggester;
        this.access = access;
        this.users = users;
        this.contractors = contractors;
    }

    @PostMapping("/ai/defect-suggestion")
    public ResponseEntity<Map<String, String>> suggest(@AuthenticationPrincipal AppUser me, @RequestParam Long workId,
                                                       @RequestParam String notes) {
        access.workOfEngineer(me, workId);
        List<String> names = Stream.concat(users.findAll().stream().map(User::getName),
                contractors.findAll().stream().map(Contractor::getName)).toList();
        return suggester.suggest(notes, names)
                .map(found -> ResponseEntity.ok(Map.of(
                        "category", found.category().name(), "severity", found.severity().name())))
                .orElse(ResponseEntity.status(503).build());
    }
}
