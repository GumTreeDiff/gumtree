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

    private AnalyzeBenchmarks() {
    }

    public static void main(String[] args) throws IOException {
        if (args.length != 2) {
            throw new IllegalArgumentException("Expected REPORT_FILE_OR_DIRECTORY OUTPUT_HTML");
        }
        Path report = latestReport(Path.of(args[0]));
        Path output = Path.of(args[1]);
        Run run = new Run(report.getFileName().toString(), read(report));
        if (run.measurements().isEmpty()) {
            throw new IllegalArgumentException("No measurements in " + report);
        }
        if (output.getParent() != null) {
            Files.createDirectories(output.getParent());
        }
        try (BufferedWriter writer = Files.newBufferedWriter(output, StandardCharsets.UTF_8)) {
            writer.write(render(List.of(run)));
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

    static String render(List<Run> runs) {
        StringBuilder html = new StringBuilder("""
                <!doctype html>
                <html><head><meta charset="utf-8">
                <title>GumTree benchmark analysis</title>
                <style>
                body{font:14px system-ui,sans-serif;margin:2em;color:#222}
                table{border-collapse:collapse;margin:1em 0;width:100%}
                th,td{border:1px solid #ccc;padding:.35em;text-align:right}
                th{background:#eee;position:sticky;top:0} td:first-child,th:first-child{text-align:left}
                h1,h2{margin-top:1.5em} .win{background:#d9f2d9} .loss{background:#f8dddd}
                </style></head><body><h1>GumTree benchmark analysis</h1>
                """);
        for (Run run : runs) {
            appendRun(html, run);
        }
        html.append("</body></html>");
        return html.toString();
    }

    private static void appendRun(StringBuilder html, Run run) {
        List<Measurement> measurements = run.measurements();
        if (measurements.isEmpty()) {
            return;
        }
        Map<String, List<Measurement>> byAlgorithm = measurements.stream()
                .collect(Collectors.groupingBy(Measurement::algorithm, LinkedHashMap::new, Collectors.toList()));
        List<String> algorithms = new ArrayList<>(byAlgorithm.keySet());
        algorithms.sort(String::compareTo);
        html.append("<h2>Run: ").append(escape(run.name())).append("</h2><p>")
                .append(measurements.size()).append(" measurements across ")
                .append(algorithms.size()).append(" algorithms.</p>");
        appendQualitySummary(html, algorithms, measurements);
        appendGlobalSummary(html, algorithms, byAlgorithm);
        appendPairwiseSummary(html, algorithms, measurements);
        appendCaseDetails(html, measurements);
    }

    /**
     * Totals of the edit costs per algorithm, on the cases all the algorithms completed, so that they
     * compare. The perceived cost is the one to trust: the script size counts an inserted or deleted
     * subtree as one action whatever its size, so it rewards coarse diffs.
     */
    private static void appendQualitySummary(StringBuilder html, List<String> algorithms,
            List<Measurement> measurements) {
        if (measurements.stream().anyMatch(value -> Double.isNaN(value.perceivedCost())))
            return;
        Map<String, Long> completions = measurements.stream().collect(Collectors.groupingBy(
                value -> value.dataset + "\u0000" + value.caseName, Collectors.counting()));
        List<Measurement> common = measurements.stream()
                .filter(value -> completions.get(value.dataset + "\u0000" + value.caseName) == algorithms.size())
                .toList();
        long cases = common.size() / Math.max(1, algorithms.size());
        html.append("<h2>Edit cost</h2><p>Totals on the ").append(cases)
                .append(" cases all the algorithms completed. Lower is better. The perceived cost weighs the changes ")
                .append("as a reader perceives them (blocks, moves and their context, plausible updates); the node ")
                .append("cost counts the changed nodes; the script size counts the actions of the simplified edit ")
                .append("script, which rewards coarse diffs.</p><table><tr><th>Algorithm</th><th>Perceived cost</th>")
                .append("<th>Node cost</th><th>Script size</th></tr>");
        for (String algorithm : algorithms) {
            List<Measurement> values = common.stream().filter(value -> value.algorithm.equals(algorithm)).toList();
            html.append("<tr><td>").append(escape(algorithm)).append("</td><td>")
                    .append(format(values.stream().mapToDouble(Measurement::perceivedCost).sum())).append("</td><td>")
                    .append(format(values.stream().mapToDouble(Measurement::nodeCost).sum())).append("</td><td>")
                    .append(values.stream().mapToLong(Measurement::scriptSize).sum()).append("</td></tr>");
        }
        html.append("</table>");
    }

    private static void appendGlobalSummary(StringBuilder html, List<String> algorithms,
            Map<String, List<Measurement>> byAlgorithm) {
        html.append("<h2>Global indicators</h2><table><tr><th rowspan=\"2\">Algorithm</th>")
                .append("<th rowspan=\"2\">Cases</th><th colspan=\"5\">Runtime (ms)</th>")
                .append("<th colspan=\"5\">Script size</th></tr><tr>");
        appendFiveNumberHeaders(html);
        appendFiveNumberHeaders(html);
        html.append("</tr>");
        for (String algorithm : algorithms) {
            List<Measurement> values = byAlgorithm.get(algorithm);
            double[] runtimes = values.stream().mapToDouble(value -> value.runtimeNanos / 1_000_000.0)
                    .toArray();
            double[] sizes = values.stream().mapToDouble(Measurement::scriptSize).toArray();
            html.append("<tr><td>").append(escape(algorithm)).append("</td><td>").append(values.size())
                    .append("</td>");
            appendFiveNumberSummary(html, runtimes);
            appendFiveNumberSummary(html, sizes);
            html.append("</tr>");
        }
        html.append("</table>");
    }

    private static void appendPairwiseSummary(StringBuilder html, List<String> algorithms,
            List<Measurement> measurements) {
        Map<String, Measurement> cases = measurements.stream().collect(Collectors.toMap(
                value -> value.dataset + "\u0000" + value.caseName + "\u0000" + value.algorithm,
                value -> value, (first, second) -> first, LinkedHashMap::new));
        html.append("<h2>Pairwise comparison</h2><p>A runtime wins when it is at least ")
                .append(Math.round(RUNTIME_TIE_RATIO * 100)).append("% and ")
                .append(RUNTIME_TIE_NANOS / 1000).append(" µs faster, otherwise it is a tie: smaller gaps are ")
                .append("within the noise measured between two copies of the same matcher.</p>")
                .append("<table><tr><th>Algorithm A</th><th>Algorithm B</th>")
                .append("<th>Cases</th><th>Runtime A wins</th><th>Ties</th><th>Runtime B wins</th>")
                .append("<th>Size A wins</th><th>Size ties</th><th>Size B wins</th>")
                .append("<th>Perceived A wins</th><th>Perceived ties</th><th>Perceived B wins</th></tr>");
        for (int i = 0; i < algorithms.size(); i++) {
            for (int j = i + 1; j < algorithms.size(); j++) {
                String first = algorithms.get(i);
                String second = algorithms.get(j);
                List<Measurement[]> pairs = measurements.stream()
                        .filter(value -> value.algorithm.equals(first))
                        .map(value -> new Measurement[] {value,
                                cases.get(value.dataset + "\u0000" + value.caseName + "\u0000" + second)})
                        .filter(pair -> pair[1] != null)
                        .toList();
                long wins = pairs.stream().filter(pair -> isFaster(pair[0].runtimeNanos, pair[1].runtimeNanos))
                        .count();
                long losses = pairs.stream().filter(pair -> isFaster(pair[1].runtimeNanos, pair[0].runtimeNanos))
                        .count();
                long sizeWins = pairs.stream()
                        .filter(pair -> pair[0].scriptSize() < pair[1].scriptSize()).count();
                long sizeLosses = pairs.stream()
                        .filter(pair -> pair[0].scriptSize() > pair[1].scriptSize()).count();
                long costWins = pairs.stream()
                        .filter(pair -> pair[0].perceivedCost() < pair[1].perceivedCost()).count();
                long costLosses = pairs.stream()
                        .filter(pair -> pair[0].perceivedCost() > pair[1].perceivedCost()).count();
                boolean hasCosts = pairs.stream().noneMatch(pair -> Double.isNaN(pair[0].perceivedCost())
                        || Double.isNaN(pair[1].perceivedCost()));
                html.append("<tr><td>").append(escape(first)).append("</td><td>").append(escape(second))
                        .append("</td><td>").append(pairs.size()).append("</td><td>").append(wins)
                        .append("</td><td>").append(pairs.size() - wins - losses).append("</td><td>")
                        .append(losses).append("</td><td>").append(sizeWins).append("</td><td>")
                        .append(pairs.size() - sizeWins - sizeLosses).append("</td><td>")
                        .append(sizeLosses).append("</td>");
                if (hasCosts)
                    html.append("<td>").append(costWins).append("</td><td>")
                            .append(pairs.size() - costWins - costLosses).append("</td><td>").append(costLosses)
                            .append("</td></tr>");
                else
                    html.append("<td></td><td></td><td></td></tr>");
            }
        }
        html.append("</table>");
    }

    /** Whether a runtime is faster than another one by more than the measurement noise. */
    static boolean isFaster(long runtime, long other) {
        long gap = other - runtime;
        return gap >= RUNTIME_TIE_NANOS && gap >= RUNTIME_TIE_RATIO * runtime;
    }

    private static void appendCaseDetails(StringBuilder html, List<Measurement> measurements) {
        html.append("<h2>Per-case details</h2><table><tr><th>Dataset</th><th>Case</th>")
                .append("<th>Algorithm</th><th>Runtime (ms)</th><th>Script size</th>")
                .append("<th>Insert</th><th>Delete</th><th>Update</th><th>Move</th>")
                .append("<th>Node cost</th><th>Perceived cost</th></tr>");
        measurements.stream().sorted(Comparator.comparing(Measurement::dataset)
                .thenComparing(Measurement::caseName).thenComparing(Measurement::algorithm)).forEach(value ->
                html.append("<tr><td>").append(escape(value.dataset)).append("</td><td>")
                        .append(escape(value.caseName)).append("</td><td>").append(escape(value.algorithm))
                        .append("</td><td>").append(format(value.runtimeNanos / 1_000_000.0)).append("</td><td>")
                        .append(value.scriptSize()).append("</td><td>").append(value.insertions).append("</td><td>")
                        .append(value.deletions).append("</td><td>").append(value.updates).append("</td><td>")
                        .append(value.moves).append("</td><td>").append(formatCost(value.nodeCost))
                        .append("</td><td>").append(formatCost(value.perceivedCost)).append("</td></tr>"));
        html.append("</table>");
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

    private static void appendFiveNumberSummary(StringBuilder html, double[] values) {
        java.util.Arrays.sort(values);
        for (double percentile : new double[] {0, 0.25, 0.5, 0.75, 1}) {
            html.append("<td>").append(format(percentile(values, percentile))).append("</td>");
        }
    }

    private static void appendFiveNumberHeaders(StringBuilder html) {
        html.append("<th>Min</th><th>Q1</th><th>Median</th><th>Q3</th><th>Max</th>");
    }

    private static String formatCost(double value) {
        return Double.isNaN(value) ? "" : format(value);
    }

    private static String format(double value) {
        return String.format(Locale.ROOT, "%.3f", value);
    }

    private static String escape(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;");
    }

    record Measurement(String dataset, String caseName, String algorithm, long runtimeNanos,
                       long scriptSize, long insertions, long deletions, long updates, long moves,
                       double nodeCost, double perceivedCost) {
    }

    record Run(String name, List<Measurement> measurements) {
    }
}
