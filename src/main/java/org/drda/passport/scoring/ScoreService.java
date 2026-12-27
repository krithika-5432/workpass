package org.drda.passport.scoring;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import tools.jackson.databind.json.JsonMapper;

import org.drda.passport.common.IndiaTime;
import org.drda.passport.common.NotFoundException;
import org.drda.passport.contractor.Contractor;
import org.drda.passport.contractor.ContractorRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Calculates one contractor's score and saves it when something changed. */
@Service
@Transactional
public class ScoreService {

    private final FactsLoader facts;
    private final ScoreCalculator calculator;
    private final ScoreSnapshotRepository snapshots;
    private final ScoringVersionRepository versions;
    private final ContractorRepository contractors;
    private final JsonMapper json;

    public ScoreService(FactsLoader facts, ScoreCalculator calculator, ScoreSnapshotRepository snapshots,
                        ScoringVersionRepository versions, ContractorRepository contractors, JsonMapper json) {
        this.facts = facts;
        this.calculator = calculator;
        this.snapshots = snapshots;
        this.versions = versions;
        this.contractors = contractors;
        this.json = json;
    }

    public void recalculate(Long contractorId) {
        recalculate(contractorId, IndiaTime.now());
    }

    /** "asOf" lets the sample data show what the score was on an earlier date. */
    public void recalculate(Long contractorId, LocalDateTime asOf) {
        Contractor contractor = contractors.findAndLock(contractorId).orElseThrow(NotFoundException::new);
        ScoringVersion version = currentVersion();
        ContractorScore result =
                calculator.calculate(facts.load(contractorId, asOf), version.getRules(), asOf.toLocalDate());
        String breakdown = json.writeValueAsString(result);

        Optional<ScoreSnapshot> latest = snapshots.findByContractorIdAndCurrentTrue(contractorId);
        if (latest.isPresent() && isSame(latest.get(), version, breakdown)) {
            return;
        }
        snapshots.closeCurrent(contractorId);

        ScoreSnapshot snapshot = new ScoreSnapshot();
        snapshot.setContractor(contractor);
        snapshot.setScoringVersion(version);
        snapshot.setScore(result.score());
        snapshot.setGrade(result.grade());
        snapshot.setWorksUsed(result.works().size());
        snapshot.setAbandonmentFlag(result.flags().abandonment());
        snapshot.setDelayFlag(result.flags().delays());
        snapshot.setDefectFlag(result.flags().defects());
        snapshot.setBreakdown(breakdown);
        snapshot.setCalculatedAt(asOf);
        snapshots.save(snapshot);
    }

    /** What the score would be with other rules. Nothing is saved. */
    @Transactional(readOnly = true)
    public Preview preview(Long contractorId, ScoringRules rules) {
        Contractor contractor = contractors.findById(contractorId).orElseThrow(NotFoundException::new);
        ScoreSnapshot now = snapshots.findByContractorIdAndCurrentTrue(contractorId).orElse(null);
        LocalDateTime asOf = IndiaTime.now();
        ContractorScore next = calculator.calculate(facts.load(contractorId, asOf), rules, asOf.toLocalDate());
        return new Preview(contractorId, contractor.getName(),
                now == null ? null : now.getScore(), now == null ? null : now.getGrade(),
                next.score(), next.grade());
    }

    public record Preview(Long contractorId, String name, BigDecimal score, Grade grade,
                          BigDecimal newScore, Grade newGrade) {

        /** Null when there is no score to compare. */
        public BigDecimal change() {
            return score == null || newScore == null ? null : newScore.subtract(score);
        }
    }

    @Transactional(readOnly = true)
    public List<WorkFacts> facts(Long contractorId) {
        return facts.load(contractorId, IndiaTime.now());
    }

    public ContractorScore read(ScoreSnapshot snapshot) {
        return json.readValue(snapshot.getBreakdown(), ContractorScore.class);
    }

    public ScoringVersion currentVersion() {
        return versions.findFirstByStatus(VersionStatus.PUBLISHED)
                .orElseThrow(() -> new IllegalStateException("No scoring version is published"));
    }

    // MySQL may reorder saved JSON, so the content is compared and not the text.
    private boolean isSame(ScoreSnapshot saved, ScoringVersion version, String breakdown) {
        return Objects.equals(saved.getScoringVersion().getId(), version.getId())
                && json.readTree(saved.getBreakdown()).equals(json.readTree(breakdown));
    }
}
