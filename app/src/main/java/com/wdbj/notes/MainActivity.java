package com.wdbj.notes;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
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
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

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

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        db = new NoteDbHelper(this);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(BG_DARK);

        LinearLayout mainCol = new LinearLayout(this);
        mainCol.setOrientation(LinearLayout.VERTICAL);
        mainCol.setPadding(dp(16), dp(16), dp(16), 0);

        // Header bar
        LinearLayout headerBar = new LinearLayout(this);
        headerBar.setOrientation(LinearLayout.HORIZONTAL);
        headerBar.setGravity(Gravity.CENTER_VERTICAL);
        headerBar.setPadding(0, 0, 0, dp(12));

        TextView header = new TextView(this);
        header.setText("web".equals(BuildConfig.APP_MODE) ? "wdbj 网页" : "wdbj 直连");
        header.setTextColor(TEXT_PRIMARY);
        header.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        headerBar.addView(header, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if ("web".equals(BuildConfig.APP_MODE)) {
            TextView shareBtn = makeActionBtn("共享网页");
            shareBtn.setOnClickListener(v -> showWebShareDialog());
            headerBar.addView(shareBtn);
        } else {
            TextView sendBtn = makeActionBtn("发送");
            sendBtn.setOnClickListener(v -> showSendDialog());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = dp(8);
            headerBar.addView(sendBtn, lp);

            TextView recvBtn = makeActionBtn("接收");
            recvBtn.setOnClickListener(v -> showReceiveDialog());
            headerBar.addView(recvBtn);
        }
        mainCol.addView(headerBar);

        // Search box
        searchBox = new EditText(this);
        searchBox.setHint("搜索常用语...");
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
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { loadNotes(); }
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
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("wdbj", note.content));
                Toast.makeText(MainActivity.this, "已复制", Toast.LENGTH_SHORT).show();
            }
        });

        listView.setOnItemLongClickListener((parent, view, position, id) -> {
            NoteDbHelper.Note note = notes.get(position);
            new AlertDialog.Builder(MainActivity.this, android.R.style.Theme_Material_Dialog_Alert)
                    .setItems(new String[]{"编辑", "删除"}, (d, which) -> {
                        if (which == 0) {
                            Intent intent = new Intent(MainActivity.this, NoteEditActivity.class);
                            intent.putExtra(NoteEditActivity.EXTRA_NOTE_ID, note.id);
                            startActivity(intent);
                        } else {
                            db.deleteNote(note.id);
                            loadNotes();
                        }
                    })
                    .show();
            return true;
        });

        mainCol.addView(listView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(mainCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Empty state
        emptyView = new TextView(this);
        emptyView.setText("暂无常用语\n点击右下角 + 添加\n点击条目即可复制，长按编辑或删除");
        emptyView.setTextColor(TEXT_SECONDARY);
        emptyView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        emptyView.setGravity(Gravity.CENTER);
        root.addView(emptyView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));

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

    private TextView makeActionBtn(String text) {
        TextView btn = new TextView(this);
        btn.setText(text);
        btn.setTextColor(Color.BLACK);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        btn.setPadding(dp(12), dp(6), dp(12), dp(6));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(ACCENT);
        bg.setCornerRadius(dp(8));
        btn.setBackground(bg);
        return btn;
    }

    private void showWebShareDialog() {
        LanServer server = new LanServer(db);
        try {
            int port = server.start();
            String url = "http://" + LanServer.getLanIp() + ":" + port;
            Bitmap qr = SimpleQr.encode(url, dp(220));

            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setGravity(Gravity.CENTER_HORIZONTAL);
            box.setPadding(dp(20), dp(16), dp(20), dp(10));

            if (qr != null) {
                ImageView iv = new ImageView(this);
                iv.setImageBitmap(qr);
                box.addView(iv, new LinearLayout.LayoutParams(dp(220), dp(220)));
            }
            TextView tv = new TextView(this);
            tv.setText("同 Wi-Fi 下用浏览器扫码或打开：\n" + url);
            tv.setTextColor(TEXT_PRIMARY);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            tv.setGravity(Gravity.CENTER);
            tv.setPadding(0, dp(12), 0, 0);
            box.addView(tv);

            new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                    .setTitle("局域网临时网页")
                    .setView(box)
                    .setPositiveButton("关闭", (d, w) -> server.stop())
                    .setOnDismissListener(d -> server.stop())
                    .show();
        } catch (Exception e) {
            server.stop();
            Toast.makeText(this, "启动失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void showSendDialog() {
        LanServer server = new LanServer(db);
        try {
            int port = server.start();
            String addr = LanServer.getLanIp() + ":" + port;
            new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                    .setTitle("局域网发送")
                    .setMessage("请在另一台手机点击「接收」并输入：\n\n" + addr)
                    .setPositiveButton("关闭", (d, w) -> server.stop())
                    .setOnDismissListener(d -> server.stop())
                    .show();
        } catch (Exception e) {
            server.stop();
            Toast.makeText(this, "启动失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void showReceiveDialog() {
        EditText input = new EditText(this);
        input.setHint("例如 192.168.1.5:54321");
        input.setHintTextColor(TEXT_SECONDARY);
        input.setTextColor(TEXT_PRIMARY);
        input.setSingleLine(true);
        input.setPadding(dp(16), dp(12), dp(16), dp(12));

        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle("局域网接收")
                .setMessage("输入发送方显示的地址：")
                .setView(input)
                .setPositiveButton("同步", (d, w) -> {
                    String addr = input.getText().toString().trim();
                    if (!addr.isEmpty()) fetchAndMerge(addr);
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void fetchAndMerge(String addr) {
        new Thread(() -> {
            try {
                URL url = new URL("http://" + addr + "/api/notes");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setConnectTimeout(4000);
                conn.setReadTimeout(4000);
                StringBuilder sb = new StringBuilder();
                try (BufferedReader br = new BufferedReader(
                        new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = br.readLine()) != null) sb.append(line);
                }
                JSONArray arr = new JSONArray(sb.toString());
                Set<String> existing = new HashSet<>();
                for (NoteDbHelper.Note n : db.getAllNotes("")) {
                    existing.add(n.content.trim());
                }
                int added = 0;
                for (int i = 0; i < arr.length(); i++) {
                    String c = arr.getString(i).trim();
                    if (!c.isEmpty() && !existing.contains(c)) {
                        db.insertNote("", c);
                        existing.add(c);
                        added++;
                    }
                }
                int finalAdded = added;
                runOnUiThread(() -> {
                    loadNotes();
                    Toast.makeText(this, "同步完成，新增 " + finalAdded + " 条", Toast.LENGTH_SHORT).show();
                });
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, "连接失败，请确认同一 Wi-Fi", Toast.LENGTH_SHORT).show());
            }
        }).start();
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
            TextView contentView;
            TextView copyHint;

            if (convertView == null) {
                card = new LinearLayout(MainActivity.this);
                card.setOrientation(LinearLayout.HORIZONTAL);
                card.setGravity(Gravity.CENTER_VERTICAL);
                card.setPadding(dp(14), dp(14), dp(14), dp(14));
                GradientDrawable bg = new GradientDrawable();
                bg.setColor(SURFACE_DARK);
                bg.setCornerRadius(dp(10));
                card.setBackground(bg);

                contentView = new TextView(MainActivity.this);
                contentView.setTextColor(TEXT_PRIMARY);
                contentView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
                contentView.setMaxLines(4);
                contentView.setEllipsize(TextUtils.TruncateAt.END);
                contentView.setLineSpacing(0f, 1.2f);
                LinearLayout.LayoutParams contentLp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                contentLp.rightMargin = dp(10);
                card.addView(contentView, contentLp);

                copyHint = new TextView(MainActivity.this);
                copyHint.setText("复制");
                copyHint.setTextColor(ACCENT);
                copyHint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
                card.addView(copyHint);

                card.setTag(new View[]{contentView, copyHint});
            } else {
                card = (LinearLayout) convertView;
                View[] tags = (View[]) card.getTag();
                contentView = (TextView) tags[0];
            }

            NoteDbHelper.Note n = notes.get(pos);
            contentView.setText(n.content.trim());
            return card;
        }
    }
}
