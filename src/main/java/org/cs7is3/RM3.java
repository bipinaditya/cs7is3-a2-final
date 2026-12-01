package org.cs7is3;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.apache.lucene.index.IndexReader;
import org.apache.lucene.index.Term;
import org.apache.lucene.index.TermVectors;
import org.apache.lucene.index.Terms;
import org.apache.lucene.index.TermsEnum;
import org.apache.lucene.search.ScoreDoc;
import org.apache.lucene.util.BytesRef;

public final class RM3 {
    private static final double MAX_DOC_FRACTION = 0.10;

    private RM3() {}

    public static Map<String, Float> expand(IndexReader reader, ScoreDoc[] firstPass,
                                            Map<String, Float> query, Config cfg) throws IOException {
        int n = Math.min(cfg.fbDocs, firstPass.length);
        if (n == 0) return query;

        double scoreSum = 0;
        for (int i = 0; i < n; i++) scoreSum += firstPass[i].score;

        Map<String, Double> relevanceModel = new HashMap<>();
        TermVectors termVectors = reader.termVectors();
        for (int i = 0; i < n; i++) {
            Terms terms = termVectors.get(firstPass[i].doc, Indexer.CONTENTS);
            if (terms == null) continue;
            Map<String, Long> tf = new HashMap<>();
            long docLength = 0;
            TermsEnum it = terms.iterator();
            BytesRef bytes;
            while ((bytes = it.next()) != null) {
                long freq = it.totalTermFreq();
                docLength += freq;
                String term = bytes.utf8ToString();
                if (usableTerm(term)) tf.put(term, freq);
            }
            if (docLength == 0) continue;
            double docWeight = firstPass[i].score / scoreSum;
            for (Map.Entry<String, Long> e : tf.entrySet()) {
                relevanceModel.merge(e.getKey(), docWeight * e.getValue() / docLength, Double::sum);
            }
        }

        List<Map.Entry<String, Double>> candidates = new ArrayList<>(relevanceModel.entrySet());
        candidates.sort(Map.Entry.<String, Double>comparingByValue().reversed());
        int numDocs = reader.numDocs();
        Map<String, Double> expansion = new LinkedHashMap<>();
        double expansionSum = 0;
        for (Map.Entry<String, Double> e : candidates) {
            if (expansion.size() >= cfg.fbTerms) break;
            int df = reader.docFreq(new Term(Indexer.CONTENTS, e.getKey()));
            if (df > MAX_DOC_FRACTION * numDocs) continue;
            expansion.put(e.getKey(), e.getValue());
            expansionSum += e.getValue();
        }

        double querySum = 0;
        for (float w : query.values()) querySum += w;

        Map<String, Float> expanded = new LinkedHashMap<>();
        for (Map.Entry<String, Float> e : query.entrySet()) {
            expanded.put(e.getKey(), (float) (cfg.origWeight * e.getValue() / querySum));
        }
        for (Map.Entry<String, Double> e : expansion.entrySet()) {
            float w = (float) ((1 - cfg.origWeight) * e.getValue() / expansionSum);
            expanded.merge(e.getKey(), w, Float::sum);
        }
        return expanded;
    }

    private static boolean usableTerm(String t) {
        if (t.length() < 2 || t.length() > 20) return false;
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (!((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9'))) return false;
        }
        return true;
    }
}
