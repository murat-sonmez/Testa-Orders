package dev.testa.demo.testa;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.junit.platform.engine.TestExecutionResult;
import org.junit.platform.engine.TestTag;
import org.junit.platform.engine.support.descriptor.MethodSource;
import org.junit.platform.launcher.TestExecutionListener;
import org.junit.platform.launcher.TestIdentifier;
import org.junit.platform.launcher.TestPlan;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * JUnit Platform dinleyicisi: DEMO-... etiketli her test için Testa/Runner sonuç sözleşmesine
 * uygun bir kayıt üretir ve {@code target/testa-results/results.json} dosyasına yazar.
 *
 * <p>Sistem özellikleri:
 * <ul>
 *   <li>{@code testa.keys} — çalıştırılması istenen anahtarlar (virgülle). Katalogda olmayan
 *       ya da çalışmayan anahtarlar için ERROR sonucu ve açıklama üretilir.</li>
 *   <li>{@code testa.resultsFile} — çıktı dosyası (varsayılan target/testa-results/results.json).</li>
 * </ul>
 * META-INF/services üzerinden otomatik kaydolur; Maven, Gradle veya ConsoleLauncher ile aynı çalışır.
 */
public class TestaResultListener implements TestExecutionListener {

    public static final String KEYS_PROPERTY = "testa.keys";
    public static final String RESULTS_FILE_PROPERTY = "testa.resultsFile";
    static final String DEFAULT_RESULTS_FILE = "target/testa-results/results.json";
    private static final int MAX_SUMMARY_LENGTH = 500;

    public enum Status { PASSED, FAILED, ERROR, SKIPPED }

    public record Result(String automationKey, String requirementCode, Status status, String startedAt,
                         String finishedAt, long durationMs, String errorSummary, String displayName,
                         String testClass, String testMethod) {
    }

    public record Summary(int total, int passed, int failed, int error, int skipped) {
    }

    public record Report(String runStartedAt, String runFinishedAt, List<String> requestedKeys,
                         Summary summary, List<Result> results) {
    }

    private final Map<String, Instant> started = new ConcurrentHashMap<>();
    private final Map<String, Result> results = new LinkedHashMap<>();
    private final Map<String, Throwable> containerFailures = new ConcurrentHashMap<>();
    private TestPlan plan;
    private Instant runStartedAt;

    @Override
    public void testPlanExecutionStarted(TestPlan testPlan) {
        plan = testPlan;
        runStartedAt = now();
    }

    @Override
    public void executionStarted(TestIdentifier id) {
        if (id.isTest()) {
            started.put(id.getUniqueId(), now());
        }
    }

    @Override
    public void executionSkipped(TestIdentifier id, String reason) {
        Instant t = now();
        forEachKeyedTest(id, test -> record(test, Status.SKIPPED, t, t, "Atlandı: " + reason));
    }

    @Override
    public void executionFinished(TestIdentifier id, TestExecutionResult result) {
        Instant finished = now();
        if (!id.isTest()) {
            result.getThrowable().ifPresent(t -> containerFailures.put(id.getUniqueId(), t));
            return;
        }
        if (automationKey(id).isEmpty()) {
            return;
        }
        Instant start = started.getOrDefault(id.getUniqueId(), finished);
        Status status = switch (result.getStatus()) {
            case SUCCESSFUL -> Status.PASSED;
            case ABORTED -> Status.SKIPPED;
            case FAILED -> result.getThrowable().filter(AssertionError.class::isInstance).isPresent()
                    ? Status.FAILED : Status.ERROR;
        };
        String summary = result.getThrowable().map(TestaResultListener::summarize).orElse(null);
        record(id, status, start, finished, summary);
    }

    @Override
    public void testPlanExecutionFinished(TestPlan testPlan) {
        Instant end = now();
        // Konteyner (sınıf/bağlam) hatası yüzünden hiç başlamayan testler.
        forEachKeyedTestInPlan(test -> {
            if (!results.containsKey(test.getUniqueId())) {
                String reason = nearestContainerFailure(test)
                        .map(t -> "Test başlatılamadı: " + summarize(t))
                        .orElse("Test başlatılamadı.");
                record(test, Status.ERROR, end, end, reason);
            }
        });

        List<Result> all = new ArrayList<>(results.values());
        List<String> requested = requestedKeys();
        Set<String> executedKeys = new LinkedHashSet<>();
        all.forEach(r -> executedKeys.add(r.automationKey()));
        Map<String, TestCatalog.Entry> catalog = TestCatalog.load().byKey();
        for (String key : requested) {
            if (executedKeys.contains(key)) {
                continue;
            }
            String reason = catalog.containsKey(key)
                    ? "automationKey katalogda kayıtlı ama hiçbir JUnit testiyle eşleşmedi: " + key
                    : "Bilinmeyen automationKey: " + key + " (" + TestCatalog.RESOURCE + " içinde yok). "
                            + "Yalnızca katalogdaki anahtarlar çalıştırılabilir.";
            TestCatalog.Entry entry = catalog.get(key);
            all.add(new Result(key, entry == null ? null : entry.requirementCode(), Status.ERROR, iso(end),
                    iso(end), 0, reason, null, null, null));
        }

        Summary summary = new Summary(all.size(),
                count(all, Status.PASSED), count(all, Status.FAILED),
                count(all, Status.ERROR), count(all, Status.SKIPPED));
        Report report = new Report(iso(runStartedAt == null ? end : runStartedAt), iso(end), requested, summary, all);
        write(report);
    }

    private void record(TestIdentifier id, Status status, Instant start, Instant end, String summary) {
        String key = automationKey(id).orElseThrow();
        Optional<MethodSource> method = id.getSource()
                .filter(MethodSource.class::isInstance).map(MethodSource.class::cast);
        results.put(id.getUniqueId(), new Result(key, requirementCode(id).orElse(null), status, iso(start), iso(end),
                Duration.between(start, end).toMillis(), summary, id.getDisplayName(),
                method.map(MethodSource::getClassName).orElse(null),
                method.map(MethodSource::getMethodName).orElse(null)));
    }

    private void forEachKeyedTest(TestIdentifier id, java.util.function.Consumer<TestIdentifier> action) {
        if (id.isTest()) {
            if (automationKey(id).isPresent()) {
                action.accept(id);
            }
        } else if (plan != null) {
            plan.getDescendants(id).stream()
                    .filter(TestIdentifier::isTest)
                    .filter(d -> automationKey(d).isPresent())
                    .filter(d -> !results.containsKey(d.getUniqueId()))
                    .forEach(action);
        }
    }

    private void forEachKeyedTestInPlan(java.util.function.Consumer<TestIdentifier> action) {
        if (plan == null) {
            return;
        }
        for (TestIdentifier root : plan.getRoots()) {
            plan.getDescendants(root).stream()
                    .filter(TestIdentifier::isTest)
                    .filter(d -> automationKey(d).isPresent())
                    .forEach(action);
        }
    }

    private Optional<Throwable> nearestContainerFailure(TestIdentifier id) {
        Optional<TestIdentifier> current = plan.getParent(id);
        while (current.isPresent()) {
            Throwable t = containerFailures.get(current.get().getUniqueId());
            if (t != null) {
                return Optional.of(t);
            }
            current = plan.getParent(current.get());
        }
        return Optional.empty();
    }

    static Optional<String> automationKey(TestIdentifier id) {
        return tagWithPrefix(id, TestCatalog.KEY_PREFIX);
    }

    static Optional<String> requirementCode(TestIdentifier id) {
        return tagWithPrefix(id, TestCatalog.REQUIREMENT_PREFIX);
    }

    private static Optional<String> tagWithPrefix(TestIdentifier id, String prefix) {
        return id.getTags().stream().map(TestTag::getName).filter(n -> n.startsWith(prefix)).sorted().findFirst();
    }

    static List<String> requestedKeys() {
        String raw = System.getProperty(KEYS_PROPERTY, "").trim();
        if (raw.isEmpty()) {
            return List.of();
        }
        return Arrays.stream(raw.split("[,|\\s]+")).map(String::trim).filter(s -> !s.isEmpty()).distinct().toList();
    }

    static String summarize(Throwable t) {
        String message = Optional.ofNullable(t.getMessage()).orElse("").strip();
        String oneLine = message.replaceAll("\\s+", " ");
        String text = t.getClass().getSimpleName() + (oneLine.isEmpty() ? "" : ": " + oneLine);
        return text.length() > MAX_SUMMARY_LENGTH ? text.substring(0, MAX_SUMMARY_LENGTH - 3) + "..." : text;
    }

    private static int count(List<Result> all, Status status) {
        return (int) all.stream().filter(r -> r.status() == status).count();
    }

    private static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MILLIS);
    }

    private static String iso(Instant instant) {
        return instant.toString();
    }

    private static void write(Report report) {
        Path file = Path.of(System.getProperty(RESULTS_FILE_PROPERTY, DEFAULT_RESULTS_FILE));
        try {
            if (file.getParent() != null) {
                Files.createDirectories(file.getParent());
            }
            JsonMapper mapper = JsonMapper.builder().enable(SerializationFeature.INDENT_OUTPUT).build();
            Files.writeString(file, mapper.writeValueAsString(report) + System.lineSeparator());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
