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
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with GumTree.  If not, see <http://www.gnu.org/licenses/>.
 *
 * Copyright 2020 Jean-Rémy Falleri <jr.falleri@gmail.com>
 */

package com.github.gumtree.benchmark;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

import org.atteo.classindex.ClassIndex;

import com.github.gumtreediff.actions.cost.EditCost;
import com.github.gumtreediff.actions.cost.NodeEditCost;
import com.github.gumtreediff.actions.cost.PerceivedEditCost;
import com.github.gumtreediff.actions.EditScript;
import com.github.gumtreediff.actions.EditScriptGenerator;
import com.github.gumtreediff.actions.SimplifiedChawatheScriptGenerator;
import com.github.gumtreediff.actions.model.Action;
import com.github.gumtreediff.actions.model.Delete;
import com.github.gumtreediff.actions.model.Insert;
import com.github.gumtreediff.actions.model.Move;
import com.github.gumtreediff.actions.model.TreeDelete;
import com.github.gumtreediff.actions.model.TreeInsert;
import com.github.gumtreediff.actions.model.Update;
import com.github.gumtreediff.gen.Register;
import com.github.gumtreediff.gen.SyntaxException;
import com.github.gumtreediff.gen.TreeGenerators;
import com.github.gumtreediff.gen.jdt.JdtTreeGenerator;
import com.github.gumtreediff.gen.treesitterng.PythonTreeSitterNgTreeGenerator;
import com.github.gumtreediff.io.DirectoryComparator;
import com.github.gumtreediff.matchers.AutoMatchers;
import com.github.gumtreediff.matchers.CompositeMatchers;
import com.github.gumtreediff.matchers.ConfigurationOptions;
import com.github.gumtreediff.matchers.GumtreeProperties;
import com.github.gumtreediff.matchers.MappingStore;
import com.github.gumtreediff.matchers.Matcher;
import com.github.gumtreediff.matchers.Matchers;
import com.github.gumtreediff.tree.TreeContext;
import com.github.gumtreediff.utils.Pair;

public class RunOnDataset {
    /** The system property giving the number of timed runs of each matcher on each case. */
    public static final String RUNS_PROPERTY = "gumtree.benchmark.runs";
    /** More runs do not make the medians steadier: the noise comes from one JVM run to the next. */
    private static final int DEFAULT_RUNS = 3;
    private static int timeMeasures;
    /** The system property giving the number of cases per dataset run untimed before measuring: 0 disables it. */
    public static final String WARM_UP_PROPERTY = "gumtree.benchmark.warmup";
    private static final int DEFAULT_WARM_UP_CASES = 20;
    /** The matchers benchmarked when none is given. */
    private static final List<String> DEFAULT_MATCHERS = List.of("stable", "simple", "pq");
    /** The number of changed nodes, reported as the nc column. */
    private static final EditCost NODE_COST = new NodeEditCost();
    /** The cost of the changes as a reader perceives them, reported as the pc column: lower is better. */
    private static final EditCost PERCEIVED_COST = new PerceivedEditCost();
    private static String ROOT_FOLDER;
    private static FileWriter OUTPUT;
    private static final List<MatcherConfig> configurations = new ArrayList<>();

    public static void main(String[] args) throws IOException {
        configurations.clear();
        initMatchers();

        if (args.length > 0 && (args[0].equals("--list-matchers") || args[0].equals("-l")
                || args[0].equals("--help") || args[0].equals("-h"))) {
            printAvailableMatchers();
            return;
        }

        if (args.length < 2) {
            System.err.println("Wrong command. Expected arguments: INPUT_FOLDER OUTPUT_FILE [MATCHERS...]. Got: "
                    + Arrays.toString(args));
            printAvailableMatchers();
            System.exit(1);
        }
        ROOT_FOLDER = new File(args[0]).getAbsolutePath();
        timeMeasures = Integer.getInteger(RUNS_PROPERTY, DEFAULT_RUNS);
        if (timeMeasures < 1) {
            throw new IllegalArgumentException("The number of runs must be at least 1, got " + timeMeasures);
        }
        installGenerators();

        File outputFile = new File(args[1]);
        if (outputFile.getParentFile() != null) {
            outputFile.getParentFile().mkdirs();
        }
        boolean append = Boolean.getBoolean("gumtree.benchmark.append");
        OUTPUT = new FileWriter(outputFile, append);

        if (!append) {
            StringBuilder header = new StringBuilder("dataset;case;algorithm;");
            for (int i = 1; i <= timeMeasures; i++) {
                header.append("t").append(i).append(";");
            }
            header.append("s;ni;nd;nu;nm;nc;pc");
            OUTPUT.append(header + "\n");
        }

        configurations.addAll(resolveMatchers(Arrays.asList(args).subList(2, args.length)));

        int limit = Integer.getInteger("gumtree.benchmark.limit", -1);
        runWarmUp(List.of(args[0]), configurations, Integer.getInteger(WARM_UP_PROPERTY, DEFAULT_WARM_UP_CASES));
        DirectoryComparator comparator = new DirectoryComparator(args[0] + "/before", args[0] + "/after");
        comparator.compare();
        int done = 0;
        int size = comparator.getModifiedFiles().size();
        int totalToRun = (limit > 0 && limit < size) ? limit : size;
        for (Pair<File, File> pair : comparator.getModifiedFiles()) {
            if (limit > 0 && done >= limit) {
                break;
            }
            done++;
            int pct = (int) (((float) done / (float) totalToRun) * 100);
            System.out.printf("\r%s %s%%  Done (%d/%d)", displayBar(pct), pct, done, totalToRun);
            try {
                handleCase(pair.first, pair.second, done);
            } catch (SyntaxException e) {
                System.out.println("\nProblem parsing " + pair.first.getPath());
            }
        }
        System.out.println();
        OUTPUT.close();
    }

    /**
     * Runs the matchers, the edit script generator and the edit costs untimed on the first cases of
     * each dataset, so that the JIT has compiled their code before the measures. The results are discarded.
     */
    public static void warmUp(List<String> datasets, List<String> matchers, int casesPerDataset) {
        initMatchers();
        installGenerators();
        runWarmUp(datasets, resolveMatchers(matchers), casesPerDataset);
    }

    private static void runWarmUp(List<String> datasets, List<MatcherConfig> configs, int casesPerDataset) {
        if (casesPerDataset <= 0) {
            return;
        }
        int done = 0;
        long checksum = 0;
        for (String dataset : datasets) {
            DirectoryComparator comparator = new DirectoryComparator(dataset + "/before", dataset + "/after");
            comparator.compare();
            int cases = 0;
            for (Pair<File, File> pair : comparator.getModifiedFiles()) {
                if (cases >= casesPerDataset) {
                    break;
                }
                cases++;
                try {
                    TreeContext srcT = TreeGenerators.getInstance().getTree(pair.first.getAbsolutePath());
                    TreeContext dstT = TreeGenerators.getInstance().getTree(pair.second.getAbsolutePath());
                    for (MatcherConfig config : configs) {
                        MappingStore mappings = config.instantiate().match(srcT.getRoot(), dstT.getRoot());
                        checksum += new SimplifiedChawatheScriptGenerator().computeActions(mappings).size();
                        checksum += (long) (NODE_COST.of(mappings) + PERCEIVED_COST.of(mappings));
                    }
                    done++;
                } catch (SyntaxException | IOException e) {
                    // A case that does not parse is skipped during the measures as well.
                }
            }
        }
        // The checksum keeps the results in use.
        System.out.printf("Warm-up: %d cases (%d)%n", done, checksum);
    }

    private static void installGenerators() {
        TreeGenerators.getInstance().install(
                JdtTreeGenerator.class, JdtTreeGenerator.class.getAnnotation(Register.class));
        TreeGenerators.getInstance().install(
                PythonTreeSitterNgTreeGenerator.class,
                PythonTreeSitterNgTreeGenerator.class.getAnnotation(Register.class));
    }

    /** Resolves matcher names, possibly comma-separated, defaulting to the default matchers when there is none. */
    private static List<MatcherConfig> resolveMatchers(List<String> names) {
        List<MatcherConfig> configs = new ArrayList<>();
        for (String arg : names) {
            for (String part : arg.split(",")) {
                if (!part.trim().isEmpty()) {
                    configs.add(resolveMatcher(part));
                }
            }
        }
        if (configs.isEmpty()) {
            DEFAULT_MATCHERS.forEach(name -> configs.add(resolveMatcher(name)));
        }
        return configs;
    }

    private static void initMatchers() {
        ClassIndex.getSubclasses(Matcher.class).forEach(gen -> {
            com.github.gumtreediff.matchers.Register a =
                    gen.getAnnotation(com.github.gumtreediff.matchers.Register.class);
            if (a != null) {
                Matchers.getInstance().install(gen, a);
            }
        });
    }

    private static Map<String, Supplier<MatcherConfig>> getPresets() {
        Map<String, Supplier<MatcherConfig>> presets = new LinkedHashMap<>();
        // The matchers with their registered defaults.
        presets.put("stable", () -> new MatcherConfig("stable", CompositeMatchers.StableGumtree::new));
        presets.put("simple", () -> new MatcherConfig("simple", CompositeMatchers.SimpleGumtree::new));
        presets.put("pq", () -> new MatcherConfig("pq", CompositeMatchers.PqGumtree::new));
        presets.put("auto", () -> new MatcherConfig("auto",
                AutoMatchers.AutoGumtree::new, new GumtreeProperties()));
        presets.put("hybrid", () -> new MatcherConfig("hybrid", CompositeMatchers.HybridGumtree::new));
        presets.put("classic", () -> new MatcherConfig("classic", CompositeMatchers.ClassicGumtree::new));
        presets.put("xy", () -> new MatcherConfig("xy", CompositeMatchers.XyMatcher::new));
        // Historical configurations, with the bottom-up size thresholds used in earlier experiments.
        presets.put("hybrid-100", () -> new MatcherConfig("hybrid-100",
                CompositeMatchers.HybridGumtree::new, mediumBuMinsize()));
        presets.put("opt-100", () -> new MatcherConfig("opt-100",
                CompositeMatchers.ClassicGumtree::new, mediumBuMinsize()));
        presets.put("opt-1000", () -> new MatcherConfig("opt-1000",
                CompositeMatchers.ClassicGumtree::new, largeBuMinsize()));
        return presets;
    }

    private static MatcherConfig resolveMatcher(String name) {
        String trimmed = name.trim();
        String key = trimmed.toLowerCase();
        Map<String, Supplier<MatcherConfig>> presets = getPresets();
        if (presets.containsKey(key)) {
            return presets.get(key).get();
        }

        Matcher m = Matchers.getInstance().getMatcher(trimmed);
        if (m != null) {
            return new MatcherConfig(trimmed, () -> Matchers.getInstance().getMatcher(trimmed));
        }
        m = Matchers.getInstance().getMatcher(key);
        if (m != null) {
            return new MatcherConfig(key, () -> Matchers.getInstance().getMatcher(key));
        }

        Class<? extends Matcher> matcherClass = tryLoadClass(trimmed);
        if (matcherClass != null) {
            return new MatcherConfig(matcherClass.getSimpleName(), () -> {
                try {
                    Constructor<? extends Matcher> ctor = matcherClass.getConstructor();
                    return ctor.newInstance();
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            });
        }

        throw new IllegalArgumentException("Unknown matcher: '" + name + "'. Available presets/matchers: "
                + String.join(", ", getAvailableMatcherNames()));
    }

    @SuppressWarnings("unchecked")
    private static Class<? extends Matcher> tryLoadClass(String className) {
        String[] candidates = new String[] {
            className,
            "com.github.gumtreediff.matchers." + className,
            "com.github.gumtreediff.matchers.CompositeMatchers$" + className,
            "com.github.gumtreediff.matchers.AutoMatchers$" + className
        };
        for (String candidate : candidates) {
            try {
                Class<?> clazz = Class.forName(candidate);
                if (Matcher.class.isAssignableFrom(clazz)) {
                    return (Class<? extends Matcher>) clazz;
                }
            } catch (ClassNotFoundException ignored) {
            }
        }
        return null;
    }

    private static List<String> getAvailableMatcherNames() {
        Set<String> names = new LinkedHashSet<>(getPresets().keySet());
        for (var entry : Matchers.getInstance().getEntries()) {
            names.add(entry.id);
        }
        return new ArrayList<>(names);
    }

    public static void printAvailableMatchers() {
        System.out.println("Available matcher presets:");
        for (String preset : getPresets().keySet()) {
            System.out.println("  - " + preset);
        }
        System.out.println("\nAvailable registered matcher IDs:");
        for (var entry : Matchers.getInstance().getEntries()) {
            System.out.println("  - " + entry.id);
        }
    }

    private static void handleCase(File src, File dst, int caseIndex) throws IOException {
        TreeContext srcT = TreeGenerators.getInstance().getTree(src.getAbsolutePath());
        TreeContext dstT = TreeGenerators.getInstance().getTree(dst.getAbsolutePath());
        // The metrics are computed lazily and cached: compute them now so that they
        // are not timed as part of the first matcher's first run.
        srcT.getRoot().getMetrics();
        dstT.getRoot().getMetrics();
        int count = configurations.size();
        Matcher[] matchers = new Matcher[count];
        MappingStore[] mappings = new MappingStore[count];
        long[][] times = new long[count][timeMeasures];
        // An untimed run of each matcher first: without it, the first matcher of each case
        // was about 19% slower than the same matcher run second, as it paid for the cold caches.
        for (int k = 0; k < count; k++) {
            matchers[k] = configurations.get(k).instantiate();
            mappings[k] = matchers[k].match(srcT.getRoot(), dstT.getRoot());
        }
        // The timed runs interleave the matchers, in an order that rotates from one case
        // to the next, so that no matcher is always the one that runs first.
        for (int i = 0; i < timeMeasures; i++) {
            for (int j = 0; j < count; j++) {
                int k = (j + caseIndex) % count;
                long startedTime = System.nanoTime();
                mappings[k] = matchers[k].match(srcT.getRoot(), dstT.getRoot());
                times[k][i] = System.nanoTime() - startedTime;
            }
        }
        String file = src.getAbsolutePath().substring(ROOT_FOLDER.length() + 1);
        for (int k = 0; k < count; k++) {
            writeResult(file, configurations.get(k).name, mappings[k], times[k]);
        }
    }

    private static void writeResult(String file, String matcher, MappingStore mappings, long[] times)
            throws IOException {
        Arrays.sort(times);
        EditScriptGenerator g = new SimplifiedChawatheScriptGenerator();
        EditScript s = g.computeActions(mappings);

        int nbIns = 0;
        int nbDel = 0;
        int nbMov = 0;
        int nbUpd = 0;
        for (Action a : s) {
            if (a instanceof Insert)
                nbIns++;
            else if (a instanceof Delete)
                nbDel++;
            else if (a instanceof Update)
                nbUpd++;
            else if (a instanceof Move)
                nbMov += a.getNode().getMetrics().size;
            else if (a instanceof TreeInsert)
                nbIns += a.getNode().getMetrics().size;
            else if (a instanceof TreeDelete)
                nbDel += a.getNode().getMetrics().size;
        }

        OUTPUT.append(new File(ROOT_FOLDER).getName() + ";");
        OUTPUT.append(file + ";");
        OUTPUT.append(matcher + ";");
        for (int i = 0; i < timeMeasures; i++)
            OUTPUT.append(times[i] + ";");
        int size = s.size();
        OUTPUT.append(size + ";");
        OUTPUT.append(nbIns + ";");
        OUTPUT.append(nbDel + ";");
        OUTPUT.append(nbUpd + ";");
        OUTPUT.append(nbMov + ";");
        OUTPUT.append(String.format(Locale.ROOT, "%.0f;%.2f%n", NODE_COST.of(mappings), PERCEIVED_COST.of(mappings)));
    }

    private static class MatcherConfig {
        public final String name;
        private final Supplier<Matcher> matcherFactory;
        private final GumtreeProperties props;

        public MatcherConfig(String name, Supplier<Matcher> matcherFactory, GumtreeProperties props) {
            this.name = name;
            this.matcherFactory = matcherFactory;
            this.props = props;
        }

        public MatcherConfig(String name, Supplier<Matcher> matcherFactory) {
            this.name = name;
            this.matcherFactory = matcherFactory;
            this.props = new GumtreeProperties();
        }

        public Matcher instantiate() {
            Matcher m = matcherFactory.get();
            m.configure(props);
            return m;
        }
    }

    private static GumtreeProperties mediumBuMinsize() {
        GumtreeProperties props = new GumtreeProperties();
        props.put(ConfigurationOptions.bu_minsize, 100);
        props.put(ConfigurationOptions.bu_minsim, 0.5);
        return props;
    }

    private static GumtreeProperties largeBuMinsize() {
        GumtreeProperties props = new GumtreeProperties();
        props.put(ConfigurationOptions.bu_minsize, 1000);
        props.put(ConfigurationOptions.bu_minsim, 0.5);
        return props;
    }

    private static String displayBar(int i) {
        StringBuilder sb = new StringBuilder();

        int x = i / 2;
        sb.append("|");
        for (int k = 0; k < 50; k++)
            sb.append(String.format("%s", ((x <= k) ? " " : "=")));
        sb.append("|");

        return sb.toString();
    }
}
