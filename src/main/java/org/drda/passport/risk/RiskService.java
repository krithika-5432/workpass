package org.drda.passport.risk;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.drda.passport.audit.AuditService;
import org.drda.passport.common.IndiaTime;
import org.drda.passport.common.RuleException;
import org.drda.passport.contractor.Contractor;
import org.drda.passport.contractor.ContractorRepository;
import org.drda.passport.evidence.EvidenceFile;
import org.drda.passport.evidence.EvidenceRepository;
import org.drda.passport.scoring.ScoreService;
import org.drda.passport.user.AppUser;
import org.drda.passport.user.UserRepository;
import org.drda.passport.work.AccessPolicy;
import org.drda.passport.work.WorkRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Collects what RiskFinder needs, and keeps the reviews. An alert only asks an
 * official to look. It never changes a score and never decides anything.
 */
@Service
@Transactional
public class RiskService {

    /** An alert of one contractor, with the review if an official already looked at it. */
    public record Listed(Contractor contractor, RiskAlert alert, AlertReview review) {
    }

    private final RiskFinder finder;
    private final ScoreService scores;
    private final ContractorRepository contractors;
    private final WorkRepository works;
    private final EvidenceRepository evidence;
    private final AlertReviewRepository reviews;
    private final UserRepository users;
    private final AccessPolicy access;
    private final AuditService audit;

    public RiskService(RiskFinder finder, ScoreService scores, ContractorRepository contractors, WorkRepository works,
                       EvidenceRepository evidence, AlertReviewRepository reviews, UserRepository users,
                       AccessPolicy access, AuditService audit) {
        this.finder = finder;
        this.scores = scores;
        this.contractors = contractors;
        this.works = works;
        this.evidence = evidence;
        this.reviews = reviews;
        this.users = users;
        this.access = access;
        this.audit = audit;
    }

    /** Alerts of every contractor. Those that nobody has looked at yet are first, then the urgent ones. */
    @Transactional(readOnly = true)
    public List<Listed> all() {
        List<Listed> all = new ArrayList<>();
        contractors.findAllByOrderByName().forEach(contractor -> all.addAll(of(contractor)));
        // The sort keeps the order by name inside each group.
        all.sort(Comparator.comparing((Listed listed) -> listed.review() != null)
                .thenComparing(listed -> !listed.alert().kind().urgent()));
        return all;
    }

    @Transactional(readOnly = true)
    public List<Listed> of(Contractor contractor) {
        Map<String, AlertReview> reviewed = reviews.findByContractorIdOrderById(contractor.getId()).stream()
                .collect(Collectors.toMap(AlertReview::getAlertKey, Function.identity(), (old, latest) -> latest));
        return find(contractor).stream()
                .map(alert -> new Listed(contractor, alert, reviewed.get(alert.key())))
                .toList();
    }

    /** The official writes what they found. The alert stays visible, marked as reviewed. */
    public void review(AppUser me, Long contractorId, String key, String note) {
        Contractor contractor = access.contractor(me, contractorId);
        RiskAlert alert = find(contractor).stream().filter(found -> found.key().equals(key)).findFirst()
                .orElseThrow(() -> new RuleException("This alert has changed. Read it again before you review it."));
        if (note == null || note.isBlank()) {
            throw new RuleException("Write what you found.");
        }
        if (note.length() > 1000) {
            throw new RuleException("Use 1000 characters or fewer.");
        }
        reviews.save(new AlertReview(contractor, key, note.trim(), users.getReferenceById(me.id())));
        audit.record("Reviewed risk alert", "Contractor", contractorId, alert.kind().label(), note.trim());
    }

    private List<RiskAlert> find(Contractor contractor) {
        List<RiskFinder.Ongoing> ongoing = works.findByContractorIdOrderByIdAsc(contractor.getId()).stream()
                .filter(work -> !work.isFinished())
                .map(work -> new RiskFinder.Ongoing(work.getId(), work.getTitle(), work.getStartDate(),
                        work.getCurrentDueDate(), work.getProgressPercent()))
                .toList();
        return finder.find(scores.facts(contractor.getId()), ongoing, sameFiles(contractor),
                scores.currentVersion().getRules(), IndiaTime.today());
    }

    private List<RiskFinder.SameFile> sameFiles(Contractor contractor) {
        Map<String, List<EvidenceFile>> byFingerprint = evidence.findReused(contractor.getId()).stream()
                .collect(Collectors.groupingBy(EvidenceFile::getSha256, LinkedHashMap::new, Collectors.toList()));
        return byFingerprint.values().stream().map(files -> {
            Map<Long, String> records = new TreeMap<>();
            files.forEach(file -> records.put(file.getReport().getId(), file.getReport().getType().label() + ", "
                    + file.getReport().getWork().getTitle()));
            return new RiskFinder.SameFile(files.getFirst().getOriginalName(), records);
        }).filter(file -> file.records().size() > 1).toList();
    }
}
