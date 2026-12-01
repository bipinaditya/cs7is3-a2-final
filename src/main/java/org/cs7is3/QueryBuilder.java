package org.cs7is3;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import org.apache.lucene.analysis.Analyzer;
import org.apache.lucene.analysis.TokenStream;
import org.apache.lucene.analysis.tokenattributes.CharTermAttribute;
import org.apache.lucene.index.Term;
import org.apache.lucene.search.BooleanClause;
import org.apache.lucene.search.BooleanQuery;
import org.apache.lucene.search.BoostQuery;
import org.apache.lucene.search.Query;
import org.apache.lucene.search.TermQuery;

public final class QueryBuilder {
    private static final Pattern CLAUSE_SPLIT = Pattern.compile(
            "(?<=[.;!?])\\s+|\\s+(?=(?:but|however|except|unless)\\b)", Pattern.CASE_INSENSITIVE);

    private static final Pattern NEGATIVE = Pattern.compile(
            "\\b(not|irrelevant|non-relevant|nonrelevant|except|unless|neither|nor|exclud\\w*)\\b|n't\\b",
            Pattern.CASE_INSENSITIVE);

    private final Analyzer titleAnalyzer;
    private final Analyzer textAnalyzer;
    private final Config cfg;

    public QueryBuilder(Config cfg) {
        this.cfg = cfg;
        this.titleAnalyzer = new TextAnalyzer(cfg.spelling, cfg.stemmer, false);
        this.textAnalyzer = new TextAnalyzer(cfg.spelling, cfg.stemmer, true);
    }

    public Map<String, Float> termWeights(Topic topic) throws IOException {
        Map<String, Float> weights = new LinkedHashMap<>();
        add(weights, analyze(titleAnalyzer, topic.title()), cfg.wTitle);
        add(weights, analyze(textAnalyzer, topic.description()), cfg.wDesc);
        add(weights, analyze(textAnalyzer, positiveNarrative(topic.narrative())), cfg.wNarr);
        return weights;
    }

    public static String positiveNarrative(String narrative) {
        StringBuilder kept = new StringBuilder();
        for (String clause : CLAUSE_SPLIT.split(narrative)) {
            if (!NEGATIVE.matcher(clause).find()) {
                kept.append(clause).append(' ');
            }
        }
        return kept.toString().trim();
    }

    public static Query toQuery(Map<String, Float> weights) {
        BooleanQuery.Builder query = new BooleanQuery.Builder();
        for (Map.Entry<String, Float> e : weights.entrySet()) {
            if (e.getValue() <= 0) continue;
            Query term = new TermQuery(new Term(Indexer.CONTENTS, e.getKey()));
            query.add(new BoostQuery(term, e.getValue()), BooleanClause.Occur.SHOULD);
        }
        return query.build();
    }

    private static void add(Map<String, Float> weights, List<String> terms, float w) {
        if (w <= 0) return;
        for (String t : terms) {
            weights.merge(t, w, Float::sum);
        }
    }

    static List<String> analyze(Analyzer analyzer, String text) throws IOException {
        List<String> terms = new ArrayList<>();
        try (TokenStream ts = analyzer.tokenStream(Indexer.CONTENTS, text)) {
            CharTermAttribute term = ts.addAttribute(CharTermAttribute.class);
            ts.reset();
            while (ts.incrementToken()) {
                if (term.length() > 1) terms.add(term.toString());
            }
            ts.end();
        }
        return terms;
    }
}
