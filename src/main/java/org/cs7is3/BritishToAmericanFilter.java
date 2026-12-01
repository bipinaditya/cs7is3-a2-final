package org.cs7is3;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import org.apache.lucene.analysis.CharArrayMap;
import org.apache.lucene.analysis.TokenFilter;
import org.apache.lucene.analysis.TokenStream;
import org.apache.lucene.analysis.tokenattributes.CharTermAttribute;

public final class BritishToAmericanFilter extends TokenFilter {
    private final CharArrayMap<String> britishToAmerican;
    private final CharTermAttribute term = addAttribute(CharTermAttribute.class);

    public BritishToAmericanFilter(TokenStream input, CharArrayMap<String> britishToAmerican) {
        super(input);
        this.britishToAmerican = britishToAmerican;
    }

    @Override
    public boolean incrementToken() throws IOException {
        if (!input.incrementToken()) {
            return false;
        }

        String american = britishToAmerican.get(term.buffer(), 0, term.length());
        if (american != null) {
            term.setEmpty().append(american);
        }
        return true;
    }

    public static CharArrayMap<String> loadSpellings(String resource) {
        CharArrayMap<String> map = new CharArrayMap<>(2000, false);
        try (InputStream in = BritishToAmericanFilter.class.getResourceAsStream(resource);
             BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] pair = line.split("\\s+");
                map.put(pair[0], pair[1]);
            }
        } catch (IOException | NullPointerException e) {
            throw new IllegalStateException("Cannot read spelling list " + resource, e);
        }
        return map;
    }
}
