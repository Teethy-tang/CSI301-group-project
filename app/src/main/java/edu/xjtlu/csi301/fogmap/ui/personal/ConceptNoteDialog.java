package edu.xjtlu.csi301.fogmap.ui.personal;

import android.app.Dialog;
import android.os.Bundle;
import android.text.InputFilter;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.FragmentManager;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import edu.xjtlu.csi301.fogmap.FogMapApp;
import edu.xjtlu.csi301.fogmap.R;
import edu.xjtlu.csi301.fogmap.data.local.LocalRecord;
import edu.xjtlu.csi301.fogmap.data.model.CourseData;
import edu.xjtlu.csi301.fogmap.data.model.ScheduleData.LearningState;
import edu.xjtlu.csi301.fogmap.ui.FogMapField;
import java.util.Objects;

public final class ConceptNoteDialog extends DialogFragment {
    public static final String SAVED = "conceptNoteSaved";
    static final String SHARE = "shareConceptNote";
    private static final int MAX_CHARS = 4000;
    private TextInputEditText input;
    private boolean loaded;

    public static void show(FragmentManager manager, String owner, CourseData course, CourseData.Node node) {
        show(manager, owner, course, node, false);
    }

    static void show(FragmentManager manager, String owner, CourseData course, CourseData.Node node, boolean canShare) {
        if (manager.findFragmentByTag(SAVED) != null || manager.isStateSaved()) return;
        Bundle args = new Bundle();
        args.putString("owner", owner);
        args.putString("version", course.course.courseVersionId);
        args.putString("concept", node.id);
        args.putString("title", node.title);
        args.putString("courseCode", course.course.code);
        args.putBoolean("canShare", canShare);
        var dialog = new ConceptNoteDialog();
        dialog.setArguments(args);
        dialog.show(manager, SAVED);
    }

    @NonNull @Override public Dialog onCreateDialog(Bundle state) {
        LinearLayout form = new LinearLayout(requireContext());
        form.setOrientation(LinearLayout.VERTICAL);
        int padding = Math.round(24 * getResources().getDisplayMetrics().density);
        form.setPadding(padding, 0, padding, padding / 3);
        TextView helper = new TextView(requireContext());
        String courseCode = requireArguments().getString("courseCode");
        helper.setText(courseCode == null ? getText(R.string.private_annotation)
                : getString(R.string.private_note_context, courseCode));
        helper.setTextColor(requireContext().getColor(R.color.course_info_title));
        form.addView(helper);
        input = FogMapField.add(form, R.string.annotation_hint, "", true);
        input.setId(R.id.concept_note_input);
        input.setMaxLines(5);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(MAX_CHARS)});
        boolean canShare = requireArguments().getBoolean("canShare");
        var share = new MaterialButton(requireContext(), null, android.R.attr.borderlessButtonStyle);
        share.setText(R.string.annotation_share);
        share.setAllCaps(false);
        share.setTextColor(requireContext().getColor(R.color.fogmap_primary));
        share.setMinHeight(padding * 2);
        share.setVisibility(View.GONE);
        if (canShare) form.addView(share, new LinearLayout.LayoutParams(-2, -2));

        var scroll = new ScrollView(requireContext());
        scroll.addView(form);
        form.setFocusableInTouchMode(true);
        form.requestFocus();
        var dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(requireArguments().getString("title")).setView(scroll)
                .setPositiveButton(R.string.save, null).setNegativeButton(R.string.cancel, null).create();
        dialog.setOnShowListener(view -> {
            if (dialog.getWindow() != null) {
                dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            }
            var save = dialog.getButton(Dialog.BUTTON_POSITIVE);
            save.setEnabled(false);
            input.setEnabled(false);
            FogMapApp app = (FogMapApp)requireActivity().getApplication();
            var account = app.session().token();
            if (account.uid() == null || !Objects.equals(requireArguments().getString("owner"), account.uid())) {
                dismissAllowingStateLoss();
                return;
            }
            String id = requireArguments().getString("concept");
            String version = requireArguments().getString("version");
            var local = app.local();
            app.local().run(account, db -> {
                var row = db.dao().record("learningState", id);
                if (row == null) return "";
                var saved = local.gson.fromJson(row.payload, LearningState.class);
                return saved.annotation == null ? "" : saved.annotation;
            }, note -> {
                if (!dialog.isShowing()) return;
                input.setText(state != null && state.containsKey("draft") ? state.getString("draft") : note);
                input.setEnabled(true);
                loaded = true;
                if ((!canShare || note.isBlank()) && dialog.getWindow() != null) {
                    input.requestFocus();
                    input.setSelection(input.length());
                    input.post(() -> {
                        if (input != null && dialog.isShowing()) {
                            androidx.core.view.WindowCompat.getInsetsController(dialog.getWindow(), input)
                                    .show(androidx.core.view.WindowInsetsCompat.Type.ime());
                        }
                    });
                }
                save.setEnabled(true);
                if (canShare && !note.isBlank()) {
                    share.setVisibility(View.VISIBLE);
                    share.setOnClickListener(clicked -> {
                        if (!note.equals(input.getText().toString().trim())) {
                            input.setError(getString(R.string.save_note_before_sharing));
                            return;
                        }
                        Bundle shareData = new Bundle();
                        shareData.putString("concept", id);
                        shareData.putString("note", note);
                        var manager = getParentFragmentManager();
                        dismiss();
                        manager.setFragmentResult(SHARE, shareData);
                    });
                }
            }, error -> { if (dialog.isShowing()) input.setError(getString(R.string.annotation_save_failed)); });
            save.setOnClickListener(clicked -> {
                String note = input.getText().toString().trim();
                if (note.length() > MAX_CHARS) { input.setError(getString(R.string.annotation_limit)); return; }
                save.setEnabled(false);
                input.setEnabled(false);
                share.setEnabled(false);
                app.local().run(account, db -> {
                    var row = db.dao().record("learningState", id);
                    var mark = row == null ? new LearningState() : local.gson.fromJson(row.payload, LearningState.class);
                    mark.ownerUid = account.uid();
                    mark.targetId = id;
                    mark.courseVersionId = version;
                    mark.annotation = note.isEmpty() ? null : note;
                    if (!note.isEmpty()) mark.bookmarked = true;
                    mark.updatedAt = System.currentTimeMillis();
                    db.dao().putRecord(new LocalRecord("learningState", id, local.gson.toJson(mark)));
                    return true;
                }, done -> {
                    if (!isAdded() || !app.session().current(account)) return;
                    getParentFragmentManager().setFragmentResult(SAVED, Bundle.EMPTY);
                    dismissAllowingStateLoss();
                }, error -> {
                    if (!dialog.isShowing()) return;
                    input.setEnabled(true);
                    save.setEnabled(true);
                    share.setEnabled(true);
                    input.setError(getString(R.string.annotation_save_failed));
                });
            });
        });
        return dialog;
    }

    @Override public void onSaveInstanceState(@NonNull Bundle out) {
        if (loaded && input != null) out.putString("draft", input.getText().toString());
        super.onSaveInstanceState(out);
    }

    @Override public void onDestroyView() {
        input = null;
        loaded = false;
        super.onDestroyView();
    }
}
