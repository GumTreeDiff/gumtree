<h1 align="center"><img src="doc/gumtree-logo-name.svg" alt="GumTree" width="400"></h1>

An awesome code differencing tool that you can [integrate with Git](https://github.com/GumTreeDiff/gumtree/wiki/VCS-Integration)!

## Status

[![Build, Test and Deploy GumTree](https://github.com/GumTreeDiff/gumtree/actions/workflows/build-test-gumtree.yml/badge.svg)](https://github.com/GumTreeDiff/gumtree/actions/workflows/build-test-gumtree.yml)

## Description

GumTree is a syntax-aware diff tool. It improves text-based diff tools in two important ways:
* the edit actions are always aligned with the syntax,
* it can detect moved or renamed elements in addition of deleted and inserted code.

## Documentation

To use GumTree, you can start by consulting the [Getting Started](https://github.com/GumTreeDiff/gumtree/wiki/Getting-Started) page from our [wiki](https://github.com/GumTreeDiff/gumtree/wiki). If you have a question to ask, please use GitHub's [discussions](https://github.com/GumTreeDiff/gumtree/discussions) instead of opening an issue.

## Screenshots

### In the browser

`gumtree webdiff` compares two files or two folders. For folders, it lists the changed files and finds the renamed ones:

![List of the changed files of two folders](https://github.com/GumTreeDiff/gumtree/raw/main/doc/screenshots/screenshot-0.png)

The code diff colors the deleted, added, moved and updated code:

![Code diff of a Java file where a method is extracted](https://github.com/GumTreeDiff/gumtree/raw/main/doc/screenshots/screenshot-2.png)

The tree diff shows the syntax trees behind it, with the mapped nodes on the same row:

![Tree diff of the same Java file, above its code](https://github.com/GumTreeDiff/gumtree/raw/main/doc/screenshots/tree-diff.png)

### In the terminal

`gumtree tuidiff` shows the same changes without leaving the terminal:

![Diff of the same Java file in the terminal](https://github.com/GumTreeDiff/gumtree/raw/main/doc/screenshots/tuidiff.png)

### In a single page

`gumtree htmldiff` writes the diff of two files or two folders in one HTML file, that you can keep or send. It needs no server. With Git, it can show all your changes:

```bash
git config --global difftool.htmldiff.cmd 'gumtree htmldiff -o diff.html "$LOCAL" "$REMOTE"'
git difftool --dir-diff --no-prompt --tool=htmldiff main
```

The page is `diff.html`, at the root of the repository. Until GumTree 5.0 is released, this needs the [nightly version](https://github.com/GumTreeDiff/gumtree/releases/tag/nightly).

![Diff of the same Java file in an HTML page](https://github.com/GumTreeDiff/gumtree/raw/main/doc/screenshots/htmldiff.png)

## In your pull requests

This GitHub workflow compares each pull request with GumTree:

```yaml
name: GumTree diff
on: pull_request
permissions:
  contents: read
jobs:
  htmldiff:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v7
        with:
          fetch-depth: 0
      - uses: GumTreeDiff/gumtree/.github/actions/htmldiff@main
```

The summary of its run has a link that opens the diff in the browser. Readers must be logged in to GitHub, and the page is deleted after 90 days by default. The [action](.github/actions/htmldiff/action.yml) describes its options.

## Supported languages

We already deal with a wide range of languages: C, Java, JavaScript, Python, R, Ruby. Click [here](https://github.com/GumTreeDiff/gumtree/wiki/Languages) for more details about the language we support.

More languages are coming soon, if you want to help contact [me](http://www.labri.fr/perso/falleri).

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
