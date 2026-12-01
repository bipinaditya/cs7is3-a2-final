# CS7IS3 Assignment 2 – Lucene search engine

Indexes the assignment collection (Financial Times, Federal Register 94, FBIS,
LA Times – 528,155 documents) with Apache Lucene 9.9.2 (the version on the grading machine), turns each topic into a
query automatically, and writes the top 1,000 documents per topic in
`trec_eval` format.

**Result on the Phase-1 qrels (`qrels.assignment2.part1`, topics 401-425):
MAP 0.4010, P@10 0.684, Recall@1000 0.831.** Tuning topics (301-400): MAP 0.3212.
The last change (subject tags, step 6 below) was decided on the tuning topics
only; the Phase-1 qrels were used just to check it afterwards.

All settings were tuned on a separate set of topics (TREC-6/7, topics
301-400, same documents) and only *checked* on the Phase-1 qrels, so the
system should hold up on the hidden topics 426-450 too.

---

## 1. Quick start

Requirements: Java 17 or newer, Maven, and `trec_eval` (only for evaluation).
The project follows the course starter layout: package `org.cs7is3`,
entry point `org.cs7is3.App`, jar `target/cs7is3-search-1.0.0.jar`.

```bash
./run.sh "<path to Assignment Two folder>" <topics file> [qrels file]      # Mac / Linux
run.bat "<path to Assignment Two folder>" <topics file> [qrels file]      # Windows

# e.g. on a Mac with everything in Downloads:
./run.sh ~/Downloads/"Assignment Two" ~/Downloads/topics ~/Downloads/qrels.assignment2.part1
```

`run.sh` builds the jar, builds the index (`index/`), runs all 50 topics
(`results/results.txt`, 50 x 1,000 lines) and, if you pass a qrels file,
prints MAP / P@5,10,20 / nDCG / Recall@1000. If `trec_eval` is not on your
PATH: `TREC_EVAL=/path/to/trec_eval ./run.sh ...`
(`python3 scripts/evaluate.py <qrels> <run>` gives the same numbers without `trec_eval`.)

Running the steps by hand (these are the grader's commands):

```bash
mvn package                                                  # -> target/cs7is3-search-1.0.0.jar
java -Xmx3g -jar target/cs7is3-search-1.0.0.jar index  --docs "<Assignment Two folder>" --index index
java -Xmx3g -jar target/cs7is3-search-1.0.0.jar search --index index --topics <topics file> \
     --output results/results.txt --numDocs 1000
trec_eval -m map -m P.10 <qrels file> results/results.txt
```

Indexing takes about 2-4 minutes (index ≈ 730 MB);
searching all 50 topics takes a few seconds.

### Options

The defaults are the final settings, so no options are needed. They exist
for experiments (e.g. for the report) and go after the grader options,
e.g. `search --index index --topics topics --output r.txt --no-rm3`:

| Option | Default | Meaning |
|---|---|---|
| `--no-spelling` | (on) | turn off British→American normalisation. Use it for **index and search** |
| `--stemmer porter\|kstem\|none` | porter | stemmer. Use the same value for index and search |
| `--model bm25\|lmd` | bm25 | ranking function (`lmd` = Dirichlet language model, `--mu`) |
| `--k1`, `--b` | 0.5, 0.9 | BM25 parameters |
| `--wTitle`, `--wDesc`, `--wNarr` | 1.0, 0.3, 0.2 | weight of words from each topic field |
| `--no-rm3` | (on) | turn off pseudo-relevance feedback |
| `--fbDocs`, `--fbTerms`, `--origWeight` | 10, 50, 0.5 | RM3: feedback documents, expansion terms, weight of the original query |

---

## 2. How it works

```
collection files ─► DocParser ─► Indexer ─► Lucene index   (docno | contents + term vectors)
                       (TextAnalyzer: tokenise, lower-case, British→American, stop words, Porter)

topics file ─► Topic ─► QueryBuilder ─► BM25 search ─► RM3 expansion ─► BM25 search ─► results.txt
               title × 1.0 + description × 0.3 + positive narrative × 0.2
```

| File | What it does |
|---|---|
| `App.java` | Command line used by the grader: `index --docs D --index I` and `search --index I --topics T --output O [--numDocs N]`. Any extra options go to `Config`. (The course starter's own App.java calls `Indexer.index(docs, index)` and `Searcher.search(index, topics, output, numDocs)`, which use the same defaults.) |
| `Config.java` | Every setting and its tuned default, plus the `--option value` parser. |
| `DocParser.java` | Splits each file into `<DOC>`s with regular expressions (the files are SGML, not XML). Takes `DOCNO`, the title (`HEADLINE` for FT/LA Times, `TI` for FBIS, `DOCTITLE` for FR94) and `TEXT`, plus the subject tags LA Times (`SUBJECT`, `GRAPHIC`) and FT (`CO`, `IN`, `CN`) add to articles. Removes FR94 `<!-- PJG -->` comments, SGML entities, the FT "FT 14 MAY 91 /" headline prefix and the FBIS "Language: … Article Type:BFN [Text]" boilerplate. |
| `Indexer.java` | Parses the files in parallel and adds them to one Lucene index. Fields: `docno` (stored, exact) and `contents` (title + text, with term vectors so RM3 can read the terms of the feedback documents). |
| `TextAnalyzer.java` | StandardTokenizer → possessive removal → ASCII folding → lower case → `U.S.`→`us` → **British→American spelling** → stop words → Porter stemmer. The same chain is used for documents and queries. |
| `BritishToAmericanFilter.java` | Replaces British spellings with American ones using `british_american.txt` (1,825 pairs: labour→labor, tyres→tires, organisation→organization, oestrogen→estrogen, …). |
| `Topic.java` | Reads `<top>` blocks into (number, title, description, narrative). |
| `QueryBuilder.java` | Weighted bag of words: title words × 1.0, description words × 0.3, narrative words × 0.2. Narrative clauses that describe *non*-relevant material ("… are not relevant") are dropped. Description and narrative also lose topic words such as "document", "relevant", "discuss" (`topic_stopwords.txt`). |
| `RM3.java` | Pseudo-relevance feedback: takes the top 10 documents, builds P(t\|R) = Σ P(t\|D)·weight(D), keeps the best 50 terms that occur in fewer than 10% of documents, and mixes them 50/50 with the original query. |
| `Searcher.java` | For each topic: query → BM25 search → RM3 → second BM25 search → writes `topic Q0 docno rank score tag`. Topics run in parallel. |

---

## 3. Why these choices (evidence)

### Tuning protocol (avoiding over-fitting)

The brief warns against over-fitting to the Phase-1 qrels. So all
parameters were chosen on **TREC-6 and TREC-7 ad-hoc topics 301-400** with
their official judgements (Congressional Record documents removed, as that
source is not in our collection). Those are different topics over the same
documents. The Phase-1 qrels were used only to check the result.

### What each component adds (MAP)

| Configuration | Dev: topics 301-400 | Phase 1: topics 401-425 |
|---|---|---|
| 1. BM25 (Lucene defaults k1=1.2, b=0.75), title only | 0.2038 | 0.2638 |
| 2. + description and positive narrative (weights 1 / 0.3 / 0.2) | 0.2605 | 0.3299 |
| 3. + tuned BM25 (k1=0.5, b=0.9) | 0.2669 | 0.3377 |
| 4. + RM3 pseudo-relevance feedback (10 docs, 50 terms, 0.5) | 0.3091 | 0.3812 |
| 5. + British→American spelling normalisation | 0.3108 | 0.3944 |
| 6. + index the subject tags (LA `SUBJECT`/`GRAPHIC`, FT `CO`/`IN`/`CN`) (**final**) | **0.3212** | **0.4010** (checked afterwards) |

Steps 1-5 help on both topic sets. Step 6 was added after the Phase-1
check and decided on the tuning topics only: it raised MAP on both TREC-6
(0.3322 → 0.3386) and TREC-7 (0.2894 → 0.3038), and 34 topics improved
against 18 that got worse. The Phase-1 qrels were not used to decide it;
checked afterwards, it also raised Phase-1 MAP from 0.3944 to 0.4010.

### British vs American spelling

The Financial Times (210k of the 528k documents) is written in British
English; the topics, the LA Times and the Federal Register use American
English. Porter does not join the two spellings (`organisation`→`organis`
but `organization`→`organ`; `tyres`→`tyre` but `tires`→`tire`), so FT
articles were invisible to some queries. The filter fixes this in the
index and in the queries.

Effect (average precision of single topics):

* Topic 419 *recycle, automobile tires*: 0.162 → **0.463** (FT writes "tyres")
* Topic 320 (dev) *undersea fiber optic cable*: 0.232 → **0.388** without RM3 (FT writes "fibre")
* Topic 414 *Cuba, sugar, exports*: 0.332 → 0.356
* MAP on Phase 1: 0.3812 → 0.3944. On the dev topics the average change is
  small (+0.002), because only a few dev topics contain such words.

The word list comes from the MIT-licensed
[American-British-English-Translator](https://github.com/hyperreality/American-British-English-Translator)
(`british_spellings.json`), lower-cased, plus 11 hand-added forms (e.g. fuelled, kerb, gaol).

### Things that were tried and **not** kept (dev MAP of the system before step 6 = 0.3108)

| Idea | Dev MAP | Why not kept |
|---|---|---|
| KStem instead of Porter | 0.3059 | slightly worse |
| Dirichlet language model (best μ = 300) + RM3 | 0.2876 | worse than BM25 |
| BM25 with Anserini's Robust04 values (k1=0.9, b=0.4) | 0.2865 | lower k1 / higher b suits our long queries |
| Extra boost for words in the headline | +0.0006 | no real gain |
| Title word pairs as sloppy phrases (proximity) | +0.003 | too small for the added code |
| Fusing title / title+desc / full-topic runs (CombSUM, RRF) | −0.012 or worse | the full-topic run alone is best |
| Requiring at least one title word in every result | +0.006 | helped 4 topics a lot but hurt 7; lower recall; worse on TREC-7 |
| Dropping common description/narrative words (df > 2-20%) | −0.005 to −0.024 | worse |
| RM3 variants (uniform doc weights, no numbers, term in ≥ 2 docs) | ≤ base | no gain |
| Nationality → country normalisation (German→Germany …) | +0.001 | no real gain |
| Fusing Porter and KStem runs (CombSUM) | +0.006 | better on TREC-7 but worse on TREC-6, so not robust |

### Limitations

* Some topics stay hard, e.g. 401 *foreign minorities, Germany* (AP 0.02):
  Porter turns "minorities" into "minor", which also matches "minor" in
  the sense of "small", and "Germany" (`germani`) does not match "German".
* RM3 is a gamble per topic: it raises MAP on average (+0.04) but can
  drift away from the topic (dev topic 320 drops from 0.39 to 0.20).
* The spelling list only covers known spelling pairs, not vocabulary
  differences (lorry/truck, petrol/gasoline).

---

## 4. References

* S. Robertson, H. Zaragoza. The Probabilistic Relevance Framework: BM25 and Beyond. *Foundations and Trends in IR*, 2009.
* V. Lavrenko, W. B. Croft. Relevance-Based Language Models. *SIGIR* 2001.
* N. Abdul-Jaleel et al. UMass at TREC 2004: Novelty and HARD. *TREC* 2004. (RM3)
* M. F. Porter. An algorithm for suffix stripping. *Program* 14(3), 1980.
* R. Krovetz. Viewing morphology as an inference process. *SIGIR* 1993. (KStem)
* C. Zhai, J. Lafferty. A Study of Smoothing Methods for Language Models Applied to Ad Hoc IR. *SIGIR* 2001.
* E. Voorhees, D. Harman. Overview of the Eighth Text REtrieval Conference (TREC-8). *TREC* 1999.
* P. Yang, H. Fang, J. Lin. Anserini: Enabling the Use of Lucene for Information Retrieval Research. *SIGIR* 2017.
* J. Lin et al. Toward Reproducible Baselines: The Open-Source IR Reproducibility Challenge. *ECIR* 2016.
* D. Metzler, W. B. Croft. A Markov Random Field Model for Term Dependencies. *SIGIR* 2005. (proximity idea)
