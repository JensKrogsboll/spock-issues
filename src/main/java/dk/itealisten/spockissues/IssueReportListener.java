package dk.itealisten.spockissues;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.junit.platform.engine.TestExecutionResult;
import org.junit.platform.engine.support.descriptor.ClassSource;
import org.junit.platform.launcher.*;

/** Independent companion report; does not replace Spock Reports' creator. */
public final class IssueReportListener implements TestExecutionListener {
    private record Entry(String spec, String feature, Set<String> issues, String result) {}
    private final Map<String, Entry> entries = new ConcurrentHashMap<>();
    private volatile TestPlan plan;
    private final Map<String, Set<String>> iterationResults = new ConcurrentHashMap<>();

    @Override public void testPlanExecutionStarted(TestPlan plan) {
        this.plan = plan;
        entries.clear();
        iterationResults.clear();
    }

    @Override public void executionFinished(TestIdentifier id, TestExecutionResult result) {
        record(id, result.getStatus().name());
    }

    @Override public void executionSkipped(TestIdentifier id, String reason) {
        record(id, "SKIPPED");
        if (id.isContainer()) for (TestIdentifier child : plan.getDescendants(id)) record(child, "SKIPPED");
    }

    private void record(TestIdentifier id, String status) {
        if (!id.getUniqueId().startsWith("[engine:spock]")) return;
        // Record feature nodes, not individual data iterations. Spock feature nodes
        // are identified by their final unique-id segment (including parameterized features).
        var segments = org.junit.platform.engine.UniqueId.parse(id.getUniqueId()).getSegments();
        if (segments.get(segments.size() - 1).getType().equals("iteration")) {
            String iterationStatus = status;
            plan.getParent(id).ifPresent(parent -> iterationResults
                .computeIfAbsent(parent.getUniqueId(), key -> ConcurrentHashMap.newKeySet()).add(iterationStatus));
            return;
        }
        if (!segments.get(segments.size() - 1).getType().equals("feature")) return;
        Set<String> children = iterationResults.getOrDefault(id.getUniqueId(), Set.of());
        if (children.contains("FAILED")) status = "FAILED";
        else if (status.equals("SUCCESSFUL") && !children.isEmpty()) {
            if (children.contains("ABORTED")) status = "ABORTED";
            else if (children.contains("SKIPPED")) status = "SKIPPED";
        }
        Set<String> issues = new TreeSet<>();
        String spec = null;
        TestIdentifier node = id;
        while (node != null) {
            node.getTags().forEach(tag -> {
                if (tag.getName().startsWith(IssueTagExtension.PREFIX))
                    issues.add(tag.getName().substring(IssueTagExtension.PREFIX.length()));
            });
            if (node.getSource().orElse(null) instanceof ClassSource source) spec = source.getClassName();
            node = plan.getParent(node).orElse(null);
        }
        if (spec == null || issues.isEmpty()) return;
        entries.put(id.getUniqueId(), new Entry(spec, id.getDisplayName(), Set.copyOf(issues), status));
    }

    @Override public void testPlanExecutionFinished(TestPlan ignored) {
        try { writeReport(); }
        catch (IOException e) { throw new UncheckedIOException("Cannot write issues.html", e); }
    }

    private void writeReport() throws IOException {
        String directory = System.getProperty("com.athaydes.spockframework.report.outputDir", "build/spock-reports");
        String issueBaseUrl = System.getProperty("spock.issues.baseUrl", "").trim();
        Path output = Path.of(directory);
        Files.createDirectories(output);
        copyCss(output.resolve("issues.css"));
        Map<String, List<Entry>> index = new TreeMap<>();
        entries.values().forEach(e -> e.issues().forEach(issue -> index.computeIfAbsent(issue, k -> new ArrayList<>()).add(e)));
        StringBuilder html = new StringBuilder("<!doctype html><html lang='en'><meta charset='utf-8'><title>Tests by issue</title>"
                + "<link rel='stylesheet' href='issues.css'>"
                + "<a href='index.html'>Specifications</a><h1>Tests by issue</h1>"
                + "<p>Current test plan only; filtered or undiscovered features are not coverage evidence.</p>");
        html.append("<p>").append(index.size()).append(" issues / ").append(entries.size()).append(" tagged features</p>");
        html.append("<table><thead><tr><th>Issue</th><th>Specification</th><th>Feature</th><th>Result</th></tr></thead><tbody>");
        for (var group : index.entrySet()) {
            String issueId = group.getKey();
            List<Entry> rows = group.getValue();
            rows.sort(Comparator.comparing(Entry::spec).thenComparing(Entry::feature));
            String issueCell = issueBaseUrl.isEmpty()
                ? escape(issueId)
                : "<a href='" + escape(issueBaseUrl + issueId) + "'>" + escape(issueId) + "</a>";
            for (int i = 0; i < rows.size(); i++) {
                Entry entry = rows.get(i);
                html.append("<tr>");
                if (i == 0) html.append("<td class='issue-cell' rowspan='").append(rows.size()).append("'>").append(issueCell).append("</td>");
                html.append("<td><a href='").append(escape(entry.spec())).append(".html'>").append(escape(entry.spec())).append("</a></td>")
                    .append("<td>").append(escape(entry.feature())).append("</td>")
                    .append("<td class='result-").append(escape(entry.result())).append("'>").append(escape(entry.result())).append("</td>")
                    .append("</tr>");
            }
        }
        html.append("</tbody></table></html>");
        Files.writeString(output.resolve("issues.html"), html, StandardCharsets.UTF_8);
    }

    private void copyCss(Path target) throws IOException {
        try (InputStream in = IssueReportListener.class.getResourceAsStream("issues.css")) {
            if (in != null) Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
    }
}
