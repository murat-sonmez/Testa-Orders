package dev.testa.demo.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import dev.testa.demo.testa.TestCatalog;
import java.io.IOException;
import java.lang.reflect.Method;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Katalog ile test kodunun birebir uyumlu olduğunu garanti eder: her automationKey benzersizdir,
 * tam olarak bir test metoduna bağlıdır ve testin sınıfı katalogdaki requirement etiketini taşır.
 */
@Tag("catalog")
class TestCatalogConsistencyTest {

    private static final String KEY_PATTERN = "DEMO-[A-Z]+-\\d{3}";

    private final TestCatalog catalog = TestCatalog.load();

    @Test
    void keysAreUniqueAndWellFormed() {
        List<String> keys = catalog.tests().stream().map(TestCatalog.Entry::automationKey).toList();
        assertThat(keys).doesNotHaveDuplicates().allMatch(k -> k.matches(KEY_PATTERN));
    }

    @Test
    void everyTestPointsToAKnownRequirement() {
        Set<String> requirementCodes = new HashSet<>();
        catalog.requirements().forEach(r -> requirementCodes.add(r.code()));
        assertThat(catalog.tests()).allSatisfy(e -> assertThat(requirementCodes).contains(e.requirementCode()));
    }

    @Test
    void everyCatalogEntryMapsToATaggedTestMethod() throws Exception {
        for (TestCatalog.Entry entry : catalog.tests()) {
            Class<?> type = Class.forName(entry.testClass());
            Method method = type.getDeclaredMethod(entry.testMethod());
            assertThat(method.isAnnotationPresent(Test.class)).as(entry.automationKey() + " @Test").isTrue();
            assertThat(tags(method)).as(entry.automationKey() + " metot etiketi").contains(entry.automationKey());
            assertThat(tags(type)).as(entry.automationKey() + " requirement etiketi").contains(entry.requirementCode());
        }
    }

    @Test
    void everyDemoTagInCodeIsInCatalogExactlyOnce() throws Exception {
        Map<String, List<String>> usages = new HashMap<>();
        for (Class<?> type : testClasses()) {
            for (Method method : type.getDeclaredMethods()) {
                for (String tag : tags(method)) {
                    if (tag.startsWith(TestCatalog.KEY_PREFIX)) {
                        usages.computeIfAbsent(tag, k -> new ArrayList<>()).add(type.getName() + "#" + method.getName());
                    }
                }
            }
            assertThat(tags(type)).as(type.getName() + " sınıf seviyesinde DEMO etiketi olmamalı")
                    .noneMatch(t -> t.startsWith(TestCatalog.KEY_PREFIX));
        }
        assertThat(usages.keySet()).containsExactlyInAnyOrderElementsOf(catalog.byKey().keySet());
        assertThat(usages).allSatisfy((key, methods) -> assertThat(methods).as(key).hasSize(1));
    }

    private static Set<String> tags(java.lang.reflect.AnnotatedElement element) {
        Set<String> result = new HashSet<>();
        Arrays.stream(element.getAnnotationsByType(Tag.class)).forEach(t -> result.add(t.value()));
        return result;
    }

    private static List<Class<?>> testClasses() throws IOException, URISyntaxException, ClassNotFoundException {
        Path root = Path.of(TestCatalogConsistencyTest.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        List<Class<?>> classes = new ArrayList<>();
        try (Stream<Path> files = Files.walk(root)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".class")).toList()) {
                String name = root.relativize(p).toString().replace('/', '.').replace('\\', '.');
                classes.add(Class.forName(name.substring(0, name.length() - ".class".length()), false,
                        TestCatalogConsistencyTest.class.getClassLoader()));
            }
        }
        return classes;
    }
}
