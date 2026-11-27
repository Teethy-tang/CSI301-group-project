package edu.xjtlu.csi301.fogmap.data.preset;

import android.content.Context;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import com.google.gson.*;
import edu.xjtlu.csi301.fogmap.data.model.CourseData;
import edu.xjtlu.csi301.fogmap.logic.graph.GraphRules;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.stream.Collectors;

public final class CourseRepository {
    public record State(List<CourseData> courses, String error, boolean loading) {}
    private final Context context;
    private final ExecutorService worker;
    private final MutableLiveData<State> state=new MutableLiveData<>(new State(List.of(),null,true));
    private final Gson gson=new Gson();
    public CourseRepository(Context context,ExecutorService worker) {this.context=context.getApplicationContext();this.worker=worker;reload();}
    public LiveData<State> state(){return state;}
    public CourseData get(String id) {State s=state.getValue();return s==null?null:s.courses.stream().filter(c->c.course.id.equals(id)).findFirst().orElse(null);}
    public void reload(){
        state.setValue(new State(state.getValue().courses,null,true));
        worker.execute(()->{
            try {
                JsonObject index=read("bundles.json",JsonObject.class);
                if(index.get("schemaVersion").getAsInt()!=1) throw new IOException("Unsupported bundle index version");
                List<CourseData> result=new ArrayList<>();
                for(JsonElement base:index.getAsJsonArray("bundles")) {
                    CourseData d=new CourseData(); d.assetBase=base.getAsString();
                    if(!d.assetBase.matches("courses/[A-Za-z0-9_-]+")) throw new IOException("Invalid bundle path");
                    String p=d.assetBase+"/data/";
                    d.manifest=read(p+"manifest.json",CourseData.Manifest.class);
                    d.course=read(p+"course.json",CourseData.Course.class);
                    d.lectures=Arrays.asList(read(p+"lectures.json",CourseData.Lecture[].class));
                    d.nodes=Arrays.asList(read(p+"nodes.json",CourseData.Node[].class));
                    d.edges=Arrays.asList(read(p+"edges.json",CourseData.Edge[].class));
                    d.materials=Arrays.asList(read(p+"materials.json",CourseData.Material[].class));
                    d.events=Arrays.asList(read(p+"events.json",CourseData.Event[].class));
                    validate(d);result.add(d);
                }
                state.postValue(new State(Collections.unmodifiableList(result),null,false));
            } catch(Exception e) {state.postValue(new State(state.getValue().courses,e.getClass().getSimpleName()+": "+e.getMessage(),false));}
        });
    }
    private <T> T read(String path,Class<T> type) throws IOException {
        try(Reader reader=new InputStreamReader(context.getAssets().open(path),StandardCharsets.UTF_8)) {return gson.fromJson(reader,type);}
    }
    public static void validate(CourseData d) throws IOException {
        if(d.manifest.schemaVersion!=1 || !d.course.courseVersionId.equals(d.manifest.courseVersionId)) throw new IOException("Unsupported or inconsistent content version");
        Set<String> ids=d.nodes.stream().map(n->n.id).collect(Collectors.toSet());
        if(ids.size()!=d.nodes.size() || ids.size()!=d.manifest.coverage.nodeCount) throw new IOException("Invalid node IDs/count");
        for(CourseData.Node n:d.nodes) {
            if(!d.course.courseVersionId.equals(n.courseVersionId)||d.lecture(n.lectureId)==null)throw new IOException("Invalid node scope");
            for(CourseData.Source s:n.sources) {
                CourseData.Material m=d.material(s.materialId);
                if(m==null||s.pageNumber==null||s.pageNumber<1||s.pageNumber>m.pageCount)throw new IOException("Invalid PDF source page");
            }
        }
        List<GraphRules.Link> links=d.edges.stream().map(e->new GraphRules.Link(e.fromNodeId,e.toNodeId,e.type)).collect(Collectors.toList());
        if(!GraphRules.acyclic(ids,links))throw new IOException("Invalid prerequisite graph");
        for(CourseData.Material m:d.materials) if(m.pdfPath!=null&&!m.pdfPath.matches("pdf/[A-Za-z0-9_.-]+\\.pdf"))throw new IOException("Unsafe material path");
    }
}
