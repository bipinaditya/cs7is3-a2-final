package org.cs7is3;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class DocParser {
    public record ParsedDoc(String docno, String title, String body) {}

    private static final Pattern DOC = Pattern.compile("<DOC>(.*?)</DOC>", Pattern.DOTALL);
    private static final Pattern DOCNO = Pattern.compile("<DOCNO>\\s*(.*?)\\s*</DOCNO>", Pattern.DOTALL);
    private static final Pattern TITLE = Pattern.compile(
            "<(HEADLINE|TI|DOCTITLE)>(.*?)</\\1>", Pattern.DOTALL);
    private static final Pattern TEXT = Pattern.compile("<TEXT>(.*?)</TEXT>", Pattern.DOTALL);
    private static final Pattern SUBJECT_TAGS = Pattern.compile(
            "<(SUBJECT|GRAPHIC|CO|IN|CN)>(.*?)</\\1>", Pattern.DOTALL);

    private static final Pattern COMMENT = Pattern.compile("<!--.*?-->", Pattern.DOTALL);

    private static final Pattern TAG = Pattern.compile("<[^>]*>");

    private static final Pattern ENTITY = Pattern.compile("&[a-zA-Z]+;");

    private static final Pattern FT_HEADLINE_PREFIX = Pattern.compile("^\\s*FT\\s+\\d+\\s+\\w+\\s+\\d+\\s*/\\s*");

    private static final Pattern FBIS_BOILERPLATE = Pattern.compile(
            "Language:\\s*\\S+\\s*Article Type:\\s*\\S+"
          + "|\\[(Text|Excerpt|Excerpts|Editorial Report|passage omitted|Passage omitted)\\]"
          + "|\\bBFN\\b");

    private DocParser() {}

    public static List<ParsedDoc> parseFile(Path file) throws IOException {
        String content = Files.readString(file, StandardCharsets.ISO_8859_1);
        List<ParsedDoc> docs = new ArrayList<>();
        Matcher doc = DOC.matcher(content);
        while (doc.find()) {
            ParsedDoc parsed = parseDoc(doc.group(1));
            if (parsed != null) docs.add(parsed);
        }
        return docs;
    }

    static ParsedDoc parseDoc(String raw) {
        Matcher m = DOCNO.matcher(raw);
        if (!m.find()) return null;
        String docno = m.group(1).trim();

        String title = "";
        Matcher t = TITLE.matcher(raw);
        if (t.find()) {
            title = clean(t.group(2));
            if (docno.startsWith("FT")) {
                title = FT_HEADLINE_PREFIX.matcher(title).replaceFirst("");
            }
        }

        StringBuilder body = new StringBuilder();
        Matcher text = TEXT.matcher(raw);
        while (text.find()) {
            body.append(clean(text.group(1))).append('\n');
        }
        Matcher subject = SUBJECT_TAGS.matcher(raw);
        while (subject.find()) {
            body.append(clean(subject.group(2))).append('\n');
        }
        String bodyText = body.toString();
        if (docno.startsWith("FBIS")) {
            bodyText = FBIS_BOILERPLATE.matcher(bodyText).replaceAll(" ");
        }
        return new ParsedDoc(docno, title.trim(), bodyText.trim());
    }

    static String clean(String s) {
        s = COMMENT.matcher(s).replaceAll(" ");
        s = TAG.matcher(s).replaceAll(" ");
        s = s.replace("&hyph;", "-").replace("&amp;", "&");
        s = ENTITY.matcher(s).replaceAll(" ");
        return s;
    }
}
