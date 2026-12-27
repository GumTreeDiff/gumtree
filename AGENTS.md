# Agent instructions for GumTree

## Build, test, and lint

Use the Gradle wrapper from the repository root. The build uses a Java 25 toolchain and the wrapper supplies Gradle.

```bash
# Build, test, Checkstyle, and package all subprojects
./gradlew build

# Run all verification tasks without assembling distributions
./gradlew check

# Run every test
./gradlew test

# Run one module's tests
./gradlew :core:test

# Run one test class or one test method
./gradlew :core:test --tests com.github.gumtreediff.tree.TestTree
./gradlew :core:test --tests 'com.github.gumtreediff.tree.TestTree.testIsRoot'

# Run Checkstyle for a module
./gradlew :core:checkstyleMain :core:checkstyleTest

# Build the runnable GumTree distribution
./gradlew :dist:shadowDistZip
```

Tests use JUnit Jupiter. The common `java-conv` convention in `buildSrc` applies the Java 25 toolchain, JUnit Platform, and the repository Checkstyle configuration (`gumtree_checkstyle.xml`, with suppressions in `checkstyle_ignore.xml`) to the Java modules. `gen.srcml` uses the external-test convention, so its tests are skipped unless `-PtestExternal` is supplied. They need the `srcml` executable, whose presence is not checked:

```bash
./gradlew -PtestExternal :gen.srcml:test
```

`runBenchmark` is finalized by `analyzeBenchmark`, which produces the HTML report (`build/reports/benchmark/analysis.html`) from the latest run's CSV in `build/reports/benchmark`; pass `-Preport=<file.csv>` (absolute, or relative to `benchmark/`) to analyze another run. `runBenchmark` accepts comma-separated dataset aliases, matcher IDs, and an optional limit; run only selected datasets when possible:

```bash
./gradlew :benchmark:listMatchers
./gradlew :benchmark:runBenchmark -Pbenchmarks=d4j,bip -Pmatchers=simple,classic -Plimit=10
./gradlew :benchmark:analyzeBenchmark
./gradlew :benchmark:analyzeBenchmark -Preport=build/reports/benchmark/benchmark-20261214-160850762.csv
```

The benchmark datasets are a Git submodule (`benchmark/datasets`) and may not be present in every checkout: fetch them with `git submodule update --init`.

## Architecture

GumTree is a Gradle multi-project Java application. A normal diff flows through the core API: a language-specific generator parses each input into a `TreeContext`; a matcher creates a `MappingStore` between the trees; and the Chawathe edit-script generator turns those mappings into insert, delete, update, and move actions. The `Diff` class coordinates this pipeline.

- `core` is the reusable differencing engine. It owns the tree model and I/O, generator/matcher registries, mapping stores, edit-action generation, and core algorithms.
- `gen.*` projects provide language-specific tree generators. Most depend on `core`; `gen.javaparser`, `gen.jdt`, `gen.cdt` (C/C++), `gen.kotlin`, `gen.groovy` (Groovy and Gradle build files), `gen.css`, `gen.json`, `gen.xml`, `gen.yaml`, and `gen.treesitter-ng` are in-process generators. `gen.srcml` adapts the external `srcml` process, while `gen.antlr4` provides a base class for ANTLR 4 generators, which no module currently uses and which is not in `dist`.
- `client` defines the command-line client framework and `client.diff` supplies diff clients and views (text, HTML/web, DOT, and directory comparison). `client.tui` adds `tuidiff`, the terminal client, based on TamboUI. `AlignedDiff`, in `client.diff`, holds the side by side layout of a diff, that `tuidiff` and `htmldiff` display.
- `dist` assembles the runnable CLI using `com.github.gumtreediff.client.Run` as its application entry point. Its Shadow distribution packages the selected generators and clients into the GumTree command-line archive.
- `benchmark` is a separate runner over Defects4J, GitHub Java/Python, and BugsInPy datasets and can generate a standalone HTML analysis report.

A module chooses where it is distributed, with one line for each place:

| Place | Modules | Set in |
|---|---|---|
| Maven Central | those applying `maven-conv` | the `plugins` of their own `build.gradle` |
| ZIP of the GitHub releases, and Docker image, which have the same content | the dependencies of `dist` | `dist/build.gradle` |

The exceptions are deliberate. `client.tui` is not on Maven, as it only holds a program. `gen.antlr4` is only on Maven, as a base class for other projects. `benchmark` is in neither. A module on Maven can only depend on others that are there too, which `verifyPublishedDependencies` (part of `check`) verifies. `release.yml` publishes the releases on GitHub, Maven Central and Docker Hub, and `nightly.yml` publishes the nightly release and the Maven snapshots. The nightly only builds the Docker image, without pushing it.

The project graph is declared in `settings.gradle`. New modules must be included there; a generator or client also needs to be added to the relevant `dist` dependencies if it is expected to be available in the packaged CLI.

## Repository-specific conventions

- Update `CHANGELOG.md` when a change is user-visible or otherwise relevant to project release notes. Add the entry under the appropriate unreleased or version section and follow the existing changelog style; do not add entries for internal-only refactoring, tests, or documentation changes unless they affect users or contributors.
- To trigger a release, set `projectsVersion` in `build.gradle` to the intended non-`SNAPSHOT` version and add the matching `## v<version>` section to `CHANGELOG.md`. Commit these release changes first, then push the `v<version>` Git tag pointing to that commit. The release workflow runs on pushed `v*` tags and proceeds only when the tag exactly matches `v` plus the non-`SNAPSHOT` `projectsVersion`; it builds the distribution, publishes to Maven Central, pushes the Docker image, and creates a GitHub release. After the release workflow succeeds, update the Homebrew formula by hand, then bump `projectsVersion` to the next development version ending in `-SNAPSHOT` in a follow-up commit.
- The Homebrew formula is in another repository, [GumTreeDiff/homebrew-gumtree](https://github.com/GumTreeDiff/homebrew-gumtree) (`Formula/gumtree.rb`). For each release that is not a pre-release, set its `url` and `sha256` to the ZIP of the GitHub release, and both of its Java versions (`openjdk@17` and `java_home_env("17")` for GumTree 4.1.0) to the one GumTree requires, 25 since 5.0.0. Then check it with `brew install` and `brew test`.
- Use Conventional Commits for commit messages: format them as `<type>[optional scope]: <description>` (for example, `fix(core): handle empty trees`). Use an appropriate type such as `feat`, `fix`, `docs`, `refactor`, `test`, `build`, `ci`, or `chore`; add a body or breaking-change footer when useful. When a commit fully resolves a GitHub issue, include a closing reference in the commit message, such as `Fixes #304`; use a non-closing reference such as `Refs #304` when the issue is related but not resolved.
- Runtime discovery is annotation-driven. Generator classes use `com.github.gumtreediff.gen.Register` with an ID and accepted filename patterns; matchers and clients have analogous `@Register` annotations. Each registry (`TreeGenerators`, `Matchers`, `Clients`) fills itself on the first call to its `getInstance()`, through `core`'s `utils.Registry`, which uses ClassIndex to discover the annotated subclasses. Preserve unique IDs, accepted extensions/patterns, and registration annotations when adding implementations.
- A generator is normally a small `gen.*` project layered on `core`; keep language parsing and conversion there rather than adding language-specific behavior to core. Follow the existing project convention files in `buildSrc` and declare the `core` project dependency explicitly.
- The packaged CLI relies on Shadow's merged service metadata and the `dist` dependency graph. If a new registered implementation is not present in `dist`, it may work in its module tests but will not be discoverable from the distribution. `:dist:verifyShadowJar` (part of `check`) fails the build when the shadow jar loses the ClassIndex or service metadata.
- The shadow jar leaves out the library classes that nothing refers to (`minimize` in `dist/build.gradle`), so a class that a library loads by its name can be missing from it. `TestMinimizedJar` compares the trees built with the jar and with the complete libraries: add a sample for each new language in `dist/src/test/resources/languages`. If it fails after a library update, exclude the library from `minimize`, or name the class as `LoadedByName` does in `gen.kotlin`.
- Tests are colocated with each module under `src/test/java`, with fixture files, when needed, under `src/test/resources`. Most generator tests use inline source strings instead. Keep language-specific fixtures and assertions with their generator module; keep algorithm and tree-model tests in `core`.
- External-process tests are intentionally opt-in through `-PtestExternal`; do not make normal `build` depend on locally installed tools.
- Benchmark selection is configured through Gradle properties: `-Pbenchmarks` (or `-Pdatasets`) chooses datasets, `-Pmatchers` chooses matcher presets/IDs (default `mutual,simple,pq`; the presets use the matchers' registered defaults), `-Plimit` caps cases, and `-Pruns` sets the number of timed runs of each matcher on each case (default 3, the report uses their median). Before measuring, the matchers run untimed on the first 20 cases of each selected dataset so that the JIT has compiled their code: `-PwarmUp=N` changes that number and `-PwarmUp=0` disables it. In the pairwise comparison, a runtime only wins when it is at least 10% and 50 µs faster, the noise between two copies of the same matcher. The dataset aliases are `d4j` (`defects4j`), `ghj` (`gh-java`), `ghp` (`gh-python`), and `bip` (`bugsinpy`), or `all` (the default); they are defined in `datasetDefinitions` in `benchmark/build.gradle`. Pass them through `-Pbenchmarks` rather than hard-coding dataset runner arguments.
- Judge matcher quality with the perceived cost (`pc` column, `PerceivedEditCost` with its default weights), checked against the node cost (`nc`). The script size (`s`) counts an inserted or deleted subtree as one action whatever its size, so it rewards coarse diffs and must not be used alone.
- Push and pull-request CI (`build-test-gumtree.yml`, through `reusable-build.yml`) runs only `./gradlew build`, and is skipped when only `doc/**` or Markdown files change. The benchmarks run only in `nightly.yml` (`:benchmark:runBenchmark -Pbenchmarks=d4j,ghj`), weekly on Sunday or on a manual dispatch that enables them. CI therefore does not benchmark a matcher change: run the relevant benchmarks locally before committing changes to matcher behavior, benchmark inputs, or the generated report.
