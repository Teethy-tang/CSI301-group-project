package edu.xjtlu.csi301.fogmap.logic.search;

import edu.xjtlu.csi301.fogmap.data.model.CourseData.Node;
import java.text.Normalizer;
import java.util.*;
import java.util.stream.Collectors;

public final class SearchEngine {
    private SearchEngine() {}
    public static String normalize(String text) {
        return Normalizer.normalize(text == null ? "" : text, Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT).replaceAll("[\\s\\p{Z}]+", " ").trim();
    }
    public static int rank(Node n, String query) {
        String q=normalize(query), title=normalize(n.title);
        if(q.isEmpty() || title.equals(q)) return 0;
        if(n.aliases.stream().anyMatch(s -> normalize(s).equals(q))) return 1;
        if(title.contains(q) || n.aliases.stream().anyMatch(s -> normalize(s).contains(q))
                || n.keywords.stream().anyMatch(s -> normalize(s).contains(q))) return 2;
        if(normalize(n.summary+" "+n.explanation+" "+String.join(" ",n.examples)).contains(q)) return 3;
        return Integer.MAX_VALUE;
    }
    public static List<Node> search(List<Node> nodes, String courseVersion, String lectureId, String query) {
        return nodes.stream().filter(n -> n.courseVersionId.equals(courseVersion))
                .filter(n -> lectureId==null || n.lectureId.equals(lectureId))
                .filter(n -> rank(n,query)!=Integer.MAX_VALUE)
                .sorted(Comparator.comparingInt((Node n)->rank(n,query)).thenComparingInt(n->n.displayOrder).thenComparing(n->n.id))
                .collect(Collectors.toList());
    }
}
