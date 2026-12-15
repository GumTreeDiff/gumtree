# Changelog of GumTree

## Unreleased
* `gumtree-hybrid` reuses the bottom-up phase of `gumtree-simple` instead of its own copy
* Fix `setOption(bu_minsim, …)`, rejected by `gumtree-simple`, `gumtree-stable`, `gumtree-pq` and `gumtree-hybrid` although they use it
* Fix the edit script generator and the webdiff label highlighting running out of memory on long sequences: they use Myers' LCS algorithm, in linear space
* Fix the scrollbar marks of the webdiff tree view, which could stay blank or show the previous diff until the window was resized: Monaco erased them when it resized their canvas as the page settled
* Fix webdiff, where a matcher chosen in the settings kept the defaults of the matchers used before it, and could give their diff: `GumtreeProperties.tryConfigure` no longer stores the default value it returns, so the same properties can configure several matchers
* The benchmark report analyzes only the latest run instead of every CSV kept in `build/reports/benchmark`, one after the other. `-Preport=<file.csv>` analyzes another run
* **Breaking:** Remove `ImmutableTree`, a read-only copy of a tree that GumTree did not use
* The benchmark no longer favors the matchers listed last: each matcher runs once untimed on a case, then the timed runs interleave the matchers in an order that rotates from one case to the next. Before, the same matcher listed first was about 19% slower than listed second and slower on 87% of the cases. In the pairwise comparison of the report, a runtime only wins when it is at least 10% and 50 µs faster, which two copies of the same matcher are on 5% of the cases
* The benchmark times each matcher 3 times per case instead of 5, and `-Pruns=N` sets that number: on 600 Java and Python cases, the medians of 5 runs were no steadier from one benchmark to the next than those of 3. The analysis reads reports with any number of runs
* The benchmark compares `stable`, `simple` and `pq` by default instead of only `stable` (`-Pmatchers` still selects the matchers)
* The benchmark runs the matchers untimed on the first 20 cases of each dataset before measuring (`-PwarmUp=N`, 0 to disable), and computes the tree metrics before timing the matchers: the first Defects4J cases were timed 45% too slow, and the first matcher of each case paid for the metrics
* **Breaking:** GumTree now requires Java 25 or later
* **Breaking:** Removed the `rted-theta` matcher and the RTED algorithm, whose AGPL-3.0 license is incompatible with GumTree's LGPL-3.0
* **Breaking:** The command line is parsed with picocli. Clients have a no-argument constructor and declare their options with picocli annotations, the `Option` class is removed, and `AbstractDiffClient` is no longer generic
* The command line reports invalid arguments in one line with exit code 2 instead of a stack trace, rejects unknown options instead of taking them for files, suggests the closest command on a typo, and accepts `--`, `--option=value`, case-insensitive formats, and `-v` / `-C` after the command
* Fix `parse` with several files, which printed only the first tree, and failed to write them to the `-o` directory (each now goes to its file name plus the format extension)
* `list properties` shows the matcher properties accepted by `-M` and the `gt.srcml.path` system property, instead of a stale list
* **Breaking:** Remove the `cluster` client and the `ActionClusterFinder` it used, along with the jgrapht dependency
* Webdiff rejects an invalid port or rename threshold instead of ignoring it
* **Breaking:** Webdiff runs on the JDK's built-in HTTP server instead of SparkJava, which is no longer maintained and depended on an end-of-life Jetty. This drops the `spark-core` and `slf4j-nop` dependencies. `WebDiff.configureSpark` is replaced by `createServer`, which returns a `WebServer` to start
* Fix the C# tree-sitter generator, which never handled `.cs` files and competed with the C generator for `.c` files
* **Breaking:** Remove the `gen.antlr3` module and its `antlr3-conv` build convention: ANTLR 3 is no longer maintained and no generator used it
* **Breaking:** `XmlTreeGenerator` moves from the `com.github.gumtreediff.gen.json` package to `com.github.gumtreediff.gen.xml`, so that the `gen.xml` and `gen.json` jars no longer share a package
* The JSON generator (`gen.json`) is published to Maven Central like the other generators
* The Kotlin PSI generator (`kotlin-psi`) is the default for `.kt` files by priority: the tree-sitter one (`kotlin-treesitter-ng`) drops to high priority instead of tying with it
* **Breaking:** Remove the `longestCommonSequence`, `change-distiller-theta` and `gumtree-simple-id-theta` matchers, along with the `LcsMatcher` and `ChangeDistillerParallelLeavesMatcher` classes
* **Breaking:** Remove the `gumtree-simple-auto-st` matcher, the single-threaded copy of the auto matcher, which gives the same mappings, and its `SimpleGumtreeAutoMt` class
* Fix the edit script generators, which left the destination tree's root attached to a fake parent: the root was no longer a root for the matchers and scripts run afterwards on the same trees, and threads sharing the trees could see it change
* `gumtree-auto` is about 45% cheaper in CPU time (20% faster on a multi-core machine) for the same mappings: it runs the top-down phase once per `st_minprio` value and computes one edit script per distinct set of mappings
* An edit cost to compare the mappings of matchers (`com.github.gumtreediff.actions.cost`): `PerceivedEditCost` weighs the changes as a reader perceives them, from an `EditSummary` of blocks of deleted and inserted nodes, blocks of moves with their context and updates with their plausibility. It favors few, large and coherent changes without letting a deletion and an insertion of everything pass for a good diff. `NodeEditCost` counts the changed nodes
* **Breaking:** `gumtree-auto` keeps the configuration of lowest `PerceivedEditCost` instead of the shortest simplified edit script, which favored coarse diffs, and also tries a `bu_minsim` of 0 (its values are now 0.1, 0.2, 0.4, 0.6 and 0). On 400 Java and Python file pairs, its diffs changed 1.3% fewer nodes than those of `gumtree-stable`, where they changed 44% more
* The bottom-up phases of `gumtree-simple` and `gumtree-stable` are about 30% faster for the same mappings: similarities use the cached subtree sizes and post-order positions instead of listing descendants, candidates that cannot reach the best similarity are skipped, and fully mapped subtrees are not visited again. The top-down phase is about twice as fast too: it no longer copies descendants or recomputes positions to order ambiguous candidates, and mapping stores are created at the size of the trees instead of growing
* **Breaking:** Remove the `change-distiller` and `theta` matchers, the `ChangeDistillerLeavesMatcher`, `ChangeDistillerBottomUpMatcher` and `IdenticalSubtreeMatcherThetaA` classes, and the `cd_labsim`, `cd_maxleaves`, `cd_structsim1` and `cd_structsim2` properties.
* Fix the `xy` matcher, whose mappings could change from one run to the next: it broke ties between candidates in hash order. It now takes the first candidate in the order of the source nodes
* Fix the `xy` matcher, which could map several source nodes to the same destination node: its last chance matching paired children already mapped. It now only considers the unmapped children, so it matches more of them and its edit scripts are 6% shorter on Java files
* **Breaking:** Remove the ChangeDistiller-style Java generator (`java-cdjdt`, `CdJdtTreeGenerator`), along with the ChangeDistiller code it contained (`EntityType`, Apache-2.0)
* **Breaking:** Remove the `gumtree-assignment` and `gumtree-contextual` matchers added in v4.1.0, along with the `AssignmentMatcher`, `ContextualMatcher` and `HungarianAlgorithm` classes: on Java and Python files, they were slower than `gumtree-stable` and gave longer edit scripts
* **Breaking:** Remove the `gumtree-simple-id` and `gumtree-hybrid-id` matchers and the `IdMatcher` class. The ids of the JDT generators, which they used, only shortened the edit scripts of `gumtree-stable` by 1% on Java files. The JDT generators still set the `id` metadata
* **Breaking:** Remove the `gumtree-classic-theta` matcher and the MTDiff optimizations it used (`LcsOptMatcherThetaB`, `UnmappedLeavesMatcherThetaC`, `InnerNodesMatcherThetaD`, `LeafMoveMatcherThetaE`, `CrossMoveMatcherThetaF`): it was much slower than `gumtree-stable` and gave longer edit scripts, and the optimizations make `gumtree-stable` worse
* **Breaking:** `gumtree-stable` (formerly `gumtree-simple-stable`) is the default matcher instead of `gumtree-simple`: its diffs changed 3.6% fewer nodes than those of `gumtree-simple` and their `PerceivedEditCost` was 2.4% lower, on the 3,679 file pairs of the four benchmark datasets, for about 40% more matching time. The auto matcher is renamed `gumtree-auto` (formerly `gumtree-simple-auto`). Their classes are renamed `CompositeMatchers.StableGumtree`, `AutoMatchers.AutoGumtree` and `StableBottomUpMatcher` (formerly `SimpleGumtreeStable`, `SimpleGumtreeAuto` and `SimpleMarriageBottomUpMatcher`)
* `gumtree-pq` gives the children of its matched nodes a last chance matching once its rounds end, like the other GumTree matchers, which brings its diffs close to those of `gumtree-stable`
* **Breaking:** `gumtree-stable` matches a node with its best candidate whatever their similarity by default (a `bu_minsim` of 0 instead of a threshold adapted to their sizes, still available with a `bu_minsim` of NaN): the stable marriage is what keeps out the poor matches, and the threshold only rejected small nodes whose children changed, and with them their ancestors. On 400 Java and Python file pairs, its diffs change 3.1% fewer nodes and their `PerceivedEditCost` is 1.1% lower
* Webdiff answers 404 instead of 500 for an unknown file id, serves file contents as plain text, and reports a port already in use as an error with exit code 1
* Enable native access for tree-sitter so the JDK no longer warns about restricted method calls
* Add an Eclipse CDT-based generator for C and C++ code
* Webdiff matcher and tree generator selection is available only on GumTree diff views
* Add a Kotlin PSI-based tree generator alongside the Kotlin tree-sitter generator
* Fix plugin discovery and restore the JSON generator in the CLI distribution
* Fix the CSS generator's node positions, which were one character too far
* Make DOT diff labels configurable and preserve their original content
* Tree-sitter generators are 2–10× faster, label multi-line nodes with their source text, and compute correct offsets after non-ASCII characters and byte order marks
* Webdiff's tree diff view (formerly the Monaco view) scrolls both sides together, aligned on unmoved code, highlights a selected moved or updated node with its counterpart, navigates changes with `n` / `p` (and `t` / `b` for top and bottom), marks only outermost changes in the scrollbar using the legend colors, and no longer shows node types on hover
* Remove Webdiff's Mergely view, which duplicated the text diff view (formerly monaco-native) and needed a CDN; the text diff view now has syntax highlighting
* Remove Webdiff's classic view; its page lives on in the `htmldiff` client, which now produces a fully standalone page that works offline (no Bootstrap, jQuery or toolbar, no node type tooltips)
* Webdiff no longer loads Bootstrap and jQuery from CDNs: its pages use a small bundled stylesheet, so they work offline, render in standards mode, and keyboard shortcuts work again on the file list and raw view
* Webdiff's views are named after what they show: tree diff, text diff and edit script (formerly monaco, monaco-native and raw), with matching URLs
* Webdiff's toolbar shows the color legend, previous / next change buttons, a settings dialog choosing the matcher and tree generator together (replacing the toolbar selectors), and a keyboard shortcuts help (`?`)
* Webdiff has a dark mode, including its editors and change colors: it follows the system, or a theme button forces light or dark (remembered by the browser)
* Webdiff's buttons are neutral except the main actions, Quit is red only on hover, and sync scroll is an on / off switch
* Webdiff shows code in JetBrains Mono by default and its settings offer Fira Code, Roboto Mono, Inconsolata or the system monospace font, and the code font size; these fonts are bundled (about 230 KB, SIL Open Font License) so they work offline, and ligatures are disabled so changed characters stay visible
* Webdiff's tree diff settings offer palettes for the change colors: classic, soft, ocean and colorblind-friendly (based on the Okabe-Ito palette), each in light and dark versions
* Fix webdiff's text diff, which could be edited and did not follow window resizing, and disable code folding in the tree diff, which broke scroll synchronization
* Webdiff's tree diff picks syntax highlighting from the file name, like the text diff, so it covers every language Monaco knows; both views drop the cursor and word highlights that competed with the change colors, and label their two sides for screen readers; the text diff shows whitespace-only changes and collapses long unchanged regions
* Update the bundled Monaco editor from 0.52.2 to 0.58.0
* Webdiff's tree and text diffs open Monaco's search on ⌘F / Ctrl+F from anywhere in the page, in the last clicked side, and list it in their keyboard help
* Webdiff's code panes, including the edit script, are framed with a thin header naming the side (before / after) and the file path relative to the compared folder, replacing the large file name titles
* Webdiff's file list and edit script are centered and capped in width on wide screens, while the tree and text diffs keep the whole window
* Webdiff's deleted and added files headings use the change colors of the chosen palette, in light and dark
* Webdiff's text diff uses the palette of change colors too, which its settings now offer
* Webdiff's file list is sorted by path, dims the folders so that file names stand out, and explains how to pair a deleted file with an added one
* New GumTree logo (`doc/gumtree-logo.svg`, and `doc/gumtree-logo-name.svg` with the name in JetBrains Mono): two trees whose nodes are matched, with a deleted subtree, an inserted subtree and a moved leaf in the webdiff colors; webdiff uses it as favicon and in the title of its file list
* Webdiff's file list opens a file's best view from its name, shows deleted and added files on their own (View), shows only the views that apply to each file, its main one highlighted (tree diff, or text diff when no tree generator handles it), mutes empty cards, and has a neutral Unpair button
* Webdiff pairs moved and renamed files automatically, like git: identical files (binary ones included) in a new "Moved or renamed files" card, edited ones among the modified files with their similarity; paths show what changed (`src/{old → new}/Foo.java`); `--rename-threshold` sets the minimum similarity (50% by default) and `--no-renames` disables it
* Webdiff marks binary files and disables their text views; images are shown as they are (before and after side by side when modified, with their dimensions and size), other binary files open in the browser
* The directory comparator can detect moved and renamed files (`detectRenames`) and tell binary files
* The directory comparator sorts its files by path and skips hidden files as intended (only hidden folders were skipped)

## v4.1.0
* Registries discover annotated matchers, generators, and clients when first accessed
* Added the contextual matcher (`gumtree-contextual`) to reduce edit script size
* Added the assignment matcher (`gumtree-assignment`), which uses global sibling alignment
* Webdiff pages can select the matcher used to compute diffs

## v4.0.0 (Ginkgo)
* New minimal distribution with zero non-java dependencies
* Vastly improved swing client with directory comparison, syntax highlighting, and more
* Update monaco
* Update bootstrap
* Update mergely
* New tree-sitter based tree generator with support for a wide range of languages with a java implementation
* Dropped external parsers that have a tree-sitter counterpart (except srcml)
* Vastly improved docker image of less than 300mb with a new arm64 version
* Benchmark now displays size differences on a boxplot
* Dotdiff displays actions on nodes using colors
* Default build command no longer test generators requiring external tools
* Test reports are uploaded in the CI
* Added citation file
* Simple is now the default matcher
* Added auto matchers which automatically select the best parameters for the input
* Native XML support
* Native YAML support
* Native JSON support
* Fix shortcuts in vanilla web diff view
* Replaced snakehtml by j2html for webdiff
* Totally reworked build system

## v3.0.0 (Ficus)

* Linereader can convert offset to line/column
* Maven packages now include javadoc and source
* New static html diff client (htmldiff) thanks to algomaster99
* Improved API documentation
* Monaco editor diff view now has 100% height 
* Fix missing positions in srcML parser
* Switched from Travis to Github actions for the CI
* Reworked benchmark to use defects4j and test for runtime and size regressions
* New parso-based python 3 compatible parser, replace the old pythonparser
* Docker image is now based upon ubuntu focal LTS
* Update of dependencies (ph-css, monaco-editor, rhino, javaparser, jdt, srcml)
* Integrated monaco native diff editor
* Fix position problem in javaparser generator
* Fix method invocation handling in jdt generator
* Add shortcuts and menubar to all webdiff views except mergely 
* Webdiff directory comparator only displays tree-diff buttons for files where parser are availables
* Webdiff command is compatible with -g option (except from the directory comparator)
* Update vanilla diff viewer to bootstrap v4
* Update mergely diff viewer to newest version of mergely
* TreeInsert and TreeDelete actions added
* Add brand new monaco-based diff viewer
* Improved docker container that can be integrated with git
* Update jdt, rhino and ph-css parsers
* Fix varargs representation in JDT
* Fix index problem in Chawathe's edit script generator
* Theta matchers are now installed by default

## v2.1.2 (Elm)
* New dockerfile to run GumTree
* Python tree generator
* JavaParser tree generator
* Several minor bugfixes

## v2.1.1 (Dogwood)
* New integration with antlr4 grammars
* Add matlab grammar

## v2.1.0 (Cedar)
* Improve the web diff view
* Integrate mergely to get a text diff from the web view
* Fix actions text formatter
* Add command list in Run client
* Fix bug to view a diff in the web client
* Add benchmark module to check output and performance of algorithms
* Add regression test to check the output of the matching algorithms
* Improve the tree API
* Automatically produce nightlies
* Add new srcML tree generator that can deal with C++, C, C# and Java files
* Add new css tree generator based on ph-css
* Fix no label bug in ruby tree generator
* Add custom options to furnish srcml and cgum paths
* Build script can exclude tests requiring an external tool
* Use sparkjava for the web client instead of NanoHTTPd
* Improve annotations for generators, clients and matchers
* Remove oudated css antlr tree generator
