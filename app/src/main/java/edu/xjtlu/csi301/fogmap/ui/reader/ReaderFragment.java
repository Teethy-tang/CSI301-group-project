package edu.xjtlu.csi301.fogmap.ui.reader;

import android.content.Context;
import android.graphics.Rect;
import android.os.Bundle;
import android.text.InputType;
import android.util.SparseArray;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import edu.xjtlu.csi301.fogmap.ui.FogMapField;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import edu.xjtlu.csi301.fogmap.FogMapApp;
import edu.xjtlu.csi301.fogmap.R;
import edu.xjtlu.csi301.fogmap.data.model.CourseData;
import edu.xjtlu.csi301.fogmap.data.model.LearningPosition;
import edu.xjtlu.csi301.fogmap.data.remote.AccountSession;
import edu.xjtlu.csi301.fogmap.databinding.FragmentReaderBinding;
import edu.xjtlu.csi301.fogmap.ui.MainActivity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Future;

public final class ReaderFragment extends Fragment {
    private FragmentReaderBinding binding;
    private ReaderViewModel model;
    private LinearLayoutManager layout;
    private Pages adapter;
    private AccountSession.Token account;
    private CourseData course;
    private CourseData.Material material;
    private int currentPage;
    private boolean positioning;
    private int endSpacing;
    private final Map<Integer, List<CourseData.Node>> pageNodes = new HashMap<>();
    private final SparseArray<Bundle> zoomByPage = new SparseArray<>();

    public ReaderFragment() { super(R.layout.fragment_reader); }

    @Override public void onViewCreated(@NonNull View view, Bundle state) {
        binding = FragmentReaderBinding.bind(view);
        model = new ViewModelProvider(this).get(ReaderViewModel.class);
        account = app().session().token();
        layout = new LinearLayoutManager(requireContext());
        binding.pdfView.setLayoutManager(layout);
        binding.pdfView.setItemAnimator(null);
        binding.pdfView.addItemDecoration(new RecyclerView.ItemDecoration() {
            @Override public void getItemOffsets(@NonNull Rect out, @NonNull View page,
                                                  @NonNull RecyclerView list, @NonNull RecyclerView.State state) {
                if (adapter != null && list.getChildAdapterPosition(page) == adapter.getItemCount() - 1) out.bottom = endSpacing;
            }
        });
        binding.pdfView.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> updateEndSpacing());
        binding.pdfView.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override public void onScrolled(@NonNull RecyclerView view, int dx, int dy) { readCurrentPage(); }
        });
        binding.readerRetry.setOnClickListener(v -> {
            showMessage(R.string.loading, false);
            model.open(course, material);
        });
        binding.readerPageNodes.setOnClickListener(v -> showPageNodes());
        app().courses().state().observe(getViewLifecycleOwner(), stateOfCourses -> {
            if (stateOfCourses.loading()) return;
            course = app().courses().get(requireArguments().getString("courseId"));
            material = course == null ? null : course.material(requireArguments().getString("materialId"));
            if (material == null || material.pdfPath == null) {
                showMessage(R.string.missing_content, false);
                return;
            }
            pageNodes.clear();
            for (CourseData.Node node : course.nodes) {
                for (CourseData.Source source : node.sources) {
                    if (material.id.equals(source.materialId) && source.pageNumber != null) {
                        var found = pageNodes.computeIfAbsent(source.pageNumber, key -> new ArrayList<>());
                        if (!found.contains(node)) found.add(node);
                    }
                }
            }
            setToolbar();
            model.open(course, material);
        });
        model.document.observe(getViewLifecycleOwner(), document -> {
            if (document.failed()) { showMessage(R.string.reader_load_failed, true); return; }
            if (material != null) showDocument(document);
        });
    }

    private void showDocument(ReaderViewModel.Document document) {
        binding.readerMessage.setVisibility(View.GONE);
        Integer savedPage = model.saved.get("page");
        Integer savedOffset = model.saved.get("offset");
        int start = savedPage == null ? requireArguments().getInt("page", 1) : savedPage;
        int offset = savedOffset == null ? requireArguments().getInt("readerOffset", 0) : savedOffset;
        start = Math.max(1, Math.min(start, document.count()));
        Bundle viewport = savedPage == null ? requireArguments().getBundle("viewport") : model.saved.get("viewport");
        zoomByPage.clear();
        if (viewport != null) zoomByPage.put(start, viewport);
        adapter = new Pages(document);
        positioning = true;
        binding.pdfView.setAdapter(adapter);
        showPage(start);
        int target = start;
        RecyclerView list = binding.pdfView;
        list.post(() -> {
            if (binding == null || binding.pdfView != list) return;
            updateEndSpacing();
            layout.scrollToPositionWithOffset(target - 1, -pixelsAt(target, offset));
            list.post(() -> { if (binding != null && binding.pdfView == list) positioning = false; });
        });
    }

    private void showMessage(int res, boolean retry) {
        binding.readerMessage.setVisibility(View.VISIBLE);
        binding.readerMessageText.setText(res);
        binding.readerRetry.setVisibility(retry ? View.VISIBLE : View.GONE);
    }

    private void updateEndSpacing() {
        if (binding == null || adapter == null) return;
        var list = binding.pdfView;
        if (list.getWidth() == 0) return;
        int lastPageHeight = pageHeight(adapter.getItemCount());
        int spacing = Math.max(0, list.getHeight() - list.getPaddingTop() - lastPageHeight - dp(8));
        if (endSpacing != spacing) {
            endSpacing = spacing;
            list.invalidateItemDecorations();
        }
    }

    private int pageHeight(int number) {
        var list = binding.pdfView;
        int width = list.getWidth() - list.getPaddingLeft() - list.getPaddingRight();
        return Math.max(1, Math.round(width * adapter.document.ratios()[number - 1]));
    }

    private int pixelsAt(int number, int offset) { return Math.round(pageHeight(number) * (offset / 1000f)); }

    private void readCurrentPage() {
        if (positioning || adapter == null || binding == null) return;
        int first = layout.findFirstVisibleItemPosition();
        if (first == RecyclerView.NO_POSITION) return;
        View page = layout.findViewByPosition(first);
        if (page != null && page.getBottom() - binding.pdfView.getPaddingTop() < Math.min(dp(80), page.getHeight() / 3)
                && first + 1 < adapter.getItemCount() && layout.findViewByPosition(first + 1) != null) first++;
        if (first + 1 != currentPage) showPage(first + 1);
    }

    private void showPage(int number) {
        currentPage = number;
        int count = pageNodes.getOrDefault(number, List.of()).size();
        binding.readerPageNodes.setVisibility(count == 0 ? View.GONE : View.VISIBLE);
        binding.readerPageNodes.setText(getResources().getQuantityString(R.plurals.reader_page_concepts, count, count));
        if (isResumed() && !updatePageIndicator()) setToolbar();
    }

    private void setToolbar() {
        if (!isResumed() || material == null) return;
        List<MainActivity.ToolbarAction> actions = new ArrayList<>();
        if (currentPage > 0 && adapter != null) {
            actions.add(new MainActivity.ToolbarAction(R.id.page_label,
                    getString(R.string.reader_page_indicator, currentPage, adapter.getItemCount()), 0, true, this::jump));
            actions.add(menu(R.string.reset_zoom, () -> changeZoom(0)));
            actions.add(menu(R.string.zoom_in, () -> changeZoom(1.5f)));
            actions.add(menu(R.string.zoom_out, () -> changeZoom(1 / 1.5f)));
        }
        ((MainActivity)requireActivity()).setPageToolbar(this, material.title, actions);
        if (currentPage > 0 && adapter != null) updatePageIndicator();
    }

    private boolean updatePageIndicator() {
        int count = adapter.getItemCount();
        return ((MainActivity)requireActivity()).updatePageAction(this, R.id.page_label,
                getString(R.string.reader_page_indicator, currentPage, count),
                getString(R.string.reader_current_page_action, currentPage, count));
    }

    private MainActivity.ToolbarAction menu(int label, Runnable action) {
        return new MainActivity.ToolbarAction(label, getString(label), 0, false, action);
    }

    private void changeZoom(float factor) {
        PageHolder holder = visiblePage(currentPage);
        if (holder == null) return;
        if (factor == 0) holder.page.fit();
        else holder.page.zoom(factor);
    }

    private void jump() {
        if (adapter == null) return;
        binding.pdfView.stopScroll();
        int count = adapter.getItemCount();
        var form = new LinearLayout(requireContext());
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(24), dp(8), dp(24), dp(8));
        var field = FogMapField.add(form, R.string.page_number, Integer.toString(currentPage),
                InputType.TYPE_CLASS_NUMBER);
        field.setSelectAllOnFocus(true);
        var dialog = new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.jump)
                .setView(form).setPositiveButton(R.string.jump, null)
                .setNegativeButton(R.string.cancel, null).create();
        dialog.setOnShowListener(view -> dialog.getButton(-1).setOnClickListener(click -> {
            try {
                int target = Integer.parseInt(field.getText().toString());
                if (target < 1 || target > count) throw new NumberFormatException();
                showPage(target);
                layout.scrollToPositionWithOffset(target - 1, 0);
                dialog.dismiss();
            } catch (NumberFormatException error) {
                field.setError(getString(R.string.invalid_page, count));
            }
        }));
        dialog.show();
    }

    private void showPageNodes() {
        var nodes = pageNodes.getOrDefault(currentPage, List.of());
        if (nodes.isEmpty()) return;
        var dialog = new BottomSheetDialog(requireContext());
        dialog.setTitle(getString(R.string.reader_sheet_title, currentPage));
        var scroll = new android.widget.ScrollView(requireContext());
        var panel = new LinearLayout(requireContext());
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(20), dp(16), dp(20), dp(24));
        scroll.addView(panel);
        var title = new TextView(requireContext());
        title.setText(getString(R.string.reader_sheet_title, currentPage));
        title.setTextSize(20);
        title.setTextColor(requireContext().getColor(R.color.course_info_title));
        title.setPadding(0, 0, 0, dp(10));
        androidx.core.view.ViewCompat.setAccessibilityHeading(title, true);
        var header = new LinearLayout(requireContext());
        header.setGravity(Gravity.CENTER_VERTICAL);
        panel.addView(header, new LinearLayout.LayoutParams(-1, -2));
        header.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        var close = new androidx.appcompat.widget.AppCompatImageButton(requireContext());
        close.setImageResource(R.drawable.ic_learning_close);
        close.setContentDescription(getString(R.string.close));
        close.setTooltipText(getString(R.string.close));
        android.util.TypedValue background = new android.util.TypedValue();
        requireContext().getTheme().resolveAttribute(android.R.attr.selectableItemBackground, background, true);
        close.setBackgroundResource(background.resourceId);
        close.setOnClickListener(view -> dialog.dismiss());
        header.addView(close, new LinearLayout.LayoutParams(dp(48), dp(48)));
        for (CourseData.Node node : nodes) {
            var item = new MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
            item.setText(node.title);
            item.setAllCaps(false);
            item.setMinHeight(dp(48));
            item.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            item.setOnClickListener(view -> {
                dialog.dismiss();
                Bundle args = new Bundle();
                args.putString("courseId", course.course.id);
                args.putString("lectureId", node.lectureId);
                args.putString("nodeId", node.id);
                ((MainActivity)requireActivity()).navigate(R.id.study, args);
            });
            panel.addView(item, new LinearLayout.LayoutParams(-1, -2));
        }
        dialog.setContentView(scroll);
        dialog.setOnShowListener(shown -> {
            View sheet = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (sheet != null) sheet.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                    requireContext().getColor(R.color.fogmap_surface)));
        });
        dialog.show();
    }

    private void capture() {
        if (binding == null || adapter == null || currentPage < 1) return;
        var visible = visiblePage(currentPage);
        Bundle viewport = visible == null ? zoomByPage.get(currentPage) : visible.page.viewport();
        int offset = visible == null ? 0 : Math.max(0, binding.pdfView.getPaddingTop() - visible.itemView.getTop());
        int fraction = Math.min(999, Math.round(offset * 1000f / pageHeight(currentPage)));
        model.saved.set("page", currentPage);
        model.saved.set("offset", fraction);
        model.saved.set("viewport", viewport);

        var token = account;
        if (token.uid() == null || !app().session().current(token)) return;
        LearningPosition position = new LearningPosition();
        position.ownerUid = token.uid();
        position.courseId = course.course.id;
        position.courseVersionId = course.course.courseVersionId;
        position.lectureId = requireArguments().getString("lectureId");
        position.nodeId = requireArguments().getString("nodeId");
        position.materialId = material.id;
        position.materialRevision = material.revision;
        position.pageNumber = currentPage;
        position.scroll = fraction;
        position.viewport(viewport);
        app().local().record(token, "reading", position.courseVersionId + ":" + material.id, position);
    }

    private PageHolder visiblePage(int page) {
        var holder = binding.pdfView.findViewHolderForAdapterPosition(page - 1);
        return holder instanceof PageHolder entry ? entry : null;
    }

    @Override public void onResume() { super.onResume(); setToolbar(); }
    @Override public void onPause() { capture(); super.onPause(); }
    @Override public void onSaveInstanceState(@NonNull Bundle out) { capture(); super.onSaveInstanceState(out); }
    @Override public void onDestroyView() {
        binding.pdfView.setAdapter(null);
        binding = null;
        adapter = null;
        currentPage = 0;
        super.onDestroyView();
    }

    private FogMapApp app() { return (FogMapApp)requireActivity().getApplication(); }
    private int dp(float n) { return Math.round(n * getResources().getDisplayMetrics().density); }

    private final class Pages extends RecyclerView.Adapter<PageHolder> {
        private final ReaderViewModel.Document document;
        Pages(ReaderViewModel.Document document) { this.document = document; }
        @Override public int getItemCount() { return document.count(); }

        @NonNull @Override public PageHolder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            var card = new FrameLayout(parent.getContext());
            var params = new RecyclerView.LayoutParams(-1, -2);
            params.bottomMargin = dp(8);
            card.setLayoutParams(params);
            return new PageHolder(card);
        }

        @Override public void onBindViewHolder(@NonNull PageHolder holder, int position) {
            release(holder);
            holder.number = position + 1;
            holder.page.reset(document.ratios()[position]);
            holder.page.viewport(zoomByPage.get(holder.number));
            render(holder);
        }

        private void render(PageHolder holder) {
            int number = holder.number;
            holder.retry.setVisibility(View.GONE);
            holder.loading.setVisibility(View.VISIBLE);
            holder.page.setContentDescription(getString(R.string.reader_loading_page, number));
            holder.pending = model.render(number, bitmap -> {
                if (holder.number != number || binding == null || adapter != this) return;
                holder.page.bitmap(bitmap);
                holder.loading.setVisibility(View.GONE);
                holder.page.setContentDescription(bitmap == null ? null : getString(R.string.page_format, number, document.count()));
                holder.retry.setVisibility(bitmap == null ? View.VISIBLE : View.GONE);
            });
        }

        private void release(PageHolder holder) {
            if (holder.pending != null) holder.pending.cancel(false);
            if (holder.number > 0 && holder.page.zoomed()) zoomByPage.put(holder.number, holder.page.viewport());
            else if (holder.number > 0) zoomByPage.remove(holder.number);
            holder.page.bitmap(null);
            holder.number = 0;
        }

        @Override public void onViewRecycled(@NonNull PageHolder holder) { release(holder); }
    }

    private final class PageHolder extends RecyclerView.ViewHolder {
        final PdfPageView page;
        final MaterialButton retry;
        final ProgressBar loading;
        int number;
        Future<?> pending;
        PageHolder(FrameLayout card) {
            super(card);
            Context context = card.getContext();
            page = new PdfPageView(context);
            card.addView(page, new FrameLayout.LayoutParams(-1, -2));
            loading = new ProgressBar(context);
            loading.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            card.addView(loading, new FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER));
            retry = new MaterialButton(context, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
            retry.setText(R.string.retry);
            retry.setOnClickListener(v -> { if (adapter != null) adapter.render(this); });
            card.addView(retry, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        }
    }
}
