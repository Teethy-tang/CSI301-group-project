package edu.xjtlu.csi301.fogmap.ui.personal;
import androidx.lifecycle.ViewModel;
import edu.xjtlu.csi301.fogmap.data.model.PersonalDocument;
public final class EditorViewModel extends ViewModel {
    public PersonalDocument document;public boolean dirty,saving,loaded;public String uid;
    public final androidx.lifecycle.MutableLiveData<Integer> savedRevision=new androidx.lifecycle.MutableLiveData<>(0);
}
