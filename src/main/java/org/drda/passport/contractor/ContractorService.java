package org.drda.passport.contractor;

import java.util.Objects;

import org.drda.passport.audit.AuditService;
import org.drda.passport.common.NotFoundException;
import org.drda.passport.common.RuleException;
import org.drda.passport.scoring.ScoreService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ContractorService {

    private final ContractorRepository contractors;
    private final ScoreService scores;
    private final AuditService audit;

    public ContractorService(ContractorRepository contractors, ScoreService scores, AuditService audit) {
        this.contractors = contractors;
        this.scores = scores;
        this.audit = audit;
    }

    public Contractor create(ContractorForm form) {
        Contractor contractor = new Contractor();
        copy(form, contractor);
        contractors.save(contractor);
        audit.record("Added contractor", "Contractor", contractor.getId(), null, describe(contractor));
        scores.recalculate(contractor.getId());
        return contractor;
    }

    public void update(Long id, ContractorForm form) {
        Contractor contractor = contractors.findById(id).orElseThrow(NotFoundException::new);
        String before = describe(contractor);
        copy(form, contractor);
        audit.record("Changed contractor", "Contractor", id, before, describe(contractor));
    }

    private void copy(ContractorForm form, Contractor contractor) {
        String number = form.registrationNumber().trim().toUpperCase();
        contractors.findByRegistrationNumberIgnoreCase(number)
                .filter(other -> !Objects.equals(other.getId(), contractor.getId()))
                .ifPresent(other -> {
                    throw new RuleException(number + " is already registered to " + other.getName() + ".");
                });
        String tamil = form.nameTamil() == null ? "" : form.nameTamil().trim();
        contractor.setName(form.name().trim());
        contractor.setNameTamil(tamil.isEmpty() ? null : tamil);
        contractor.setRegistrationNumber(number);
        contractor.setContractorClass(form.contractorClass());
    }

    private static String describe(Contractor contractor) {
        return contractor.getName() + ", " + contractor.getRegistrationNumber() + ", "
                + contractor.getContractorClass();
    }
}
