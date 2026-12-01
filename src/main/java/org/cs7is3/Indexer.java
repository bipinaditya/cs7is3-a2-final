package org.cs7is3;

import java.io.IOException;
import java.nio.file.FileVisitOption;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

import org.apache.lucene.document.Document;
import org.apache.lucene.document.Field;
import org.apache.lucene.document.FieldType;
import org.apache.lucene.document.StringField;
import org.apache.lucene.document.TextField;
import org.apache.lucene.index.IndexWriter;
import org.apache.lucene.index.IndexWriterConfig;
import org.apache.lucene.store.Directory;
import org.apache.lucene.store.FSDirectory;

public final class Indexer {
    public static final String DOCNO = "docno";
    public static final String CONTENTS = "contents";

    private static final FieldType CONTENTS_TYPE = new FieldType(TextField.TYPE_NOT_STORED);
    static {
        CONTENTS_TYPE.setStoreTermVectors(true);
        CONTENTS_TYPE.freeze();
    }

    private Indexer() {}

    public static void index(Path docsDir, Path indexDir) throws Exception {
        run(docsDir, indexDir, new Config());
    }

    public static void run(Path collectionDir, Path indexDir, Config cfg) throws Exception {
        List<Path> files = findCollectionFiles(collectionDir);
        if (files.isEmpty()) {
            throw new IllegalArgumentException("No ft/, fr94/, fbis/ or latimes/ files found under " + collectionDir
                    + " - pass the 'Assignment Two' folder that contains them.");
        }
        System.out.printf("Indexing %d files from %s into %s%n", files.size(), collectionDir, indexDir);

        IndexWriterConfig iwc = new IndexWriterConfig(new TextAnalyzer(cfg.spelling, cfg.stemmer));
        iwc.setOpenMode(IndexWriterConfig.OpenMode.CREATE);
        iwc.setRAMBufferSizeMB(256);

        long start = System.currentTimeMillis();
        AtomicInteger count = new AtomicInteger();
        int threads = Math.max(1, Math.min(4, Runtime.getRuntime().availableProcessors()));
        ExecutorService pool = Executors.newFixedThreadPool(threads);

        try (Directory dir = FSDirectory.open(indexDir);
             IndexWriter writer = new IndexWriter(dir, iwc)) {
            List<Future<?>> jobs = new ArrayList<>();
            for (Path file : files) {
                jobs.add(pool.submit(() -> {
                    for (DocParser.ParsedDoc d : DocParser.parseFile(file)) {
                        writer.addDocument(toLuceneDoc(d));
                        int n = count.incrementAndGet();
                        if (n % 50000 == 0) System.out.printf("  %,d documents%n", n);
                    }
                    return null;
                }));
            }
            for (Future<?> job : jobs) job.get();
            writer.commit();
        } finally {
            pool.shutdown();
        }
        System.out.printf("Indexed %,d documents in %.1f minutes%n",
                count.get(), (System.currentTimeMillis() - start) / 60000.0);
    }

    static Document toLuceneDoc(DocParser.ParsedDoc d) {
        Document doc = new Document();
        doc.add(new StringField(DOCNO, d.docno(), Field.Store.YES));
        doc.add(new Field(CONTENTS, d.title() + "\n" + d.body(), CONTENTS_TYPE));
        return doc;
    }

    static List<Path> findCollectionFiles(Path root) throws IOException {
        Set<String> sources = Set.of("ft", "fr94", "fbis", "latimes");
        try (Stream<Path> paths = Files.walk(root, FileVisitOption.FOLLOW_LINKS)) {
            return paths.filter(Files::isRegularFile)
                    .filter(p -> {
                        Path rel = root.relativize(p);
                        String name = p.getFileName().toString().toLowerCase();
                        boolean inSourceFolder = false;
                        for (int i = 0; i < rel.getNameCount() - 1; i++) {
                            String folder = rel.getName(i).toString();
                            if (folder.equals("__MACOSX")) return false;
                            if (sources.contains(folder.toLowerCase())) inSourceFolder = true;
                        }
                        return inSourceFolder && !name.startsWith("read") && !name.startsWith(".");
                    })
                    .sorted()
                    .toList();
        }
    }
}
