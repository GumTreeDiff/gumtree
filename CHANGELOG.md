# Changelog of GumTree

## v5.0.0 (Hemlock)

### Highlights
* `gumtree-mutual`, a new version of `gumtree-simple-stable`, is the default matcher
* Webdiff is redesigned: new tree diff, code diff and text diff views, dark mode, and navigation between changes and files
* `tuidiff` shows the diff of two files or folders in the terminal, and works with `git difftool -d`
* `htmldiff` shows the diff of two files or folders in a single page, and a GitHub action (`.github/actions/htmldiff`) uses it for pull requests
* New generators for Kotlin, Kotlin scripts, Groovy and Gradle files, and for C and C++ with Eclipse CDT
* The generators were checked language by language, and see many changes that they ignored

### Breaking changes for users
* GumTree requires Java 25 or later, instead of 17
* The default matcher is `gumtree-mutual` instead of `gumtree-simple`. By default, it matches a node with its best candidate whatever their similarity (a `bu_minsim` of 0, NaN restores the threshold adapted to their sizes)
* The `gumtree-simple-stable` and `gumtree-simple-auto` matchers are renamed `gumtree-mutual` and `gumtree-auto`
* `gumtree-auto` keeps the configuration of lowest perceived cost instead of the shortest edit script
* Remove many matchers: `gumtree-assignment`, `gumtree-contextual`, `gumtree-simple-id`, `gumtree-hybrid-id`, `gumtree-simple-auto-st`, `longestCommonSequence`, `change-distiller`, `theta`, `rted-theta` (its AGPL-3.0 license is incompatible with LGPL-3.0) and all the other `-theta` matchers, with the `cd_*` properties
* The tree-sitter generators are renamed from `<language>-treesitter-ng` to `<language>-treesitter`, for instance `python-treesitter`
* Remove the `js-rhino` generator, which failed on much of the modern JavaScript, and the `java-cdjdt` generator
* Remove `swingdiff`, replaced by the tree diff of webdiff, and the `cluster` client
* Webdiff has a tree diff (`/tree-diff`), a code diff (`/code-diff`, formerly monaco) and a text diff (`/text-diff`, formerly monaco-native). The classic, Mergely and edit script views are removed: use `htmldiff` and `textdiff` for the first and the last
* The trees of CSS, JSON, XML, YAML and all the tree-sitter languages have different types or labels. In particular, the XML trees have general types, such as `xml-element` and `xml-attribute`, with the names as leaves, and an `xml-document` as root, and the root of the YAML trees is `YamlStream`
* The command line rejects unknown options and invalid arguments, with exit code 2
* The `XML` format of `parse` is the one that GumTree can read back, formerly `FULLXML`. The former `XML`, without the positions, is `COMPACTXML`
* In the JSON of `textdiff`, a node is an object with its `type`, `label`, `pos` and `length` instead of a text such as `SimpleName: a [16,17]`

### Breaking changes for the API
* The command line is parsed with picocli: the clients have a constructor without arguments and declare their options with annotations, the `Option` class is removed, and `AbstractDiffClient` is no longer generic
* The actions are immutable: `Action.setNode` is removed
* `Diff.compute` rejects an unknown matcher with an `IllegalArgumentException` instead of using the default one, and `Matchers.getMatcherWithFallback` is removed
* `MappingStore.addMapping` throws an `IllegalArgumentException` when a node is already mapped to another one, and `removeMapping` ignores nodes that are not mapped together
* `ChawatheScriptGenerator.initWith` and `generate` are private: use `computeActions`
* `LineReader.positionFor(line, column)` is renamed `offsetFor`, and invalid positions throw an `IllegalArgumentException` instead of returning -1
* Remove `TreeClassifier`, its implementations and the `Diff` methods creating them: use `Diff.srcChanges` and `dstChanges`, which list the changed nodes with their counterparts
* Remove the classes and methods that GumTree did not use: `ImmutableTree`, `MatrixDebugger`, `MultiMappingStore`, `ActionClusterFinder`, `TreeUtils.leafIterator`, `MappingStore.hasUnmappedSrcChildren` and `hasUnmappedDstChildren`
* Remove `TreeContext.createFakeTree`, `Registry.findByClass`, `SimilarityMetrics.overlapSimilarity` and `AbstractJdtVisitor.getCurrentParent`, also unused
* Hide internal classes: the XML writers of `core`, `AssociationMap`, `HashBasedMapper`, `PriorityTreeQueue`, `MappingComparators`, the HTML views of `client.diff`, and the CSS and JavaParser visitors
* The classes of the renamed matchers are `MutualGumtree`, `AutoGumtree` and `MutualBottomUpMatcher` (formerly `SimpleGumtreeStable`, `SimpleGumtreeAuto` and `SimpleMarriageBottomUpMatcher`), and those of the removed ones are removed
* The rules of the tree-sitter generators are in `AbstractTreeSitterNgGenerator.rules()`, which replaces `rules.yml` and `getLanguageName()`
* `XmlTreeGenerator` moves to the `com.github.gumtreediff.gen.xml` package
* Remove the `gen.js` and `gen.antlr3` modules
* Webdiff runs on the HTTP server of the JDK instead of SparkJava: `WebDiff.createServer` replaces `configureSpark`

### Clients
* `htmldiff` aligns the lines of both files, numbers them, folds the unchanged ones, has shortcuts to visit the changes and works offline. It compares folders (`--no-far-lines` makes the page smaller), and compares the lines of the files that cannot be parsed
* Webdiff's tree diff shows both syntax trees side by side, with the mapped nodes on the same row, linked to the code
* Webdiff's code diff scrolls both sides together, and highlights a selected moved or updated node with its counterpart
* Webdiff's text diff has syntax highlighting, shows whitespace-only changes and collapses the long unchanged regions
* Webdiff has shortcuts to visit the changes (`n` / `p`) and the files (`N` / `P`), to search (⌘F / Ctrl+F), and to list them all (`?`)
* Webdiff's settings offer the matcher, the generator, bundled monospace fonts, and palettes for the change colors, including a colorblind-friendly one
* Webdiff and the directory comparator pair moved and renamed files, like git (`--rename-threshold`, `--no-renames`), and detect binary files. Webdiff shows images side by side
* Webdiff works offline, without loading Bootstrap and jQuery from CDNs, and reports a port already in use and invalid options
* The labels of `dotdiff` are configurable and keep their original content
* The command line suggests the closest command on a typo, and accepts `--`, `--option=value` and case-insensitive formats
* `list properties` shows the properties that the matchers accept
* New GumTree logo

### Generators
* Add Kotlin generators based on the Kotlin compiler for `.kt` files (`kotlin-psi`, the default) and `.kts` files (`kotlin-script-psi`)
* Add a generator for Groovy and Gradle files (`groovy-apache`), based on the parser of Apache Groovy
* Add generators for C and C++ based on Eclipse CDT (`c-cdt` and `cpp-cdt`), tree-sitter remaining the default
* The tree-sitter generators are 2 to 10 times faster
* The tree-sitter generators leave out the keywords and punctuation that carry no information, turn a change of operator into an update, and keep the code inside strings, such as the `{user}` of `f"hi {user}"` in Python
* The JavaScript generator accepts `.jsx`, `.mjs` and `.cjs` files, and the C++ one `.cxx`, `.hxx` and `.H` files
* The JavaParser generator accepts the syntax added since Java 11, such as records, and the JDT one accepts `module-info.java`
* The JSON generator is in the distribution and on Maven Central

### Matchers and edit scripts
* `gumtree-mutual` keeps the most labels when it matches similar siblings, so that a statement inserted before others no longer shifts them all
* `gumtree-pq` gives the children of its matched nodes a last chance matching, like the other GumTree matchers
* The top-down phase is about twice as fast, the bottom-up phase of `gumtree-simple` and `gumtree-mutual` 30% faster, and `gumtree-auto` uses 45% less CPU time
* The edit scripts are generated much faster when a node has thousands of children, and use much less memory on long sequences
* Add edit costs to compare the mappings of matchers: `PerceivedEditCost` weighs the changes as a reader perceives them, `NodeEditCost` counts the changed nodes

### Fixes
* Fix the generators that ignored some changes: JDT (text blocks, `a.B` to `a.B.*` in imports, `? extends` to `? super`), JavaParser (operators, `extends` to `implements`), CSS (at-rules such as `@media`, `!important`, comments), YAML (anchors, tags, quotes, comments), XML (comments, all that precedes the root), JSON (`1` to `"1"`), and tree-sitter (such as `a[b:]` to `a[:b]` in Python)
* Fix the YAML generator, which failed on files with several documents and misread the keys after an alias
* Fix the JSON generator, which failed on `null`, gave no tree for an empty file and nested the fields following an object or an array inside it
* Fix the C# tree-sitter generator, which never handled `.cs` files and competed with the C generator for `.c` files
* Fix the positions of the CSS, JSON, XML, YAML, srcML and tree-sitter generators, in particular after an emoji or a non-ASCII character, and those of `LineReader` and `FakeTree`
* Fix the matchers that could map a node twice (`gumtree-classic`, `gumtree-hybrid`, `xy`), map two roots of different types, or crash when a whole file is copied or nested in the other version
* Fix the `xy` matcher, whose mappings could change from one run to the next
* Fix the edit scripts, which missed the update or the move of the root, and some deletions, and left the destination root attached to a fake parent
* Fix `InsertDeleteChawatheScriptGenerator`, whose scripts could insert or delete a node twice
* Fix `Action`, which had no `hashCode`: equal actions were duplicated in a `HashSet`
* Fix the views, which ignored a leaf inserted or deleted along with its parent when a sibling was kept
* Fix `textdiff`, which crashed in JSON and XML when a whole tree is inserted as the root, and listed the matches in an order that could change
* Fix `parse` with several files, which printed only the first tree and failed to write them to the `-o` directory
* Fix the errors on a file or an `-x` command that does not give a tree in the XML format of GumTree
* Fix `setOption(bu_minsim, …)`, rejected by the matchers that use it, and webdiff, where a matcher chosen in the settings kept the defaults of those used before it
* Fix the directory comparator, which did not skip hidden files and did not sort the files by path

### Distribution and benchmark
* The distribution keeps the size of the previous version despite the new parsers, as it leaves out the library code that GumTree does not use
* The Maven modules expose the `core` module, so that depending on a generator is enough to compile with its trees
* The Docker image is published for each release with a tag for its version, `latest` being the last release instead of the last nightly build. It is based on Ubuntu 26.04 and has srcML 1.2.0
* The benchmark compares `mutual`, `simple` and `pq` by default. It warms up the matchers, interleaves their runs so that none is favored, and times each one 3 times per case (`-Pruns`, `-PwarmUp`)
* The benchmark report analyzes the latest run, or the one given by `-Preport=<file.csv>`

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
