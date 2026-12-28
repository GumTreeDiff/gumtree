# Changelog of GumTree

## Unreleased
* Webdiff has a new tree diff, which shows both syntax trees side by side with the mapped nodes on the same row, linked to the code. Buttons switch between the views of a file
* **Breaking:** The former tree diff of webdiff is renamed code diff (`/code-diff`, `CodeDiffView`), and its edit script view is removed (`textdiff` prints the edit script)
* **Breaking:** Remove `swingdiff` and its classes, along with the RSyntaxTextArea dependency: the tree diff of webdiff replaces it
* Add `tuidiff`, which shows the diff of two files or folders in the terminal, and works with `git difftool -d`
* **Breaking:** `WebDiff.DEFAULT_RENAME_THRESHOLD` moves to `RenameOptions.DEFAULT_THRESHOLD`
* `htmldiff` aligns the lines of both files, numbers them, folds the unchanged ones and has buttons and shortcuts to visit the changes, still in a single page
* `htmldiff` compares folders, with the list of the changed files and all their diffs in one page (`--no-far-lines` makes it smaller)
* `htmldiff` compares the lines of the files that have no tree generator or that cannot be parsed, instead of failing
* The Docker image is published for each release, with a tag for its version, and `latest` is the last release instead of the last nightly build
* **Breaking:** Remove the `gen.js` module and its `js-rhino` generator, which failed on much of the modern JavaScript: `js-treesitter-ng`, already the default, replaces it
* The Docker image is based on Ubuntu 26.04 and has srcML 1.2.0
* A GitHub action, `.github/actions/htmldiff`, shows the changes of a pull request in an `htmldiff` page
* The nodes selected in the code diff of `webdiff` keep the color of their change
* **Breaking:** `HtmlDiffView.build` takes the changed files as `FileEntry` objects, and a function computing their diffs
* **Breaking:** Remove `HtmlDiffBuilder`, which `htmldiff` no longer uses
* Webdiff has buttons and shortcuts (`N` and `P`) to go to the next and previous changed file without returning to the file list
* Fix the JSON generator, which failed on `null`, nested the fields following an object or array inside it, and gave too short positions
* Fix the positions of the YAML and srcML generators after an emoji, or any character that takes two Java chars
* Fix `LineReader`, which gave a wrong column for the offset of a newline and did not count a lone `\r` as the end of a line
* **Breaking:** `LineReader.positionFor(line, column)` is renamed to `offsetFor`, and invalid positions throw an `IllegalArgumentException` instead of returning -1
* Add a Kotlin script generator (`kotlin-script-psi`) for `.kts` files, including Gradle build files (`.gradle.kts`)
* Add a Groovy generator (`groovy-apache`) for `.groovy` files and Gradle build files (`.gradle`), based on the parser of Apache Groovy
* The distribution leaves out the code of the libraries that GumTree does not use
* Fix the JDT generator, which ignored the changes inside text blocks, from `a.B` to `a.B.*` in imports, and from `? extends` to `? super`
* Fix the CSS generator, which ignored the changes of at-rules such as `@media`, of `!important`, of comments and of the code its parser skips
* Fix the YAML generator, which failed on files with several documents, misread the keys after an alias, and ignored anchors, tags, quotes and comments
* Fix the XML generator, which ignored comments, processing instructions and all that precedes the root element, and gave wrong positions to `<a/>`
* The JSON generator tells `"1"` from `1`: the labels of the values are their source text, with the quotes
* **Breaking:** The XML trees have general types, such as `xml-element` and `xml-attribute`, with the names as leaves, and an `xml-document` as root
* **Breaking:** The root of the YAML trees is `YamlStream`, which contains the documents
* `textdiff` and `dotdiff` list the matches in the order of the source file, instead of an order that could change between two runs
* The JDT generator parses `module-info.java` files
* The tree-sitter generators leave out the keywords and punctuation that carry no information, in all the languages, and turn a change of operator into an update
* The JavaScript generator accepts `.jsx`, `.mjs` and `.cjs` files, and the default C++ generator `.cxx`, `.hxx` and `.H` files
* Fix the tree-sitter generators, which ignored some changes, such as `a[b:]` to `a[:b]` in Python, or in the strings of R and CMake
* The tree-sitter generators keep the code inside strings as nodes, such as the `{user}` of `f"hi {user}"` in Python
* **Breaking:** The rules of the tree-sitter generators are in `AbstractTreeSitterNgGenerator.rules()`, which replaces `rules.yml` and `getLanguageName()`
* The JavaParser generator (`java-javaparser`) accepts the syntax added since Java 11, such as records
* Fix the JavaParser generator, which ignored many changes, such as those of the operators or from `extends` to `implements`
* Depend on `fastutil-core` instead of the full `fastutil`, which makes the distribution about 17 MB smaller
* Fix the matchers mapping two nodes to the same one, and the edit script missing a deletion, when a whole file is nested in the other version
* Fix the matchers crashing when a whole file is copied several times in the other version
* Fix `gumtree-classic` and `gumtree-hybrid`, which could map a node twice
* The matchers no longer map two roots of different types, such as those of an empty and a non-empty Python file
* **Breaking:** `MappingStore.addMapping` throws an `IllegalArgumentException` when a node is already mapped to another one, and `removeMapping` ignores nodes that are not mapped together
* **Breaking:** Remove `MappingStore.hasUnmappedSrcChildren` and `hasUnmappedDstChildren`, which GumTree no longer used
* **Breaking:** Remove `MatrixDebugger`, which GumTree did not use
* **Breaking:** Remove `MultiMappingStore`, which GumTree no longer used
* **Breaking:** Remove `TreeUtils.leafIterator`, which GumTree no longer used and which missed leaves
* Fix the edit script, which missed the update or the move of the root, and some deletions when the roots are not mapped
* **Breaking:** `ChawatheScriptGenerator.initWith` and `generate` are now private: use `computeActions`
* Generate edit scripts much faster when a node has thousands of children
* `gumtree-pq` is about 10% faster
* Fix `InsertDeleteChawatheScriptGenerator`, whose scripts could insert or delete a node twice
* Fix `textdiff` crashing in JSON and XML when a whole tree is inserted as the root
* Fix `Action`, which had no `hashCode`: equal actions were duplicated in a `HashSet`
* **Breaking:** Actions are immutable: `Action.setNode`, which GumTree did not use, is removed
* Fix the positions of `FakeTree`, which started at its last child and ended at its first one
* Add `Diff.srcChanges` and `dstChanges`, which list the changed nodes of a tree with their counterparts
* **Breaking:** Remove `TreeClassifier`, its implementations and the `Diff` methods creating them: use `Diff.srcChanges` and `dstChanges`
* Fix the views and `tuidiff`, which ignored a leaf inserted or deleted along with its parent when a sibling was kept
* `gumtree-hybrid` reuses the bottom-up phase of `gumtree-simple` instead of its own copy
* Fix `setOption(bu_minsim, …)`, rejected by `gumtree-simple`, `gumtree-mutual`, `gumtree-pq` and `gumtree-hybrid` although they use it
* Fix the edit script generator and the webdiff label highlighting running out of memory on long sequences: they use Myers' LCS algorithm, in linear space
* Fix webdiff, where a matcher chosen in the settings kept the defaults of the matchers used before it: `GumtreeProperties.tryConfigure` no longer stores the default it returns
* The benchmark report analyzes only the latest run, or the one given by `-Preport=<file.csv>`
* **Breaking:** Remove `ImmutableTree`, a read-only copy of a tree that GumTree did not use
* The benchmark no longer favors the matchers listed last: after one untimed run each, the timed runs interleave the matchers in an order that rotates from case to case
* The benchmark times each matcher 3 times per case instead of 5 (`-Pruns=N` sets it)
* The benchmark compares `mutual`, `simple` and `pq` by default instead of only `mutual` (`-Pmatchers` still selects the matchers)
* The benchmark warms up the matchers on the first 20 cases of each dataset (`-PwarmUp=N`, 0 to disable) and computes the tree metrics before timing them
* **Breaking:** GumTree now requires Java 25 or later
* **Breaking:** Removed the `rted-theta` matcher and the RTED algorithm, whose AGPL-3.0 license is incompatible with GumTree's LGPL-3.0
* **Breaking:** The command line is parsed with picocli. Clients have a no-argument constructor and declare their options with picocli annotations, the `Option` class is removed, and `AbstractDiffClient` is no longer generic
* The command line reports invalid arguments in one line with exit code 2, rejects unknown options, suggests the closest command on a typo, and accepts `--`, `--option=value` and case-insensitive formats
* Fix `parse` with several files, which printed only the first tree and failed to write them to the `-o` directory
* `list properties` shows the matcher properties accepted by `-M` and the `gt.srcml.path` system property, instead of a stale list
* **Breaking:** Remove the `cluster` client and the `ActionClusterFinder` it used, along with the jgrapht dependency
* Webdiff rejects an invalid port or rename threshold instead of ignoring it
* **Breaking:** Webdiff runs on the JDK's built-in HTTP server instead of SparkJava, dropping `spark-core` and `slf4j-nop`. `WebDiff.configureSpark` is replaced by `createServer`
* Fix the C# tree-sitter generator, which never handled `.cs` files and competed with the C generator for `.c` files
* **Breaking:** Remove the `gen.antlr3` module and its `antlr3-conv` build convention: ANTLR 3 is no longer maintained and no generator used it
* **Breaking:** `XmlTreeGenerator` moves from the `com.github.gumtreediff.gen.json` package to `com.github.gumtreediff.gen.xml`, so that the `gen.xml` and `gen.json` jars no longer share a package
* The JSON generator (`gen.json`) is published to Maven Central like the other generators
* The Kotlin PSI generator (`kotlin-psi`) is the default for `.kt` files by priority: the tree-sitter one (`kotlin-treesitter-ng`) drops to high priority instead of tying with it
* **Breaking:** Remove the `longestCommonSequence`, `change-distiller-theta` and `gumtree-simple-id-theta` matchers, along with the `LcsMatcher` and `ChangeDistillerParallelLeavesMatcher` classes
* **Breaking:** Remove the `gumtree-simple-auto-st` matcher and its `SimpleGumtreeAutoMt` class, a single-threaded copy of the auto matcher
* Fix the edit script generators, which left the destination root attached to a fake parent, so it was no longer a root for later matchers and scripts on the same trees
* `gumtree-auto` uses about 45% less CPU time for the same mappings
* Add edit costs to compare the mappings of matchers (`com.github.gumtreediff.actions.cost`): `PerceivedEditCost` weighs the changes as a reader perceives them, `NodeEditCost` counts the changed nodes
* **Breaking:** `gumtree-auto` keeps the configuration of lowest `PerceivedEditCost` instead of the shortest edit script, and also tries a `bu_minsim` of 0
* The bottom-up phases of `gumtree-simple` and `gumtree-mutual` are about 30% faster and the top-down phase about twice as fast, for the same mappings
* **Breaking:** Remove the `change-distiller` and `theta` matchers, the `ChangeDistillerLeavesMatcher`, `ChangeDistillerBottomUpMatcher` and `IdenticalSubtreeMatcherThetaA` classes, and the `cd_labsim`, `cd_maxleaves`, `cd_structsim1` and `cd_structsim2` properties
* Fix the `xy` matcher, whose mappings could change from one run to the next
* Fix the `xy` matcher, which could map several source nodes to the same destination node
* **Breaking:** Remove the ChangeDistiller-style Java generator (`java-cdjdt`, `CdJdtTreeGenerator`), along with the ChangeDistiller code it contained (`EntityType`, Apache-2.0)
* **Breaking:** Remove the `gumtree-assignment` and `gumtree-contextual` matchers and the `AssignmentMatcher`, `ContextualMatcher` and `HungarianAlgorithm` classes
* **Breaking:** Remove the `gumtree-simple-id` and `gumtree-hybrid-id` matchers and the `IdMatcher` class (the JDT generators still set the `id` metadata)
* **Breaking:** Remove the `gumtree-classic-theta` matcher and its MTDiff optimizations (`LcsOptMatcherThetaB`, `UnmappedLeavesMatcherThetaC`, `InnerNodesMatcherThetaD`, `LeafMoveMatcherThetaE`, `CrossMoveMatcherThetaF`)
* **Breaking:** `gumtree-mutual` (formerly `gumtree-simple-stable`) is the default matcher instead of `gumtree-simple`, and `gumtree-simple-auto` is renamed `gumtree-auto`. Their classes are renamed `MutualGumtree`, `AutoGumtree` and `MutualBottomUpMatcher` (formerly `SimpleGumtreeStable`, `SimpleGumtreeAuto` and `SimpleMarriageBottomUpMatcher`)
* `gumtree-pq` gives the children of its matched nodes a last chance matching, like the other GumTree matchers
* **Breaking:** `gumtree-mutual` matches a node with its best candidate whatever their similarity by default (a `bu_minsim` of 0, NaN restores the threshold adapted to their sizes)
* `gumtree-mutual` keeps the most labels when it matches similar siblings, so that a statement inserted before others no longer shifts them all
* Webdiff answers 404 instead of 500 for an unknown file id, serves file contents as plain text, and reports a port already in use as an error with exit code 1
* Enable native access for tree-sitter so the JDK no longer warns about restricted method calls
* Add an Eclipse CDT-based generator for C and C++ code
* Webdiff matcher and tree generator selection is available only on GumTree diff views
* Add a Kotlin PSI-based tree generator alongside the Kotlin tree-sitter generator
* Fix plugin discovery and restore the JSON generator in the CLI distribution
* Fix the CSS generator's node positions, which were one character too far
* Make DOT diff labels configurable and preserve their original content
* Tree-sitter generators are 2–10× faster, label multi-line nodes with their source text, and compute correct offsets after non-ASCII characters and byte order marks
* Webdiff's tree diff view (formerly the Monaco view) scrolls both sides together, highlights a selected moved or updated node with its counterpart, and navigates changes with `n` / `p` (`t` / `b` for top and bottom)
* Remove Webdiff's Mergely view, which duplicated the text diff view (formerly monaco-native). The text diff view now has syntax highlighting
* Remove Webdiff's classic view. The `htmldiff` client still produces its page, now standalone and working offline
* Webdiff no longer loads Bootstrap and jQuery from CDNs, so its pages work offline
* Webdiff's views are named after what they show: tree diff, text diff and edit script (formerly monaco, monaco-native and raw), with matching URLs
* Webdiff's toolbar shows the color legend, previous / next change buttons, a settings dialog for the matcher and tree generator, and a keyboard shortcuts help (`?`)
* Webdiff has a dark mode, which follows the system or is forced by a theme button
* Webdiff's buttons are neutral except the main actions, Quit is red only on hover, and sync scroll is an on / off switch
* Webdiff shows code in JetBrains Mono by default, and its settings offer other bundled monospace fonts (SIL Open Font License) and the font size
* Webdiff's settings offer palettes for the change colors: classic, soft, ocean and colorblind-friendly (Okabe-Ito), each in light and dark
* Fix webdiff's text diff, which could be edited and did not follow window resizing
* Webdiff's tree diff picks syntax highlighting from the file name like the text diff, which shows whitespace-only changes and collapses long unchanged regions
* Update the bundled Monaco editor from 0.52.2 to 0.58.0
* Webdiff's tree and text diffs open Monaco's search on ⌘F / Ctrl+F from anywhere in the page, in the last clicked side, and list it in their keyboard help
* Webdiff's code panes have a thin header naming the side (before / after) and the file path, replacing the large file name titles
* Webdiff's file list and edit script are centered and capped in width on wide screens, while the tree and text diffs keep the whole window
* Webdiff's deleted and added files headings use the change colors of the chosen palette, in light and dark
* Webdiff's text diff uses the palette of change colors too, which its settings now offer
* Webdiff's file list is sorted by path, dims the folders so that file names stand out, and explains how to pair a deleted file with an added one
* New GumTree logo (`doc/gumtree-logo.svg` and `doc/gumtree-logo-name.svg`), used by webdiff as favicon and in its file list
* Webdiff's file list opens a file's best view from its name, shows only the views that apply to each file, and shows deleted and added files on their own
* Webdiff pairs moved and renamed files automatically, like git. `--rename-threshold` sets the minimum similarity (50% by default) and `--no-renames` disables it
* Webdiff marks binary files and disables their text views, and shows images before and after side by side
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
