package edu.xjtlu.csi301.fogmap.ui.personal;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.SavedStateHandle;
import edu.xjtlu.csi301.fogmap.data.model.PersonalDocument;
import java.util.ArrayList;
import java.util.Objects;

public final class EditorViewModel extends ViewModel {
    public PersonalDocument document;public boolean dirty,saving,loaded;public String uid;
    public final androidx.lifecycle.MutableLiveData<Integer> savedRevision=new androidx.lifecycle.MutableLiveData<>(0);
    private final SavedStateHandle state;

    public EditorViewModel(SavedStateHandle state) { this.state = state; }

    void bindWorkspace(String uid) {
        if (Objects.equals(uid, state.get("workspaceOwner"))) return;
        state.set("workspaceOwner", uid);
        state.remove("savedTab");
        state.remove("selectedMaterials");
        state.remove("editingGraph");
        state.remove("viewport");
    }

    android.os.Bundle viewport() { return state.get("viewport"); }
    void viewport(android.os.Bundle viewport) { state.set("viewport", viewport); }

    boolean savedTab() { return !Boolean.FALSE.equals(state.get("savedTab")); }
    boolean editingGraph() { return Boolean.TRUE.equals(state.get("editingGraph")); }
    void editingGraph(boolean editing) { state.set("editingGraph", editing); }
    void savedTab(boolean selected) { state.set("savedTab", selected); }

    ArrayList<String> selectedMaterials() { return state.get("selectedMaterials"); }
    void selectedMaterials(ArrayList<String> selected) { state.set("selectedMaterials", selected); }
}
