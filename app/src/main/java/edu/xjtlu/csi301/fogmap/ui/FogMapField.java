package edu.xjtlu.csi301.fogmap.ui;

import android.text.InputType;
import android.view.Gravity;
import android.view.ViewGroup.LayoutParams;
import android.widget.LinearLayout;
import androidx.annotation.StringRes;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import edu.xjtlu.csi301.fogmap.R;

/** Native input shared by inline forms and short dialogs. */
public final class FogMapField {
    private FogMapField() {}

    public static TextInputEditText add(LinearLayout parent, @StringRes int label,
                                        CharSequence value, boolean multiline) {
        return add(parent, label, value, InputType.TYPE_CLASS_TEXT
                | (multiline ? InputType.TYPE_TEXT_FLAG_MULTI_LINE : 0));
    }

    public static TextInputEditText add(LinearLayout parent, @StringRes int label,
                                        CharSequence value, int inputType) {
        var context = parent.getContext();
        var resources = parent.getResources();
        boolean multiline = (inputType & InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0;
        var box = new TextInputLayout(context);
        box.setHint(context.getText(label));
        box.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        float radius = resources.getDimension(R.dimen.fogmap_input_corner_radius);
        box.setBoxCornerRadii(radius, radius, radius, radius);
        box.setBoxBackgroundColor(context.getColor(R.color.fogmap_surface));
        box.setBoxStrokeColor(context.getColor(R.color.fogmap_primary));

        var field = new TextInputEditText(box.getContext());
        field.setSingleLine(!multiline);
        field.setInputType(inputType);
        field.setText(value);
        field.setTextSize(16);
        field.setMinHeight(resources.getDimensionPixelSize(R.dimen.fogmap_field_height));
        if (multiline) {
            field.setMinLines(3);
            field.setGravity(Gravity.TOP | Gravity.START);
        }
        box.addView(field, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        var params = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        params.topMargin = resources.getDimensionPixelSize(R.dimen.fogmap_field_gap);
        params.bottomMargin = params.topMargin;
        parent.addView(box, params);
        return field;
    }
}
