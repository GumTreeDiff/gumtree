<h1 align="center"><img src="doc/gumtree-logo-name.svg" alt="GumTree" width="400"></h1>

GumTree is a diff tool that understands the syntax of your code. Compared with a line-based diff:
* the changes follow the structure of the code, not its lines,
* it finds the code that is moved or renamed, not only deleted and inserted.

[![Build, Test and Deploy GumTree](https://github.com/GumTreeDiff/gumtree/actions/workflows/build-test-gumtree.yml/badge.svg)](https://github.com/GumTreeDiff/gumtree/actions/workflows/build-test-gumtree.yml)

![Code diff of a Java file where a method is extracted](https://github.com/GumTreeDiff/gumtree/raw/main/doc/screenshots/screenshot-2.png)

## Quick start

Install GumTree with [Homebrew](https://brew.sh), or [in another way](https://github.com/GumTreeDiff/gumtree/wiki/Getting-Started#install) (ZIP file, Docker, sources):

```
brew install GumTreeDiff/gumtree/gumtree
```

Compare two files or two folders, then open http://localhost:4567 in your browser:

```
gumtree webdiff old.java new.java
```

Or see your changes in a Git repository:

```
git config --global difftool.gumtree.cmd 'gumtree webdiff "$LOCAL" "$REMOTE"'
git difftool -d -t gumtree
```

## Documentation

The [wiki](https://github.com/GumTreeDiff/gumtree/wiki) explains how to use GumTree:
* [Getting started](https://github.com/GumTreeDiff/gumtree/wiki/Getting-Started): install it and read a first diff
* [Commands](https://github.com/GumTreeDiff/gumtree/wiki/Commands): all the commands, with their options and shortcuts
* [Git and other tools](https://github.com/GumTreeDiff/gumtree/wiki/VCS-Integration): Git, Jujutsu and GitHub pull requests
* [Languages](https://github.com/GumTreeDiff/gumtree/wiki/Languages): what GumTree can parse
* [Java API](https://github.com/GumTreeDiff/gumtree/wiki/GumTree-API): use GumTree in your programs

If you have a question, please use the [discussions](https://github.com/GumTreeDiff/gumtree/discussions) instead of opening an issue.

## What it looks like

### In the browser

`gumtree webdiff` lists the changed files of two folders, and finds the renamed ones:

![List of the changed files of two folders](https://github.com/GumTreeDiff/gumtree/raw/main/doc/screenshots/screenshot-0.png)

The tree diff shows the syntax trees behind a diff, with the matched nodes on the same row:

![Tree diff of the same Java file, above its code](https://github.com/GumTreeDiff/gumtree/raw/main/doc/screenshots/tree-diff.png)

### In the terminal

`gumtree tuidiff` shows the same changes without leaving the terminal:

![Diff of the same Java file in the terminal](https://github.com/GumTreeDiff/gumtree/raw/main/doc/screenshots/tuidiff.png)

### In a single page

`gumtree htmldiff` writes the diff in one HTML file, that you can keep or send. It can also show the changes of your [pull requests on GitHub](https://github.com/GumTreeDiff/gumtree/wiki/VCS-Integration#github-pull-requests).

![Diff of the same Java file in an HTML page](https://github.com/GumTreeDiff/gumtree/raw/main/doc/screenshots/htmldiff.png)

## Supported languages

C, C++, C#, CSS, Go, Groovy, Haskell, Java, JavaScript, JSON, Kotlin, OCaml, PHP, Python, R, Ruby, Rust, Swift, TypeScript, XML, YAML, and [a few others](https://github.com/GumTreeDiff/gumtree/wiki/Languages). You can also [use your own parser](https://github.com/GumTreeDiff/gumtree/wiki/Commands#using-your-own-parser), or [add a language](https://github.com/GumTreeDiff/gumtree/wiki/Tree-sitter-Rules#adding-a-language).

## Citing GumTree

We are researchers, therefore if you use GumTree in an academic work we would be really glad if you cite the relevant articles among the ones in the following bibtex:

```bibtex
@inproceedings{DBLP:conf/kbse/FalleriMBMM14,
  author    = {Jean{-}R{\'{e}}my Falleri and
               Flor{\'{e}}al Morandat and
               Xavier Blanc and
               Matias Martinez and
               Martin Monperrus},
  title     = {Fine-grained and accurate source code differencing},
  booktitle = {{ACM/IEEE} International Conference on Automated Software Engineering,
               {ASE} '14, Vasteras, Sweden - September 15 - 19, 2014},
  pages     = {313--324},
  year      = {2014},
  url       = {http://doi.acm.org/10.1145/2642937.2642982},
  doi       = {10.1145/2642937.2642982}
}

@article{DBLP:journals/tse/MartinezFM23,
  author       = {Matias Martinez and
                  Jean{-}R{\'{e}}my Falleri and
                  Martin Monperrus},
  title        = {Hyperparameter Optimization for {AST} Differencing},
  journal      = {{IEEE} Trans. Software Eng.},
  volume       = {49},
  number       = {10},
  pages        = {4814--4828},
  year         = {2023},
  url          = {https://doi.org/10.1109/TSE.2023.3315935},
  doi          = {10.1109/TSE.2023.3315935},
  timestamp    = {Thu, 09 Nov 2023 21:13:48 +0100},
  biburl       = {https://dblp.org/rec/journals/tse/MartinezFM23.bib},
  bibsource    = {dblp computer science bibliography, https://dblp.org}
}

@inproceedings{DBLP:conf/icse/FalleriM24,
  author       = {Jean{-}R{\'{e}}my Falleri and
                  Matias Martinez},
  title        = {Fine-grained, accurate and scalable source differencing},
  booktitle    = {Proceedings of the 46th {IEEE/ACM} International Conference on Software
                  Engineering, {ICSE} 2024, Lisbon, Portugal, April 14-20, 2024},
  pages        = {231:1--231:12},
  publisher    = {{ACM}},
  year         = {2024},
  url          = {https://doi.org/10.1145/3597503.3639148},
  doi          = {10.1145/3597503.3639148},
  timestamp    = {Mon, 24 Jun 2024 15:20:25 +0200},
  biburl       = {https://dblp.org/rec/conf/icse/FalleriM24.bib},
  bibsource    = {dblp computer science bibliography, https://dblp.org}
}
```
