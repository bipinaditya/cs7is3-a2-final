package org.cs7is3;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class App {
    public static void main(String[] args) throws Exception {
        if (args.length == 0) usage();
        String command = args[0];

        String docs = null, index = null, topics = null, output = null, numDocs = null;
        List<String> rest = new ArrayList<>();
        for (int i = 1; i < args.length; i++) {
            String a = args[i];
            boolean hasValue = i + 1 < args.length;
            switch (a) {
                case "--docs" -> { if (hasValue) docs = args[++i]; else usage(); }
                case "--index" -> { if (hasValue) index = args[++i]; else usage(); }
                case "--topics" -> { if (hasValue) topics = args[++i]; else usage(); }
                case "--output" -> { if (hasValue) output = args[++i]; else usage(); }
                case "--numDocs" -> { if (hasValue) numDocs = args[++i]; else usage(); }
                default -> rest.add(a);
            }
        }
        Config cfg = Config.parse(rest.toArray(new String[0]), 0);
        if (numDocs != null) cfg.numResults = Integer.parseInt(numDocs);

        if (command.equals("index") && docs != null && index != null) {
            Indexer.run(Path.of(docs), Path.of(index), cfg);
        } else if (command.equals("search") && index != null && topics != null && output != null) {
            Searcher.run(Path.of(index), Path.of(topics), Path.of(output), cfg);
        } else {
            usage();
        }
    }

    private static void usage() {
        System.err.println("""
                Usage:
                  index  --docs DATASET_DIR --index INDEX_DIR [options]
                  search --index INDEX_DIR --topics TOPICS_FILE --output RUN_FILE [--numDocs 1000] [options]""");
        System.exit(1);
    }
}
