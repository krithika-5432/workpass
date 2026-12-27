package org.drda.passport.scoring;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import jakarta.annotation.PreDestroy;

import org.drda.passport.contractor.ContractorRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * Works through all contractors with four threads. Each contractor has its own
 * transaction, so one failure does not undo the others.
 */
@Service
public class RecalculationService {

    private final ContractorRepository contractors;
    private final ScoreService scores;
    private final ExecutorService threads = Executors.newFixedThreadPool(4);

    public RecalculationService(ContractorRepository contractors, ScoreService scores) {
        this.contractors = contractors;
        this.scores = scores;
    }

    /** Works grow older, so scores can change without a new record. */
    @Scheduled(cron = "0 30 1 * * *", zone = "Asia/Kolkata")
    public void recalculateAll() {
        run(contractors.findAllIds().stream().<Callable<Void>>map(id -> () -> {
            scores.recalculate(id);
            return null;
        }).toList());
    }

    public List<ScoreService.Preview> previewAll(ScoringRules rules) {
        return run(contractors.findAllIds().stream()
                .<Callable<ScoreService.Preview>>map(id -> () -> scores.preview(id, rules))
                .toList());
    }

    @PreDestroy
    void stop() {
        threads.shutdown();
    }

    // Waits for every task, then reports the first failure if there was one.
    private <T> List<T> run(List<Callable<T>> tasks) {
        try {
            List<Future<T>> finished = threads.invokeAll(tasks);
            List<T> results = new ArrayList<>();
            for (Future<T> task : finished) {
                results.add(task.get());
            }
            return results;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("The calculation was stopped", e);
        } catch (ExecutionException e) {
            throw new IllegalStateException("A score could not be calculated", e.getCause());
        }
    }
}
