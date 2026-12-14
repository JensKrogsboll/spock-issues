package dk.itealisten.spockissues;

import java.util.*;
import java.lang.reflect.AnnotatedElement;
import org.spockframework.runtime.extension.IGlobalExtension;
import org.spockframework.runtime.model.*;
import spock.lang.Issue;

/** Converts native Spock issue metadata to JUnit Platform tags. */
public final class IssueTagExtension implements IGlobalExtension {
    static final String PREFIX = "issue-";
    static final TestTag HAS_ISSUE_TAG = TestTag.create("has-issue");

    @Override public void visitSpec(SpecInfo spec) {
        Set<String> inherited = new LinkedHashSet<>();
        for (Class<?> type = spec.getReflection(); type != null; type = type.getSuperclass()) {
            collect(type, inherited);
        }
        Set<String> selected = new HashSet<>();
        String filter = System.getenv("SPOCK_ISSUES");
        if (filter != null) for (String id : filter.split(",")) {
            if (!id.isBlank()) selected.add(id.trim());
        }
        for (FeatureInfo feature : spec.getAllFeatures()) {
            Set<String> issues = new LinkedHashSet<>(inherited);
            collect(feature.getFeatureMethod().getReflection(), issues);
            for (String issue : issues) feature.addTestTag(TestTag.create(PREFIX + issue));
            if (!issues.isEmpty()) feature.addTestTag(HAS_ISSUE_TAG);
            if (!selected.isEmpty() && Collections.disjoint(selected, issues)) {
                feature.setExcluded(true);
            }
        }
    }

    private static void collect(AnnotatedElement element, Set<String> issues) {
        for (Issue annotation : element.getDeclaredAnnotationsByType(Issue.class)) {
            for (String value : annotation.value()) {
                String id = value.trim();
                if (id.isEmpty() || !TestTag.isValid(PREFIX + id)) {
                    throw new IllegalArgumentException("Invalid issue identifier: " + value);
                }
                issues.add(id);
            }
        }
    }
}
