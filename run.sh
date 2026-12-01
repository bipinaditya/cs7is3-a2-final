#!/usr/bin/env bash
set -euo pipefail

COLLECTION=${1:?"Usage: ./run.sh <Assignment Two folder> <topics file> [qrels file]"}
TOPICS=${2:?"Usage: ./run.sh <Assignment Two folder> <topics file> [qrels file]"}
QRELS=${3:-}
TREC_EVAL=${TREC_EVAL:-trec_eval}
JAVA_OPTS="-Xmx3g"
JAR=target/cs7is3-search-1.0.0.jar

cd "$(dirname "$0")"

echo "== 1/4 Building ($JAR)"
mvn -q package

echo "== 2/4 Indexing (takes a few minutes)"
java $JAVA_OPTS -jar "$JAR" index --docs "$COLLECTION" --index index

echo "== 3/4 Searching"
mkdir -p results
java $JAVA_OPTS -jar "$JAR" search --index index --topics "$TOPICS" --output results/results.txt --numDocs 1000

if [ -n "$QRELS" ]; then
  echo "== 4/4 Evaluating"
  if command -v "$TREC_EVAL" >/dev/null 2>&1; then
    "$TREC_EVAL" -m map -m P.5,10,20 -m ndcg_cut.10,20 -m recall.1000 "$QRELS" results/results.txt
  else
    python3 scripts/evaluate.py "$QRELS" results/results.txt
  fi
else
  echo "== 4/4 No qrels given, skipping evaluation. Results: results/results.txt"
fi
