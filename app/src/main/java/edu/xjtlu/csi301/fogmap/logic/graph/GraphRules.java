package edu.xjtlu.csi301.fogmap.logic.graph;

import java.util.*;

public final class GraphRules {
    private GraphRules() {}
    public record Link(String from, String to, String type) {}
    public static Set<String> neighbours(String start, List<Link> links, int depth) {
        Set<String> seen=new LinkedHashSet<>(); seen.add(start);
        for(int i=0;i<depth;i++) {
            Set<String> next=new LinkedHashSet<>(seen);
            for(Link l:links) {
                if(seen.contains(l.from)) next.add(l.to);
                if(seen.contains(l.to)) next.add(l.from);
            }
            if(next.equals(seen)) break;
            seen=next;
        }
        return seen;
    }
    public static boolean acyclic(Collection<String> ids,List<Link> links) {
        Map<String,Integer> indegree=new HashMap<>(); ids.forEach(id->indegree.put(id,0));
        Map<String,List<String>> next=new HashMap<>();
        for(Link l:links) {
            if(!indegree.containsKey(l.from)||!indegree.containsKey(l.to)) return false;
            if(!"prerequisite".equals(l.type)) continue;
            if(l.from.equals(l.to)) return false;
            next.computeIfAbsent(l.from,k->new ArrayList<>()).add(l.to);
            indegree.put(l.to,indegree.get(l.to)+1);
        }
        Queue<String> queue=new ArrayDeque<>(); indegree.forEach((id,d)->{if(d==0)queue.add(id);});
        int count=0;
        while(!queue.isEmpty()) { String id=queue.remove();count++; for(String to:next.getOrDefault(id,List.of())) if(indegree.compute(to,(k,v)->v-1)==0) queue.add(to); }
        return count==ids.size();
    }
    public static Map<String,Integer> layers(List<String> ids,List<Link> links) {
        Map<String,Integer> levels=new LinkedHashMap<>(); ids.forEach(id->levels.put(id,0));
        // Bounded relaxation; personal related/learning-order cycles never enter this traversal.
        if(!acyclic(ids,links)) return levels;
        for(int pass=0;pass<ids.size();pass++) {
            boolean changed=false;
            for(Link l:links) if("prerequisite".equals(l.type)&&levels.containsKey(l.from)&&levels.containsKey(l.to)) {
                int value=levels.get(l.from)+1;
                if(value>levels.get(l.to)){levels.put(l.to,value);changed=true;}
            }
            if(!changed) break;
        }
        return levels;
    }
}
