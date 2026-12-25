package com.wdbj.notes;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

public class NoteEditActivity extends Activity {
    public static final String EXTRA_NOTE_ID = "note_id";

    private static final int BG_DARK = 0xFF121212;
    private static final int TEXT_PRIMARY = 0xFFE0E0E0;
    private static final int TEXT_SECONDARY = 0xFF9E9E9E;
    private static final int ACCENT = 0xFFBB86FC;

    private NoteDbHelper db;
    private long noteId = -1;
    private EditText titleEdit;
    private EditText contentEdit;
    private TextView countView;
    private boolean deleted = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        db = new NoteDbHelper(this);
        noteId = getIntent().getLongExtra(EXTRA_NOTE_ID, -1);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG_DARK);
        root.setPadding(dp(16), dp(12), dp(16), dp(16));

        // Top bar
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(0, 0, 0, dp(10));

        TextView backBtn = new TextView(this);
        backBtn.setText("← 返回");
        backBtn.setTextColor(ACCENT);
        backBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        backBtn.setPadding(0, dp(6), dp(16), dp(6));
        backBtn.setOnClickListener(v -> finish());
        topBar.addView(backBtn);

        countView = new TextView(this);
        countView.setTextColor(TEXT_SECONDARY);
        countView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        countView.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams countLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        topBar.addView(countView, countLp);

        if (noteId != -1) {
            TextView delBtn = new TextView(this);
            delBtn.setText("删除");
            delBtn.setTextColor(0xFFCF6679);
            delBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            delBtn.setPadding(dp(16), dp(6), 0, dp(6));
            delBtn.setOnClickListener(v -> new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                    .setTitle("删除笔记")
                    .setMessage("确定要删除这条笔记吗？")
                    .setPositiveButton("删除", (d, w) -> {
                        deleted = true;
                        db.deleteNote(noteId);
                        finish();
                    })
                    .setNegativeButton("取消", null)
                    .show());
            topBar.addView(delBtn);
        }

        root.addView(topBar);

        // Title
        titleEdit = new EditText(this);
        titleEdit.setHint("标题");
        titleEdit.setHintTextColor(TEXT_SECONDARY);
        titleEdit.setTextColor(TEXT_PRIMARY);
        titleEdit.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        titleEdit.setBackground(null);
        titleEdit.setSingleLine(true);
        titleEdit.setPadding(0, dp(6), 0, dp(10));
        root.addView(titleEdit);

        // Divider
        View divider = new View(this);
        divider.setBackgroundColor(0xFF2C2C2C);
        LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        divLp.bottomMargin = dp(10);
        root.addView(divider, divLp);

        // Content
        contentEdit = new EditText(this);
        contentEdit.setHint("开始记录...");
        contentEdit.setHintTextColor(TEXT_SECONDARY);
        contentEdit.setTextColor(TEXT_PRIMARY);
        contentEdit.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        contentEdit.setBackground(null);
        contentEdit.setGravity(Gravity.TOP | Gravity.START);
        contentEdit.setLineSpacing(0f, 1.25f);
        LinearLayout.LayoutParams contentLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        root.addView(contentEdit, contentLp);

        contentEdit.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                updateCount();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        if (noteId != -1) {
            NoteDbHelper.Note note = db.getNote(noteId);
            if (note != null) {
                titleEdit.setText(note.title);
                contentEdit.setText(note.content);
            }
        }
        updateCount();
        setContentView(root);
    }

    private void updateCount() {
        int len = contentEdit.getText().length();
        countView.setText(len + " 字");
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (!deleted) {
            saveNote();
        }
    }

    private void saveNote() {
        String title = titleEdit.getText().toString();
        String content = contentEdit.getText().toString();
        if (title.trim().isEmpty() && content.trim().isEmpty()) {
            if (noteId != -1) {
                db.deleteNote(noteId);
                noteId = -1;
            }
            return;
        }
        if (noteId == -1) {
            noteId = db.insertNote(title, content);
        } else {
            db.updateNote(noteId, title, content);
        }
    }

    private int dp(int v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }
}
