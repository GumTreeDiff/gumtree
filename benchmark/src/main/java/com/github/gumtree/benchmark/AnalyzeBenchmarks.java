/*
 * This file is part of GumTree.
 *
 * GumTree is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * GumTree is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with GumTree. If not, see <http://www.gnu.org/licenses/>.
 *
 * Copyright 2026 Jean-Rémy Falleri <jr.falleri@gmail.com>
 */

package com.github.gumtree.benchmark;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.DoubleFunction;
import java.util.function.ToDoubleFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Generates a standalone HTML report from one benchmark CSV file: the given one, or the latest run
 * of the given directory.
 */
public final class AnalyzeBenchmarks {
    /**
     * A runtime only wins when it is this much faster, relative to the faster one, and by
     * {@link #RUNTIME_TIE_NANOS} at least. Two copies of the same matcher, on 600 Java and Python
     * cases, differed by less on 95% of them.
     */
    private static final double RUNTIME_TIE_RATIO = 0.10;
    private static final long RUNTIME_TIE_NANOS = 50_000;
    /** The CSV files written by RunBenchmarks, whose names sort in the order of the runs. */
    private static final Pattern REPORT_NAME = Pattern.compile("benchmark-\\d{8}-\\d{9}\\.csv");
    /** The number of cases listed as worth inspecting, and as the slowest. */
    private static final int CASES_TO_INSPECT = 25;
    private static final int SLOWEST_CASES = 10;
    /** Perceived costs closer than this are the same: the CSV gives them to two decimals. */
    private static final double COST_EPSILON = 0.005;
    /** The number of matcher colors, defined as --m1 to --m8 in the page style. */
    private static final int MATCHER_COLORS = 8;
    /** The start time of a run, in its file name. */
    private static final Pattern RUN_DATE =
            Pattern.compile("benchmark-(\\d{4})(\\d{2})(\\d{2})-(\\d{2})(\\d{2})\\d{5}\\.csv");

    private AnalyzeBenchmarks() {
    }

    public static void main(String[] args) throws IOException {
        if (args.length != 2) {
            throw new IllegalArgumentException("Expected REPORT_FILE_OR_DIRECTORY OUTPUT_HTML");
        }
        Path report = latestReport(Path.of(args[0]));
        Path output = Path.of(args[1]);
        List<String> header = Files.readAllLines(report, StandardCharsets.UTF_8).stream().limit(1).toList();
        int timedRuns = header.isEmpty() ? 0 : countRuntimeColumns(header.get(0));
        Run run = new Run(report.getFileName().toString(), timedRuns, read(report));
        if (run.measurements().isEmpty()) {
            throw new IllegalArgumentException("No measurements in " + report);
        }
        if (output.getParent() != null) {
            Files.createDirectories(output.getParent());
        }
        try (BufferedWriter writer = Files.newBufferedWriter(output, StandardCharsets.UTF_8)) {
            writer.write(render(run));
        }
    }

    /**
     * The report to analyze: the given file, or the latest run of the given directory. The names
     * carry the start time of the run, so the latest one is the last in name order.
     */
    static Path latestReport(Path fileOrDirectory) throws IOException {
        if (Files.isRegularFile(fileOrDirectory)) {
            return fileOrDirectory;
        }
        try (var files = Files.list(fileOrDirectory)) {
            return files.filter(path -> REPORT_NAME.matcher(path.getFileName().toString()).matches())
                    .max(Comparator.comparing(path -> path.getFileName().toString()))
                    .orElseThrow(() -> new IllegalArgumentException("No benchmark CSV in " + fileOrDirectory
                            + ": run runBenchmark, or pass -Preport=<file>"));
        }
    }

    static List<Measurement> read(Path file) {
        try {
            List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
            List<Measurement> result = new ArrayList<>();
            boolean hasDataset = !lines.isEmpty() && lines.get(0).startsWith("dataset;");
            int runtimeSamples = lines.isEmpty() ? 0 : countRuntimeColumns(lines.get(0));
            for (int i = 1; i < lines.size(); i++) {
                String[] fields = lines.get(i).split(";", -1);
                int offset = hasDataset ? 1 : 0;
                // The columns after the runtimes: s, ni, nd, nu and nm, then the edit costs nc and pc.
                int after = offset + 2 + runtimeSamples;
                if (runtimeSamples == 0 || fields.length < after + 5) {
                    continue;
                }
                long[] runtimes = new long[runtimeSamples];
                for (int sample = 0; sample < runtimeSamples; sample++) {
                    runtimes[sample] = Long.parseLong(fields[offset + 2 + sample]);
                }
                // The edit costs, absent from reports written before they were measured.
                boolean hasCosts = fields.length >= after + 7;
                result.add(new Measurement(
                        hasDataset ? fields[0] : file.getFileName().toString().replace(".csv", ""),
                        fields[offset], fields[offset + 1], median(runtimes),
                        Long.parseLong(fields[after]), Long.parseLong(fields[after + 1]),
                        Long.parseLong(fields[after + 2]), Long.parseLong(fields[after + 3]),
                        Long.parseLong(fields[after + 4]),
                        hasCosts ? Double.parseDouble(fields[after + 5]) : Double.NaN,
                        hasCosts ? Double.parseDouble(fields[after + 6]) : Double.NaN));
            }
            return result;
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read benchmark report " + file, e);
        }
    }

    /**
     * The page: one reading column, system fonts so that it works offline, and colors that follow
     * the light or dark theme of the viewer.
     */
    static String render(Run run) {
        StringBuilder html = new StringBuilder("""
                <!doctype html>
                <html lang="en"><head><meta charset="utf-8">
                <meta name="viewport" content="width=device-width, initial-scale=1">
                <title>GumTree benchmark RUN_TITLE</title>
                <style>
                :root {
                  --bg: #f7f8fa; --surface: #ffffff; --fg: #1b1f26; --muted: #5d6573;
                  --rule: #dfe3ea; --rule-strong: #b4bcc8; --soft: #eef1f5; --accent: #1f4f8f;
                  --m1: #257de0; --m2: #f47230; --m3: #00b894; --m4: #f2a600;
                  --m5: #ee7fac; --m6: #008a17; --m7: #6a4ce2; --m8: #ec4647; --tie: #c9ced6;
                  --font-body: system-ui, -apple-system, "Segoe UI", Roboto, sans-serif;
                  --font-mono: ui-monospace, "SF Mono", Menlo, Consolas, monospace;
                  color-scheme: light;
                }
                @media (prefers-color-scheme: dark) {
                  :root {
                    --bg: #14171c; --surface: #1b1f26; --fg: #e7eaef; --muted: #9aa3b2;
                    --rule: #2e343e; --rule-strong: #4c5563; --soft: #232831; --accent: #8db8f0;
                    --m1: #338ced; --m2: #e76624; --m3: #00a888; --m4: #d28e05;
                    --m5: #e24d8b; --m6: #0aac23; --m7: #9887ef; --m8: #eb6263; --tie: #4a515c;
                    color-scheme: dark;
                  }
                }
                * { box-sizing: border-box; }
                body { margin: 0; background: var(--bg); color: var(--fg); font: 15px/1.55 var(--font-body); }
                main { max-width: 1080px; margin: 0 auto; padding: 32px 20px 64px; display: grid; gap: 28px; }
                h1, h2 { margin: 0; font-weight: 600; text-wrap: balance; }
                h1 { font-size: 1.7rem; letter-spacing: -0.01em; }
                h2 { font-size: 1.2rem; margin-top: 12px; }
                p { margin: 0; color: var(--muted); font-size: 0.92rem; }
                header { display: grid; gap: 10px; }
                .lead { font-size: 1.05rem; color: var(--fg); }
                .eyebrow { font-size: 0.72rem; letter-spacing: 0.08em; text-transform: uppercase; color: var(--muted); }
                .meta { display: flex; flex-wrap: wrap; gap: 4px 20px; font-size: 0.86rem; color: var(--muted); }
                .meta b { color: var(--fg); font-weight: 500; }
                code, .mono { font-family: var(--font-mono); font-size: 0.86em; }
                .table-wrap {
                  overflow-x: auto; background: var(--surface);
                  border: 1px solid var(--rule); border-radius: 8px;
                }
                table {
                  border-collapse: collapse; width: 100%; font-size: 0.86rem; font-variant-numeric: tabular-nums;
                }
                th, td {
                  padding: 7px 12px; text-align: right; white-space: nowrap; border-bottom: 1px solid var(--rule);
                }
                th[colspan] { text-align: center; color: var(--fg); }
                col.group { border-left: 2px solid var(--rule-strong); }
                .bar { display: flex; gap: 2px; height: 10px; min-width: 120px; }
                .bar span { border-radius: 2px; min-width: 2px; }
                .who { color: var(--muted); margin-right: 6px; }
                th .who { margin-right: 0; }
                td.best { font-weight: 600; }
                td.best::after { content: " ●"; color: var(--accent); font-size: 0.7em; vertical-align: 1px; }
                .case-file { display: block; font-family: var(--font-mono); font-size: 0.82rem; color: var(--fg); }
                .case-where { display: block; font-size: 0.75rem; color: var(--muted); }
                code.command { display: block; white-space: normal; font-size: 0.72rem; user-select: all; }
                button.copy {
                  font: inherit; font-size: 0.75rem; padding: 2px 9px; border-radius: 5px;
                  border: 1px solid var(--rule); background: var(--soft); color: var(--fg); cursor: pointer;
                }
                button.copy:hover { border-color: var(--accent); }
                .who i { display: inline-block; width: 8px; height: 8px; border-radius: 50%; margin-right: 4px; }
                th {
                  position: sticky; top: 0; background: var(--soft); color: var(--muted);
                  font-weight: 500; font-size: 0.78rem;
                }
                tr:first-child + tr th { top: 33px; }
                td:first-child, tr:first-child th:first-child { text-align: left; }
                tbody tr:last-child td, tr:last-child td { border-bottom: 0; }
                tr:hover td { background: var(--soft); }
                </style></head><body><main>
                """.replace("RUN_TITLE", escape(runTitle(run))));
        appendRun(html, run);
        html.append("""
                </main><script>
                // Copies the webdiff command of a case. When the browser refuses, shows it to select by hand.
                for (const button of document.querySelectorAll("button.copy")) {
                  button.addEventListener("click", async () => {
                    try {
                      await navigator.clipboard.writeText(button.dataset.command);
                      button.textContent = "Copied";
                      setTimeout(() => (button.textContent = "Copy webdiff command"), 1500);
                    } catch {
                      const code = document.createElement("code");
                      code.className = "command";
                      code.textContent = button.dataset.command;
                      button.replaceWith(code);
                      window.getSelection().selectAllChildren(code);
                    }
                  });
                }
                </script></body></html>
                """);
        return html.toString();
    }

    private static void appendRun(StringBuilder html, Run run) {
        List<Measurement> measurements = run.measurements();
        if (measurements.isEmpty()) {
            return;
        }
        List<String> algorithms = measurements.stream().map(Measurement::algorithm).distinct().sorted().toList();
        appendHeader(html, run, algorithms);
        appendOverview(html, algorithms, measurements);
        appendPairwiseSummary(html, algorithms, measurements);
        appendCases(html, algorithms, measurements);
    }

    /**
     * What the CSV tells about the run: its date (from the file name), datasets, matchers and
     * number of timed runs. The commit, the JVM and the machine are not in the CSV.
     */
    private static void appendHeader(StringBuilder html, Run run, List<String> algorithms) {
        Map<String, Long> casesPerDataset = run.measurements().stream()
                .collect(Collectors.groupingBy(Measurement::dataset, LinkedHashMap::new,
                        Collectors.mapping(Measurement::caseName, Collectors.collectingAndThen(
                                Collectors.toSet(), set -> (long) set.size()))));
        long cases = casesPerDataset.values().stream().mapToLong(Long::longValue).sum();
        html.append("<header><span class=\"eyebrow\">GumTree</span><h1>Benchmark ")
                .append(escape(runTitle(run))).append("</h1><span class=\"lead\">")
                .append(String.join(", ", algorithms.stream().map(AnalyzeBenchmarks::escape).toList()))
                .append(" on ").append(formatCount(cases)).append(" file pairs</span>")
                .append("<div class=\"meta\">");
        html.append("<span>Datasets <b>").append(String.join(", ", casesPerDataset.entrySet().stream()
                .map(e -> escape(e.getKey()) + " (" + formatCount(e.getValue()) + ")")
                .toList())).append("</b></span>");
        if (run.timedRuns() > 0) {
            html.append("<span>Timing <b>median of ").append(run.timedRuns()).append(" runs</b></span>");
        }
        html.append("<span>Source <b class=\"mono\">").append(escape(run.name())).append("</b></span>")
                .append("</div></header>");
    }

    /** The start time of the run, from its file name, or the file name when it carries none. */
    static String runTitle(Run run) {
        Matcher date = RUN_DATE.matcher(run.name());
        if (!date.matches()) {
            return run.name();
        }
        return date.group(1) + "-" + date.group(2) + "-" + date.group(3) + " " + date.group(4) + ":" + date.group(5);
    }

    /**
     * One row per matcher: the totals of the edit costs and the runtimes per case, on the cases all
     * the matchers completed, so that they compare. The perceived cost is the one to trust: the script
     * size counts an inserted or deleted subtree as one action whatever its size, so it rewards coarse
     * diffs. Costs are empty for reports written before they were measured.
     */
    private static void appendOverview(StringBuilder html, List<String> algorithms,
            List<Measurement> measurements) {
        Map<String, Long> completions = measurements.stream().collect(Collectors.groupingBy(
                value -> value.dataset + "\u0000" + value.caseName, Collectors.counting()));
        List<Measurement> common = measurements.stream()
                .filter(value -> completions.get(value.dataset + "\u0000" + value.caseName) == algorithms.size())
                .toList();
        long cases = common.size() / Math.max(1, algorithms.size());
        html.append("<h2>Overview</h2><p>On the ").append(formatCount(cases))
                .append(" cases all the matchers completed. Lower is better everywhere. The perceived cost weighs ")
                .append("the changes as a reader perceives them (blocks, moves and their context, plausible updates), ")
                .append("the node cost counts the changed nodes, and the script size counts the actions of the ")
                .append("simplified edit script, which rewards coarse diffs.</p>")
                // A border before the first column of each group: one col per column, since browsers repeat
                // the border of a col that spans several columns on each of them.
                .append("<div class=\"table-wrap\"><table><colgroup><col><col class=\"group\"><col><col>")
                .append("<col class=\"group\"><col><col><col></colgroup><tr><th rowspan=\"2\">Matcher</th>")
                .append("<th colspan=\"3\">Edit cost, total</th><th colspan=\"4\">Runtime</th></tr><tr>")
                .append("<th>Perceived cost</th><th>Node cost</th><th>Script size</th>")
                .append("<th>Total (s)</th><th>Median (ms)</th><th>Q3 (ms)</th><th>Max (ms)</th></tr>");
        for (String algorithm : algorithms) {
            List<Measurement> values = common.stream().filter(value -> value.algorithm.equals(algorithm)).toList();
            double[] runtimes = values.stream().mapToDouble(value -> value.runtimeNanos / 1_000_000.0)
                    .sorted().toArray();
            html.append("<tr><td>").append(escape(algorithm)).append("</td><td>")
                    .append(formatCost(values.stream().mapToDouble(Measurement::perceivedCost).sum()))
                    .append("</td><td>")
                    .append(formatCount(values.stream().mapToDouble(Measurement::nodeCost).sum()))
                    .append("</td><td>")
                    .append(formatCount(values.stream().mapToLong(Measurement::scriptSize).sum()))
                    .append("</td><td>").append(group("%,.2f", java.util.Arrays.stream(runtimes).sum() / 1000))
                    .append("</td><td>").append(format(percentile(runtimes, 0.5)))
                    .append("</td><td>").append(format(percentile(runtimes, 0.75)))
                    .append("</td><td>").append(format(percentile(runtimes, 1))).append("</td></tr>");
        }
        html.append("</table></div>");
    }

    /**
     * One row per pair of matchers, with the number of cases where each one is better, for the runtime
     * and the perceived cost, and a bar of these counts in the colors of the two matchers.
     */
    private static void appendPairwiseSummary(StringBuilder html, List<String> algorithms,
            List<Measurement> measurements) {
        Map<String, Measurement> cases = measurements.stream().collect(Collectors.toMap(
                value -> value.dataset + "\u0000" + value.caseName + "\u0000" + value.algorithm,
                value -> value, (first, second) -> first, LinkedHashMap::new));
        List<String[]> pairNames = new ArrayList<>();
        Map<String, List<Measurement[]>> pairCases = new LinkedHashMap<>();
        for (int i = 0; i < algorithms.size(); i++) {
            for (int j = i + 1; j < algorithms.size(); j++) {
                String first = algorithms.get(i);
                String second = algorithms.get(j);
                pairNames.add(new String[] {first, second});
                pairCases.put(first + "\u0000" + second, measurements.stream()
                        .filter(value -> value.algorithm.equals(first))
                        .map(value -> new Measurement[] {value,
                                cases.get(value.dataset + "\u0000" + value.caseName + "\u0000" + second)})
                        .filter(pair -> pair[1] != null)
                        .toList());
            }
        }
        long[] sizes = pairCases.values().stream().mapToLong(List::size).distinct().toArray();
        boolean sameCases = sizes.length == 1;
        html.append("<h2>Pairwise comparison</h2><p>Each row compares two matchers on the ")
                .append(sameCases ? formatCount(sizes[0]) + " " : "").append("cases both completed. ")
                .append("A runtime only counts as better when it is at least ")
                .append(Math.round(RUNTIME_TIE_RATIO * 100)).append("% and ")
                .append(RUNTIME_TIE_NANOS / 1000).append(" µs faster, the noise measured between two copies of the ")
                .append("same matcher. A perceived cost counts as better when it is lower. The other cases are ")
                .append("ties.</p><div class=\"table-wrap\"><table><colgroup><col><col class=\"group\">")
                .append("<col><col><col><col class=\"group\"><col><col><col></colgroup>")
                .append("<tr><th rowspan=\"2\">Pair</th>")
                .append("<th colspan=\"4\">Runtime</th><th colspan=\"4\">Perceived cost</th></tr><tr>")
                .append("<th>First faster</th><th>Ties</th><th>Second faster</th><th></th>")
                .append("<th>First cheaper</th><th>Ties</th><th>Second cheaper</th><th></th></tr>");
        for (String[] names : pairNames) {
            String first = names[0];
            String second = names[1];
            List<Measurement[]> pairs = pairCases.get(first + "\u0000" + second);
            html.append("<tr><td>").append(escape(first)).append(" vs ").append(escape(second));
            if (!sameCases) {
                html.append(" <span class=\"who\">").append(formatCount(pairs.size())).append(" cases</span>");
            }
            html.append("</td>");
            int i = algorithms.indexOf(first);
            int j = algorithms.indexOf(second);
            long faster = pairs.stream().filter(pair -> isFaster(pair[0].runtimeNanos, pair[1].runtimeNanos))
                    .count();
            long slower = pairs.stream().filter(pair -> isFaster(pair[1].runtimeNanos, pair[0].runtimeNanos))
                    .count();
            appendComparison(html, first, i, second, j, faster, pairs.size() - faster - slower, slower);
            boolean hasCosts = pairs.stream().noneMatch(pair -> Double.isNaN(pair[0].perceivedCost())
                    || Double.isNaN(pair[1].perceivedCost()));
            if (hasCosts) {
                long cheaper = pairs.stream()
                        .filter(pair -> pair[0].perceivedCost() < pair[1].perceivedCost()).count();
                long costlier = pairs.stream()
                        .filter(pair -> pair[0].perceivedCost() > pair[1].perceivedCost()).count();
                appendComparison(html, first, i, second, j, cheaper, pairs.size() - cheaper - costlier,
                        costlier);
            } else {
                html.append("<td></td><td></td><td></td><td></td>");
            }
            html.append("</tr>");
        }
        html.append("</table></div>");
    }

    /**
     * The cases where the first matcher is better, the ties and the cases where the second is better,
     * each count with the name of its matcher, then a bar of the three.
     */
    private static void appendComparison(StringBuilder html, String first, int firstIndex, String second,
            int secondIndex, long firstBetter, long ties, long secondBetter) {
        long total = Math.max(1, firstBetter + ties + secondBetter);
        html.append("<td>").append(who(first, firstIndex)).append(formatCount(firstBetter)).append("</td><td>")
                .append(formatCount(ties)).append("</td><td>").append(who(second, secondIndex))
                .append(formatCount(secondBetter)).append("</td><td><div class=\"bar\">");
        appendSegment(html, firstBetter, total, color(firstIndex), first + " better");
        appendSegment(html, ties, total, "var(--tie)", "tie");
        appendSegment(html, secondBetter, total, color(secondIndex), second + " better");
        html.append("</div></td>");
    }

    private static void appendSegment(StringBuilder html, long count, long total, String color, String label) {
        if (count == 0) {
            return;
        }
        html.append("<span style=\"flex-grow:").append(count).append(";background:").append(color)
                .append("\" title=\"").append(escape(label)).append(": ").append(formatCount(count)).append(" (")
                .append(String.format(Locale.ROOT, "%.1f", 100.0 * count / total)).append("%)\"></span>");
    }

    /** The name of a matcher, after a dot in its color. */
    private static String who(String algorithm, int index) {
        return "<span class=\"who\"><i style=\"background:" + color(index) + "\"></i>" + escape(algorithm)
                + "</span>";
    }

    /** The color of a matcher: the categorical slots in a fixed order, by the rank of its name. */
    private static String color(int index) {
        return "var(--m" + (index % MATCHER_COLORS + 1) + ")";
    }

    /** Whether a runtime is faster than another one by more than the measurement noise. */
    static boolean isFaster(long runtime, long other) {
        long gap = other - runtime;
        return gap >= RUNTIME_TIE_NANOS && gap >= RUNTIME_TIE_RATIO * runtime;
    }

    /**
     * The cases worth opening in webdiff: those where the perceived costs of the matchers differ the
     * most, and the slowest ones. The measures of every case stay in the CSV.
     */
    private static void appendCases(StringBuilder html, List<String> algorithms, List<Measurement> measurements) {
        Map<String, Map<String, Measurement>> byCase = measurements.stream().collect(Collectors.groupingBy(
                value -> value.dataset + "\u0000" + value.caseName, LinkedHashMap::new,
                Collectors.toMap(Measurement::algorithm, value -> value, (first, second) -> first)));
        List<Map<String, Measurement>> complete = byCase.values().stream()
                .filter(values -> values.size() == algorithms.size()).toList();
        boolean hasCosts = measurements.stream().noneMatch(value -> Double.isNaN(value.perceivedCost()));
        if (algorithms.size() > 1 && hasCosts) {
            List<Map<String, Measurement>> disagreements = complete.stream()
                    .filter(values -> spread(values, Measurement::perceivedCost) > COST_EPSILON).toList();
            List<Map<String, Measurement>> shown = disagreements.stream()
                    .sorted(Comparator.comparingDouble(
                            (Map<String, Measurement> values) -> spread(values, Measurement::perceivedCost)).reversed())
                    .limit(CASES_TO_INSPECT).toList();
            html.append("<h2>Cases to inspect</h2><p>The matchers give different perceived costs on ")
                    .append(formatCount(disagreements.size())).append(" of the ").append(formatCount(complete.size()))
                    .append(" cases. Here are the ").append(shown.size()).append(" with the largest gap between the ")
                    .append("cheapest and the costliest diff. A dot marks the cheapest. Run the command from the ")
                    .append("repository root to open a case in webdiff. It opens with its default matcher: choose ")
                    .append("another one in its settings to compare their diffs.</p>");
            appendCaseTable(html, algorithms, shown, "Gap", Measurement::perceivedCost,
                    AnalyzeBenchmarks::formatCost);
        }
        List<Map<String, Measurement>> slowest = complete.stream()
                .sorted(Comparator.comparingDouble((Map<String, Measurement> values) -> values.values().stream()
                        .mapToDouble(value -> value.runtimeNanos).max().orElse(0)).reversed())
                .limit(SLOWEST_CASES).toList();
        html.append("<h2>Slowest cases</h2><p>The ").append(slowest.size()).append(" cases with the longest ")
                .append("runtime, in ms. A dot marks the fastest matcher.</p>");
        appendCaseTable(html, algorithms, slowest, "Range", value -> value.runtimeNanos / 1_000_000.0,
                AnalyzeBenchmarks::format);
    }

    /**
     * One row per case: its file, a measure per matcher with the lowest one marked, the gap between the
     * highest and the lowest, and the command that opens the case in webdiff.
     */
    private static void appendCaseTable(StringBuilder html, List<String> algorithms,
            List<Map<String, Measurement>> rows, String gapName, ToDoubleFunction<Measurement> measure,
            DoubleFunction<String> formatter) {
        html.append("<div class=\"table-wrap\"><table><tr><th>Case</th>");
        for (int i = 0; i < algorithms.size(); i++) {
            html.append("<th>").append(who(algorithms.get(i), i)).append("</th>");
        }
        html.append("<th>").append(gapName).append("</th><th></th></tr>");
        for (Map<String, Measurement> values : rows) {
            Measurement any = values.values().iterator().next();
            double lowest = values.values().stream().mapToDouble(measure).min().orElse(0);
            String file = any.caseName.substring(any.caseName.lastIndexOf('/') + 1);
            String folder = any.caseName.startsWith("before/")
                    ? any.caseName.substring("before/".length()) : any.caseName;
            folder = folder.contains("/") ? folder.substring(0, folder.lastIndexOf('/')) : "";
            html.append("<tr><td><span class=\"case-file\">").append(escape(file)).append("</span>")
                    .append("<span class=\"case-where\">").append(escape(any.dataset)).append(" · ")
                    .append(escape(folder)).append("</span></td>");
            for (String algorithm : algorithms) {
                double value = measure.applyAsDouble(values.get(algorithm));
                html.append(value == lowest ? "<td class=\"best\">" : "<td>").append(formatter.apply(value))
                        .append("</td>");
            }
            String command = escape(webdiffCommand(any));
            html.append("<td>").append(formatter.apply(spread(values, measure))).append("</td><td>")
                    .append("<button type=\"button\" class=\"copy\" data-command=\"").append(command)
                    .append("\" title=\"").append(command).append("\">Copy webdiff command</button></td></tr>");
        }
        html.append("</table></div>");
    }

    /** The command that opens a case in webdiff, from the repository root. */
    static String webdiffCommand(Measurement value) {
        String before = "benchmark/datasets/" + value.dataset + "/" + value.caseName;
        String after = value.caseName.startsWith("before/")
                ? "benchmark/datasets/" + value.dataset + "/after/" + value.caseName.substring("before/".length())
                : before;
        return "gumtree webdiff " + before + " " + after;
    }

    /** The gap between the highest and the lowest value of a measure over the matchers. */
    private static double spread(Map<String, Measurement> values,
            ToDoubleFunction<Measurement> measure) {
        double max = values.values().stream().mapToDouble(measure).max().orElse(0);
        double min = values.values().stream().mapToDouble(measure).min().orElse(0);
        return max - min;
    }

    /** The number of runtime columns (t1, t2...) in a report header: 5 in reports that predate the runs option. */
    static int countRuntimeColumns(String header) {
        int count = 0;
        for (String column : header.split(";")) {
            if (column.matches("t[0-9]*")) {
                count++;
            }
        }
        return count == 0 ? 5 : count;
    }

    /** The median of the runtimes, the upper one for an even number of runs. */
    private static long median(long[] values) {
        long[] copy = values.clone();
        java.util.Arrays.sort(copy);
        return copy[copy.length / 2];
    }

    private static double percentile(double[] values, double percentile) {
        if (values.length == 0) {
            return 0;
        }
        double position = percentile * (values.length - 1);
        int lower = (int) position;
        int upper = Math.min(lower + 1, values.length - 1);
        return values[lower] + (values[upper] - values[lower]) * (position - lower);
    }

    /** A cost, to one decimal, empty in reports written before the costs were measured. */
    private static String formatCost(double value) {
        return Double.isNaN(value) ? "" : group("%,.1f", value);
    }

    /** A number of nodes or actions. */
    private static String formatCount(double value) {
        return Double.isNaN(value) ? "" : group("%,.0f", value);
    }

    /** A runtime in milliseconds. */
    private static String format(double value) {
        return group("%,.3f", value);
    }

    /** Formats a number with its thousands separated by a narrow no-break space, which never wraps. */
    private static String group(String format, double value) {
        return String.format(Locale.ROOT, format, value).replace(',', '\u202F');
    }

    private static String escape(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;");
    }

    record Measurement(String dataset, String caseName, String algorithm, long runtimeNanos,
                       long scriptSize, long insertions, long deletions, long updates, long moves,
                       double nodeCost, double perceivedCost) {
    }

    record Run(String name, int timedRuns, List<Measurement> measurements) {
    }
}
