package org.cs7is3;

public final class Config {
    public boolean spelling = true;

    public String stemmer = "porter";

    public String model = "bm25";

    public float k1 = 0.5f;

    public float b = 0.9f;

    public float mu = 1000f;

    public float wTitle = 1.0f;
    public float wDesc = 0.3f;
    public float wNarr = 0.2f;

    public boolean rm3 = true;

    public int fbDocs = 10;

    public int fbTerms = 50;

    public float origWeight = 0.5f;

    public int numResults = 1000;
    public String runTag = "cs7is3-a2";

    public static Config parse(String[] args, int from) {
        Config c = new Config();
        for (int i = from; i < args.length; i++) {
            String name = args[i];
            if (name.equals("--no-spelling")) { c.spelling = false; continue; }
            if (name.equals("--no-rm3")) { c.rm3 = false; continue; }
            if (!name.startsWith("--") || i + 1 >= args.length) {
                throw new IllegalArgumentException("Bad option: " + name);
            }
            String v = args[++i];
            switch (name.substring(2)) {
                case "stemmer" -> c.stemmer = v;
                case "model" -> c.model = v;
                case "k1" -> c.k1 = Float.parseFloat(v);
                case "b" -> c.b = Float.parseFloat(v);
                case "mu" -> c.mu = Float.parseFloat(v);
                case "wTitle" -> c.wTitle = Float.parseFloat(v);
                case "wDesc" -> c.wDesc = Float.parseFloat(v);
                case "wNarr" -> c.wNarr = Float.parseFloat(v);
                case "fbDocs" -> c.fbDocs = Integer.parseInt(v);
                case "fbTerms" -> c.fbTerms = Integer.parseInt(v);
                case "origWeight" -> c.origWeight = Float.parseFloat(v);
                case "numResults" -> c.numResults = Integer.parseInt(v);
                case "runTag" -> c.runTag = v;
                default -> throw new IllegalArgumentException("Unknown option: " + name);
            }
        }
        return c;
    }

    @Override
    public String toString() {
        return String.format("model=%s k1=%.2f b=%.2f | wTitle=%.2f wDesc=%.2f wNarr=%.2f"
                        + " | rm3=%s fbDocs=%d fbTerms=%d origWeight=%.2f | spelling=%s stemmer=%s",
                model, k1, b, wTitle, wDesc, wNarr, rm3, fbDocs, fbTerms, origWeight, spelling, stemmer);
    }
}
