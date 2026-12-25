package com.wdbj.notes;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final int BG_DARK = 0xFF121212;
    private static final int SURFACE_DARK = 0xFF1E1E1E;
    private static final int TEXT_PRIMARY = 0xFFE0E0E0;
    private static final int TEXT_SECONDARY = 0xFF9E9E9E;
    private static final int ACCENT = 0xFFBB86FC;

    private NoteDbHelper db;
    private List<NoteDbHelper.Note> notes = new ArrayList<>();
    private NoteAdapter adapter;
    private EditText searchBox;
    private TextView emptyView;
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("MM-dd HH:mm", Locale.getDefault());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        db = new NoteDbHelper(this);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(BG_DARK);

        LinearLayout mainCol = new LinearLayout(this);
        mainCol.setOrientation(LinearLayout.VERTICAL);
        mainCol.setPadding(dp(16), dp(16), dp(16), 0);

        // Header
        TextView header = new TextView(this);
        header.setText("wdbj 笔记");
        header.setTextColor(TEXT_PRIMARY);
        header.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        header.setPadding(0, 0, 0, dp(12));
        mainCol.addView(header);

        // Search box
        searchBox = new EditText(this);
        searchBox.setHint("搜索笔记...");
        searchBox.setHintTextColor(TEXT_SECONDARY);
        searchBox.setTextColor(TEXT_PRIMARY);
        searchBox.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        searchBox.setSingleLine(true);
        searchBox.setPadding(dp(14), dp(10), dp(14), dp(10));
        GradientDrawable searchBg = new GradientDrawable();
        searchBg.setColor(SURFACE_DARK);
        searchBg.setCornerRadius(dp(10));
        searchBox.setBackground(searchBg);
        LinearLayout.LayoutParams searchLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        searchLp.bottomMargin = dp(12);
        mainCol.addView(searchBox, searchLp);

        searchBox.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                loadNotes();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        // ListView
        ListView listView = new ListView(this);
        listView.setDivider(new ColorDrawable(BG_DARK));
        listView.setDividerHeight(dp(10));
        listView.setVerticalScrollBarEnabled(false);
        adapter = new NoteAdapter();
        listView.setAdapter(adapter);

        listView.setOnItemClickListener((parent, view, position, id) -> {
            NoteDbHelper.Note note = notes.get(position);
            Intent intent = new Intent(MainActivity.this, NoteEditActivity.class);
            intent.putExtra(NoteEditActivity.EXTRA_NOTE_ID, note.id);
            startActivity(intent);
        });

        listView.setOnItemLongClickListener((parent, view, position, id) -> {
            NoteDbHelper.Note note = notes.get(position);
            new AlertDialog.Builder(MainActivity.this, android.R.style.Theme_Material_Dialog_Alert)
                    .setTitle("删除笔记")
                    .setMessage("确定要删除这条笔记吗？")
                    .setPositiveButton("删除", (d, w) -> {
                        db.deleteNote(note.id);
                        loadNotes();
                    })
                    .setNegativeButton("取消", null)
                    .show();
            return true;
        });

        LinearLayout.LayoutParams listLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        mainCol.addView(listView, listLp);

        root.addView(mainCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Empty state
        emptyView = new TextView(this);
        emptyView.setText("暂无笔记\n点击右下角 + 新建");
        emptyView.setTextColor(TEXT_SECONDARY);
        emptyView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        emptyView.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams emptyLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        root.addView(emptyView, emptyLp);

        // Floating "+" button
        TextView fab = new TextView(this);
        fab.setText("+");
        fab.setTextColor(Color.BLACK);
        fab.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28);
        fab.setGravity(Gravity.CENTER);
        GradientDrawable fabBg = new GradientDrawable();
        fabBg.setColor(ACCENT);
        fabBg.setShape(GradientDrawable.OVAL);
        fab.setBackground(fabBg);
        fab.setElevation(dp(6));
        FrameLayout.LayoutParams fabLp = new FrameLayout.LayoutParams(dp(56), dp(56), Gravity.BOTTOM | Gravity.END);
        fabLp.setMargins(0, 0, dp(20), dp(24));
        fab.setOnClickListener(v -> startActivity(new Intent(MainActivity.this, NoteEditActivity.class)));
        root.addView(fab, fabLp);

        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadNotes();
    }

    private void loadNotes() {
        String q = searchBox != null ? searchBox.getText().toString() : "";
        notes = db.getAllNotes(q);
        adapter.notifyDataSetChanged();
        emptyView.setVisibility(notes.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private int dp(int v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    private class NoteAdapter extends BaseAdapter {
        @Override public int getCount() { return notes.size(); }
        @Override public Object getItem(int pos) { return notes.get(pos); }
        @Override public long getItemId(int pos) { return notes.get(pos).id; }

        @Override
        public View getView(int pos, View convertView, ViewGroup parent) {
            LinearLayout card;
            TextView titleView;
            TextView previewView;
            TextView timeView;

            if (convertView == null) {
                card = new LinearLayout(MainActivity.this);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setPadding(dp(14), dp(12), dp(14), dp(12));
                GradientDrawable bg = new GradientDrawable();
                bg.setColor(SURFACE_DARK);
                bg.setCornerRadius(dp(10));
                card.setBackground(bg);

                titleView = new TextView(MainActivity.this);
                titleView.setTextColor(TEXT_PRIMARY);
                titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
                titleView.setSingleLine(true);
                titleView.setEllipsize(TextUtils.TruncateAt.END);
                card.addView(titleView);

                previewView = new TextView(MainActivity.this);
                previewView.setTextColor(TEXT_SECONDARY);
                previewView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
                previewView.setMaxLines(2);
                previewView.setEllipsize(TextUtils.TruncateAt.END);
                previewView.setPadding(0, dp(4), 0, dp(6));
                card.addView(previewView);

                timeView = new TextView(MainActivity.this);
                timeView.setTextColor(0xFF757575);
                timeView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                card.addView(timeView);

                card.setTag(new View[]{titleView, previewView, timeView});
            } else {
                card = (LinearLayout) convertView;
                View[] tags = (View[]) card.getTag();
                titleView = (TextView) tags[0];
                previewView = (TextView) tags[1];
                timeView = (TextView) tags[2];
            }

            NoteDbHelper.Note n = notes.get(pos);
            String title = n.title.trim().isEmpty() ? "无标题" : n.title.trim();
            titleView.setText(title);
            if (n.content.trim().isEmpty()) {
                previewView.setVisibility(View.GONE);
            } else {
                previewView.setVisibility(View.VISIBLE);
                previewView.setText(n.content.trim());
            }
            timeView.setText(dateFormat.format(new Date(n.updatedAt)));
            return card;
        }
    }
}
