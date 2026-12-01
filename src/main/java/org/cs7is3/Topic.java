package org.cs7is3;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public record Topic(String id, String title, String description, String narrative) {
    private static final Pattern TOP = Pattern.compile("<top>(.*?)</top>", Pattern.DOTALL);
    private static final Pattern NUM = Pattern.compile("<num>\\s*(?:Number:)?\\s*(\\d+)");
    private static final Pattern TITLE = Pattern.compile("<title>(.*?)(?=<desc>|<narr>|$)", Pattern.DOTALL);
    private static final Pattern DESC = Pattern.compile("<desc>\\s*(?:Description:)?(.*?)(?=<narr>|$)", Pattern.DOTALL);
    private static final Pattern NARR = Pattern.compile("<narr>\\s*(?:Narrative:)?(.*)", Pattern.DOTALL);

    public static List<Topic> parseFile(Path file) throws IOException {
        String content = Files.readString(file, StandardCharsets.ISO_8859_1);
        List<Topic> topics = new ArrayList<>();
        Matcher top = TOP.matcher(content);
        while (top.find()) {
            String block = top.group(1);
            Matcher num = NUM.matcher(block);
            if (!num.find()) continue;
            topics.add(new Topic(num.group(1),
                    field(TITLE, block), field(DESC, block), field(NARR, block)));
        }
        return topics;
    }

    private static String field(Pattern p, String block) {
        Matcher m = p.matcher(block);
        return m.find() ? m.group(1).replaceAll("\\s+", " ").trim() : "";
    }
}
