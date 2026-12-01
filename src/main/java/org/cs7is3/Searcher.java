package org.cs7is3;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;

import org.apache.lucene.index.DirectoryReader;
import org.apache.lucene.index.StoredFields;
import org.apache.lucene.search.IndexSearcher;
import org.apache.lucene.search.ScoreDoc;
import org.apache.lucene.search.TopDocs;
import org.apache.lucene.search.similarities.BM25Similarity;
import org.apache.lucene.search.similarities.LMDirichletSimilarity;
import org.apache.lucene.search.similarities.Similarity;
import org.apache.lucene.store.FSDirectory;

public final class Searcher {
    private Searcher() {}

    public static void search(Path indexDir, Path topicsFile, Path outputFile, int numDocs) throws IOException {
        Config cfg = new Config();
        cfg.numResults = numDocs;
        run(indexDir, topicsFile, outputFile, cfg);
    }

    public static void run(Path indexDir, Path topicsFile, Path runFile, Config cfg) throws IOException {
        List<Topic> topics = Topic.parseFile(topicsFile);
        System.out.printf("Searching %d topics with: %s%n", topics.size(), cfg);

        try (DirectoryReader reader = DirectoryReader.open(FSDirectory.open(indexDir))) {
            IndexSearcher searcher = new IndexSearcher(reader);
            searcher.setSimilarity(similarity(cfg));
            QueryBuilder queryBuilder = new QueryBuilder(cfg);

            String[] results = new String[topics.size()];
            IntStream.range(0, topics.size()).parallel().forEach(i -> {
                try {
                    results[i] = searchTopic(topics.get(i), reader, searcher, queryBuilder, cfg);
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            });

            if (runFile.toAbsolutePath().getParent() != null) {
                Files.createDirectories(runFile.toAbsolutePath().getParent());
            }
            try (PrintWriter out = new PrintWriter(Files.newBufferedWriter(runFile, StandardCharsets.UTF_8))) {
                for (String r : results) out.print(r);
            }
        }
        System.out.println("Results written to " + runFile);
    }

    static String searchTopic(Topic topic, DirectoryReader reader, IndexSearcher searcher,
                              QueryBuilder queryBuilder, Config cfg) throws IOException {
        Map<String, Float> weights = queryBuilder.termWeights(topic);
        TopDocs hits = searcher.search(QueryBuilder.toQuery(weights), cfg.numResults);

        if (cfg.rm3) {
            weights = RM3.expand(reader, hits.scoreDocs, weights, cfg);
            hits = searcher.search(QueryBuilder.toQuery(weights), cfg.numResults);
        }

        StringBuilder sb = new StringBuilder();
        StoredFields stored = searcher.storedFields();
        int rank = 1;
        for (ScoreDoc hit : hits.scoreDocs) {
            String docno = stored.document(hit.doc, Set.of(Indexer.DOCNO)).get(Indexer.DOCNO);
            sb.append(topic.id()).append(" Q0 ").append(docno).append(' ')
              .append(rank++).append(' ').append(hit.score).append(' ').append(cfg.runTag).append('\n');
        }
        return sb.toString();
    }

    static Similarity similarity(Config cfg) {
        return switch (cfg.model) {
            case "bm25" -> new BM25Similarity(cfg.k1, cfg.b);
            case "lmd" -> new LMDirichletSimilarity(cfg.mu);
            default -> throw new IllegalArgumentException("Unknown model: " + cfg.model);
        };
    }
}
