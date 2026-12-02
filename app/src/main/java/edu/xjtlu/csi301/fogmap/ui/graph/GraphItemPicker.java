package edu.xjtlu.csi301.fogmap.ui.graph;

import android.content.Context;
import android.content.res.ColorStateList;
import android.widget.ArrayAdapter;
import androidx.annotation.StringRes;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.shape.MaterialShapeDrawable;
import com.google.android.material.shape.ShapeAppearanceModel;
import edu.xjtlu.csi301.fogmap.R;
import java.util.function.IntConsumer;

public final class GraphItemPicker {
    private GraphItemPicker() {}

    public static void show(Context context, @StringRes int title, String[] labels,
                            IntConsumer select) {
        var builder = new MaterialAlertDialogBuilder(context);
        var background = new MaterialShapeDrawable(ShapeAppearanceModel.builder()
                .setAllCornerSizes(context.getResources().getDimension(R.dimen.fogmap_corner_radius))
                .build());
        background.setFillColor(ColorStateList.valueOf(context.getColor(R.color.discovery_background)));
        builder.setBackground(background);
        var adapter = new ArrayAdapter<>(builder.getContext(), R.layout.item_graph_picker,
                android.R.id.text1, labels);
        builder.setTitle(title)
                .setAdapter(adapter, (dialog, index) -> select.accept(index))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }
}
