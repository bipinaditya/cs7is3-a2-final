package org.cs7is3;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

import org.apache.lucene.analysis.Analyzer;
import org.apache.lucene.analysis.CharArrayMap;
import org.apache.lucene.analysis.CharArraySet;
import org.apache.lucene.analysis.LowerCaseFilter;
import org.apache.lucene.analysis.StopFilter;
import org.apache.lucene.analysis.TokenStream;
import org.apache.lucene.analysis.en.EnglishPossessiveFilter;
import org.apache.lucene.analysis.en.KStemFilter;
import org.apache.lucene.analysis.en.PorterStemFilter;
import org.apache.lucene.analysis.miscellaneous.ASCIIFoldingFilter;
import org.apache.lucene.analysis.pattern.PatternReplaceFilter;
import org.apache.lucene.analysis.standard.StandardTokenizer;

public final class TextAnalyzer extends Analyzer {
    private static final CharArrayMap<String> SPELLINGS =
            BritishToAmericanFilter.loadSpellings("/british_american.txt");

    private static final Pattern ACRONYM_DOT = Pattern.compile("(?<=\\p{L})\\.(?=\\p{L})");

    private final CharArraySet stopWords;
    private final boolean normaliseSpelling;
    private final String stemmer;

    public TextAnalyzer(boolean normaliseSpelling, String stemmer) {
        this(normaliseSpelling, stemmer, false);
    }

    public TextAnalyzer(boolean normaliseSpelling, String stemmer, boolean addTopicStopWords) {
        CharArraySet words = loadWordList("/stopwords.txt");
        if (addTopicStopWords) {
            words.addAll(loadWordList("/topic_stopwords.txt"));
        }
        this.stopWords = CharArraySet.unmodifiableSet(words);
        this.normaliseSpelling = normaliseSpelling;
        this.stemmer = stemmer;
    }

    @Override
    protected TokenStreamComponents createComponents(String fieldName) {
        StandardTokenizer tokenizer = new StandardTokenizer();
        TokenStream stream = new EnglishPossessiveFilter(tokenizer);
        stream = new ASCIIFoldingFilter(stream);
        stream = new LowerCaseFilter(stream);

        stream = new PatternReplaceFilter(stream, ACRONYM_DOT, "", true);
        if (normaliseSpelling) {
            stream = new BritishToAmericanFilter(stream, SPELLINGS);
        }
        stream = new StopFilter(stream, stopWords);
        if ("kstem".equals(stemmer)) {
            stream = new KStemFilter(stream);
        } else if (!"none".equals(stemmer)) {
            stream = new PorterStemFilter(stream);
        }
        return new TokenStreamComponents(tokenizer, stream);
    }

    static CharArraySet loadWordList(String resource) {
        CharArraySet set = new CharArraySet(500, true);
        try (InputStream in = TextAnalyzer.class.getResourceAsStream(resource);
             BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (!line.isEmpty() && !line.startsWith("#")) set.add(line);
            }
        } catch (IOException | NullPointerException e) {
            throw new IllegalStateException("Cannot read word list " + resource, e);
        }
        return set;
    }
}
