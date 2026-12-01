#!/usr/bin/env python3

import argparse
import math
from collections import defaultdict

def read_qrels(path):
    rel = defaultdict(dict)
    with open(path) as f:
        for line in f:
            p = line.split()
            if len(p) >= 4:
                rel[p[0]][p[2]] = int(p[3])
    return rel

def read_run(path):
    run = defaultdict(list)
    with open(path) as f:
        for line in f:
            p = line.split()
            if len(p) >= 6:
                run[p[0]].append((float(p[4]), p[2]))

    return {t: [d for _, d in sorted(rows, key=lambda x: (x[0], x[1]), reverse=True)][:1000]
            for t, rows in run.items()}

def topic_metrics(ranked, judged):
    relevant = {d for d, r in judged.items() if r > 0}
    R = len(relevant)
    if R == 0:
        return None
    hits, ap = 0, 0.0
    for i, d in enumerate(ranked, 1):
        if d in relevant:
            hits += 1
            ap += hits / i
    p = lambda k: sum(1 for d in ranked[:k] if d in relevant) / k
    dcg = sum((1 if d in relevant else 0) / math.log2(i + 1) for i, d in enumerate(ranked[:10], 1))
    idcg = sum(1 / math.log2(i + 1) for i in range(1, min(R, 10) + 1))
    return {
        "map": ap / R,
        "P_5": p(5),
        "P_10": p(10),
        "Rprec": sum(1 for d in ranked[:R] if d in relevant) / R,
        "ndcg_cut_10": dcg / idcg,
        "recall_1000": hits / R,
    }

def parse_topics(spec):
    if not spec:
        return None
    out = set()
    for part in spec.split(","):
        if "-" in part:
            a, b = part.split("-")
            out.update(str(i) for i in range(int(a), int(b) + 1))
        else:
            out.add(part)
    return out

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("qrels")
    ap.add_argument("runs", nargs="+")
    ap.add_argument("--topics", help="e.g. 401-425 or 401,405,410")
    ap.add_argument("--per-topic", action="store_true")
    a = ap.parse_args()
    qrels = read_qrels(a.qrels)
    keep = parse_topics(a.topics)
    names = ["map", "P_5", "P_10", "Rprec", "ndcg_cut_10", "recall_1000"]
    print("%-40s %s" % ("run", " ".join("%11s" % n for n in names)))
    for path in a.runs:
        run = read_run(path)
        per = {}
        for t, judged in qrels.items():
            if keep and t not in keep:
                continue
            m = topic_metrics(run.get(t, []), judged)
            if m:
                per[t] = m
        if not per:
            print(path, "no judged topics")
            continue
        mean = {n: sum(m[n] for m in per.values()) / len(per) for n in names}
        print("%-40s %s  (%d topics)" % (path[-40:], " ".join("%11.4f" % mean[n] for n in names), len(per)))
        if a.per_topic:
            for t in sorted(per):
                print("   %s %s" % (t, " ".join("%11.4f" % per[t][n] for n in names)))

if __name__ == "__main__":
    main()
