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
    }

    boolean savedTab() { return Boolean.TRUE.equals(state.get("savedTab")); }
    void savedTab(boolean selected) { state.set("savedTab", selected); }

    ArrayList<String> selectedMaterials() { return state.get("selectedMaterials"); }
    void selectedMaterials(ArrayList<String> selected) { state.set("selectedMaterials", selected); }
}
