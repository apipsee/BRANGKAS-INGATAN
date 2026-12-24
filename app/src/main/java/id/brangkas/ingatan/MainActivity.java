package id.brangkas.ingatan;

import android.app.Activity;
import android.app.DatePickerDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.ArrayAdapter;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final int REQ_PHOTO = 201;
    private static final int FILTER_ALL = 0, FILTER_SOON = 1, FILTER_EXPIRED = 2;
    private static final DateTimeFormatter SHOW = DateTimeFormatter.ofPattern("d MMM yyyy", new Locale("id", "ID"));

    private final List<Doc> all = new ArrayList<>();
    private final List<Doc> visible = new ArrayList<>();
    private Vault vault;
    private Ui ui;
    private boolean dark;
    private int filter = FILTER_ALL;
    private ListView list;
    private DocAdapter adapter;
    private TextView heroCount, heroSub;
    private final List<View> tiles = new ArrayList<>();
    private Typeface display;

    // form state
    private Doc editing;
    private byte[] pendingPhoto;
    private String pendingPhotoOld;
    private Button photoBtn;
    private android.app.AlertDialog detailDialog;

    @Override protected void onCreate(Bundle savedInstanceState) {
        dark = getSharedPreferences("ui", 0).getBoolean("dark", true);
        setTheme(dark ? R.style.AppTheme_Dark : R.style.AppTheme);
        super.onCreate(savedInstanceState);
        ui = new Ui(this, dark);
        vault = new Vault(this);
        display = Typeface.createFromAsset(getAssets(), "fonts/Righteous-Regular.ttf");
        applySystemBars();
        buildUi();
        reload();
    }

    private void applySystemBars() {
        Window window = getWindow();
        window.setStatusBarColor(Color.TRANSPARENT);
        window.setNavigationBarColor(Color.TRANSPARENT);
        int flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
        if (!dark) flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        window.getDecorView().setSystemUiVisibility(flags);
    }

    private void toggleTheme() {
        dark = !dark;
        getSharedPreferences("ui", 0).edit().putBoolean("dark", dark).apply();
        recreate();
    }

    // ---------- UI ----------

    private void buildUi() {
        LinearLayout root = column();
        root.setBackground(ui.background());
        DisplayMetrics metrics = getResources().getDisplayMetrics();
        int side = Math.max(dp(20), (metrics.widthPixels - dp(560)) / 2);
        root.setPadding(side, dp(16), side, 0);
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            v.setPadding(side, dp(16) + insets.getSystemWindowInsetTop(), side, 0);
            return insets;
        });

        LinearLayout top = row();
        top.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout titles = column();
        titles.setPadding(dp(8), 0, dp(8), 0);
        TextView title = text("BRANGKAS", 26, ui.ink, true);
        title.setTypeface(display);
        TextView subtitle = text("Dokumen penting, ingat masa berlakunya.", 12, ui.muted, false);
        titles.addView(title);
        titles.addView(subtitle);
        top.addView(titles, new LinearLayout.LayoutParams(0, -2, 1));
        top.addView(iconButton(dark ? R.drawable.ic_sun : R.drawable.ic_moon,
                dark ? "Ganti ke tema terang" : "Ganti ke tema gelap", v -> toggleTheme()));
        top.addView(iconButton(R.drawable.ic_menu, "Menu lain", this::showMenu));
        root.addView(top);

        // hero: one of the two glass surfaces
        LinearLayout hero = column();
        hero.setBackground(ui.heroGlass());
        hero.setElevation(dp(10));
        hero.setPadding(dp(20), dp(18), dp(20), dp(18));
        LinearLayout.LayoutParams heroParams = new LinearLayout.LayoutParams(-1, -2);
        heroParams.topMargin = dp(22);
        root.addView(hero, heroParams);
        hero.addView(text("ISI BRANGKAS", 11, Color.parseColor("#E8D9FF"), true));
        heroCount = text("", 30, Color.WHITE, true);
        heroCount.setPadding(0, dp(6), 0, dp(4));
        hero.addView(heroCount);
        heroSub = text("", 12, Color.parseColor("#E8D9FF"), false);
        hero.addView(heroSub);

        // icon tiles: features as icons only, solid (not glass)
        LinearLayout tileRow = row();
        LinearLayout.LayoutParams tileRowParams = new LinearLayout.LayoutParams(-1, -2);
        tileRowParams.topMargin = dp(16);
        root.addView(tileRow, tileRowParams);
        tiles.clear();
        tileRow.addView(tile(R.drawable.ic_doc, "Semua dokumen", FILTER_ALL));
        tileRow.addView(tile(R.drawable.ic_clock, "Segera kedaluwarsa", FILTER_SOON));
        tileRow.addView(tile(R.drawable.ic_warn, "Sudah kedaluwarsa", FILTER_EXPIRED));
        tileRow.addView(addTile());

        LinearLayout sectionRow = row();
        sectionRow.setGravity(Gravity.CENTER_VERTICAL);
        sectionRow.setPadding(0, dp(20), 0, dp(10));
        sectionRow.addView(text("DOKUMEN", 11, ui.muted, true), new LinearLayout.LayoutParams(0, -2, 1));
        root.addView(sectionRow);

        FrameLayout body = new FrameLayout(this);
        root.addView(body, new LinearLayout.LayoutParams(-1, 0, 1));
        list = new ListView(this);
        list.setDivider(null);
        list.setDividerHeight(0);
        list.setClipToPadding(false);
        list.setPadding(0, 0, 0, dp(24));
        list.setSelector(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        adapter = new DocAdapter();
        list.setAdapter(adapter);
        body.addView(list);
        TextView empty = text("Belum ada dokumen.\nTekan ikon + untuk menambah.", 13, ui.muted, false);
        empty.setGravity(Gravity.CENTER);
        empty.setPadding(dp(16), dp(40), dp(16), dp(40));
        list.setEmptyView(empty);
        body.addView(empty);

        setContentView(root);
        refreshTiles();
    }

    private View tile(int icon, String description, int target) {
        ImageView iv = new ImageView(this);
        iv.setImageResource(icon);
        iv.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        iv.setPadding(dp(14), dp(14), dp(14), dp(14));
        iv.setContentDescription(description);
        iv.setClickable(true);
        iv.setFocusable(true);
        iv.setOnClickListener(v -> { filter = target; refreshTiles(); reload(); });
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(64), 1);
        p.setMargins(dp(3), 0, dp(3), 0);
        iv.setLayoutParams(p);
        tiles.add(iv);
        return iv;
    }

    private View addTile() {
        ImageView iv = new ImageView(this);
        iv.setImageResource(R.drawable.ic_add);
        iv.setImageTintList(ColorStateList.valueOf(Color.WHITE));
        iv.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        iv.setPadding(dp(14), dp(14), dp(14), dp(14));
        iv.setContentDescription("Tambah dokumen");
        iv.setBackground(ui.solid(true));
        iv.setElevation(dp(4));
        iv.setClickable(true);
        iv.setFocusable(true);
        iv.setOnClickListener(v -> showForm(null));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(64), 1);
        p.setMargins(dp(3), 0, dp(3), 0);
        iv.setLayoutParams(p);
        return iv;
    }

    private void refreshTiles() {
        for (int i = 0; i < tiles.size(); i++) {
            View t = tiles.get(i);
            boolean selected = i == filter;
            t.setBackground(ui.solid(selected));
            ((ImageView) t).setImageTintList(ColorStateList.valueOf(selected ? Color.WHITE : ui.muted));
        }
    }

    // ---------- data ----------

    private void reload() {
        all.clear();
        all.addAll(vault.all());
        all.sort(Comparator.comparingInt(d -> d.expiry.isEmpty() ? 1 : 0));
        visible.clear();
        int soon = 0, expired = 0;
        for (Doc d : all) {
            int status = status(d);
            if (status == 1) soon++;
            if (status == 2) expired++;
            if (filter == FILTER_ALL || (filter == FILTER_SOON && status == 1) || (filter == FILTER_EXPIRED && status == 2))
                visible.add(d);
        }
        visible.sort(Comparator.comparingLong((Doc d) -> d.expiry.isEmpty() ? Long.MAX_VALUE : daysLeft(d)));
        heroCount.setText(all.size() + " dokumen");
        if (expired == 0 && soon == 0) heroSub.setText("Semua dokumen aman");
        else heroSub.setText(soon + " mendekati · " + expired + " kedaluwarsa");
        adapter.notifyDataSetChanged();
    }

    private long daysLeft(Doc d) {
        return ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(d.expiry));
    }

    /** 0 = aman / tanpa tanggal, 1 = <= 30 hari, 2 = kedaluwarsa */
    private int status(Doc d) {
        if (d.expiry == null || d.expiry.isEmpty()) return 0;
        long days = daysLeft(d);
        if (days < 0) return 2;
        if (days <= 30) return 1;
        return 0;
    }

    private String statusText(Doc d) {
        if (d.expiry == null || d.expiry.isEmpty()) return "Tanpa masa berlaku";
        long days = daysLeft(d);
        if (days < 0) return "Kedaluwarsa";
        if (days == 0) return "Hari ini";
        if (days <= 30) return days + " hari lagi";
        return "Aman";
    }

    private int statusColor(Doc d) {
        int s = status(d);
        return s == 2 ? ui.danger : s == 1 ? ui.warn : ui.muted;
    }

    // ---------- form ----------

    private void showForm(Doc existing) {
        editing = existing;
        pendingPhoto = null;
        pendingPhotoOld = existing == null ? null : existing.photo;
        photoBtn = null;

        LinearLayout form = column();
        form.setPadding(dp(20), dp(8), dp(20), dp(4));

        EditText name = input("Nama dokumen (mis. STNK Honda)", existing == null ? "" : existing.name);
        form.addView(name, fieldParams());

        Spinner type = new Spinner(this);
        ui.spinner(type);
        ArrayAdapter<String> ta = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, Vault.TYPES);
        ta.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        type.setAdapter(ta);
        if (existing != null) {
            for (int i = 0; i < Vault.TYPES.length; i++)
                if (Vault.TYPES[i].equals(existing.type)) type.setSelection(i);
        }
        form.addView(type, fieldParams());

        EditText number = input("Nomor dokumen", existing == null ? "" : existing.number);
        number.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        form.addView(number, fieldParams());

        final String[] expiry = {existing == null ? "" : existing.expiry};
        Button date = button(expiry[0].isEmpty() ? "Pilih masa berlaku (opsional)" : "Berlaku sampai " + LocalDate.parse(expiry[0]).format(SHOW),
                null);
        date.setOnClickListener(v -> {
            LocalDate base = expiry[0].isEmpty() ? LocalDate.now() : LocalDate.parse(expiry[0]);
            new DatePickerDialog(this, (dp, y, m, d) -> {
                expiry[0] = LocalDate.of(y, m + 1, d).toString();
                date.setText("Berlaku sampai " + LocalDate.of(y, m + 1, d).format(SHOW));
            }, base.getYear(), base.getMonthValue() - 1, base.getDayOfMonth()).show();
        });
        form.addView(date, fieldParams());

        EditText note = input("Catatan (opsional)", existing == null ? "" : existing.note);
        form.addView(note, fieldParams());

        Button photo = button(photoLabel(), null);
        photoBtn = photo;
        photo.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("image/*");
            startActivityForResult(intent, REQ_PHOTO);
        });
        form.addView(photo, fieldParams());

        ScrollView scroll = new ScrollView(this);
        scroll.addView(form);

        android.app.AlertDialog dialog = ui.dialog()
                .setTitle(existing == null ? "Dokumen baru" : "Ubah dokumen")
                .setView(scroll)
                .setNegativeButton("Batal", null)
                .setPositiveButton("Simpan", null)
                .show();
        dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String nm = name.getText().toString().trim();
            if (nm.isEmpty()) {
                name.setError("Nama wajib diisi");
                name.requestFocus();
                return;
            }
            Doc d = editing != null ? editing : new Doc();
            d.name = nm;
            d.type = Vault.TYPES[type.getSelectedItemPosition()];
            d.number = number.getText().toString().trim();
            d.expiry = expiry[0];
            d.note = note.getText().toString().trim();
            try {
                if (pendingPhoto != null) {
                    String fresh = vault.writePhoto(pendingPhoto);
                    if (pendingPhotoOld != null) vault.deletePhoto(pendingPhotoOld);
                    d.photo = fresh;
                }
                vault.save(d);
            } catch (Exception e) {
                Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
                return;
            }
            dialog.dismiss();
            boolean fromDetail = detailDialog != null;
            if (fromDetail) {
                detailDialog.dismiss();
                detailDialog = null;
            }
            reload();
            if (fromDetail && d.id > 0) showDetail(d);
        });
    }

    private String photoLabel() {
        if (pendingPhoto != null) return "Foto siap disimpan";
        if (pendingPhotoOld != null && !pendingPhotoOld.isEmpty()) return "Ganti foto";
        return "Pilih foto (opsional)";
    }

    private EditText input(String hint, String value) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setText(value);
        ui.input(e);
        return e;
    }

    private LinearLayout.LayoutParams fieldParams() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(8);
        return p;
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_PHOTO || resultCode != RESULT_OK || data == null || data.getData() == null) return;
        try {
            byte[] jpeg = shrink(data.getData());
            if (jpeg == null) throw new IllegalStateException("Gambar tidak dapat dibaca");
            pendingPhoto = jpeg;
            if (photoBtn != null) photoBtn.setText(photoLabel());
        } catch (Exception e) {
            Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private byte[] shrink(Uri uri) throws Exception {
        byte[] raw;
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            if (in == null) return null;
            raw = Vault.readAll(in);
        }
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(raw, 0, raw.length, bounds);
        int sample = 1;
        while (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 1600) sample *= 2;
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        Bitmap bmp = BitmapFactory.decodeByteArray(raw, 0, raw.length, opts);
        if (bmp == null) return null;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        bmp.compress(Bitmap.CompressFormat.JPEG, 85, out);
        return out.toByteArray();
    }

    // ---------- detail ----------

    private void showDetail(Doc d) {
        LinearLayout box = column();
        box.setPadding(dp(20), dp(8), dp(20), dp(4));

        byte[] jpg = vault.readPhoto(d.photo);
        if (jpg != null) {
            ImageView img = new ImageView(this);
            img.setAdjustViewBounds(true);
            img.setScaleType(ImageView.ScaleType.FIT_CENTER);
            img.setContentDescription("Foto " + d.name);
            img.setImageBitmap(BitmapFactory.decodeByteArray(jpg, 0, jpg.length));
            LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(-1, dp(180));
            ip.topMargin = dp(4);
            ip.bottomMargin = dp(8);
            box.addView(img, ip);
        }

        box.addView(text(d.type + " · " + d.name, 17, ui.ink, true));
        box.addView(line("Nomor", d.number.isEmpty() ? "—" : d.number));
        box.addView(line("Masa berlaku", d.expiry.isEmpty() ? "—" : LocalDate.parse(d.expiry).format(SHOW)));
        box.addView(coloredLine("Status", statusText(d), statusColor(d)));
        if (!d.note.isEmpty()) box.addView(line("Catatan", d.note));

        LinearLayout actions = row();
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(-1, -2);
        ap.topMargin = dp(14);
        Button edit = ui.button(this, "Ubah", v -> showForm(d));
        Button del = ui.button(this, "Hapus", v -> confirmDelete(d));
        del.setTextColor(ui.danger);
        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0, -2, 1);
        half.rightMargin = dp(4);
        actions.addView(edit, half);
        actions.addView(del, new LinearLayout.LayoutParams(0, -2, 1));
        box.addView(actions, ap);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        detailDialog = ui.dialog().setTitle("Detail").setView(scroll)
                .setPositiveButton("Tutup", (dlg, w) -> detailDialog = null).show();
    }

    private TextView line(String label, String value) {
        return coloredLine(label, value, ui.ink);
    }

    private TextView coloredLine(String label, String value, int color) {
        TextView t = text(label.toUpperCase(new Locale("id", "ID")) + "\n" + value, 13, ui.muted, false);
        t.setPadding(0, dp(8), 0, 0);
        android.text.SpannableString s = new android.text.SpannableString(t.getText());
        s.setSpan(new android.text.style.ForegroundColorSpan(color), label.length() + 1, s.length(),
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        s.setSpan(new android.text.style.StyleSpan(Typeface.BOLD), label.length() + 1, s.length(),
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        t.setText(s);
        return t;
    }

    private void confirmDelete(Doc d) {
        ui.dialog().setTitle("Hapus dokumen?")
                .setMessage("\"" + d.name + "\" beserta fotonya akan dihapus permanen.")
                .setNegativeButton("Batal", null)
                .setPositiveButton("Hapus", (dlg, w) -> {
                    vault.delete(d);
                    if (detailDialog != null) {
                        detailDialog.dismiss();
                        detailDialog = null;
                    }
                    reload();
                })
                .show();
    }

    private void showMenu(View anchor) {
        String[] items = {"Tentang aplikasi"};
        ui.dialog().setTitle("Menu").setItems(items, (d, which) -> ui.dialog()
                .setTitle("Brangkas Ingatan 1.0.0")
                .setMessage("Brankas dokumen pribadi: KTP, KK, SIM, STNK, BPKB, dan lainnya.\n\n"
                        + "Data tersimpan lokal di perangkat. Foto dienkripsi AES-GCM dengan kunci di Android Keystore. "
                        + "Tidak ada akun, iklan, atau izin internet.\n\n"
                        + "Pengaman: dokumen tidak dipindai ke server mana pun.")
                .setPositiveButton("OK", null).show()).show();
    }

    // ---------- adapter ----------

    private final class DocAdapter extends BaseAdapter {
        @Override public int getCount() { return visible.size(); }
        @Override public Doc getItem(int position) { return visible.get(position); }
        @Override public long getItemId(int position) { return getItem(position).id; }

        @Override public View getView(int position, View convertView, ViewGroup parent) {
            Doc doc = getItem(position);
            LinearLayout item = row();
            item.setGravity(Gravity.CENTER_VERTICAL);
            item.setBackground(ui.solid(false));
            item.setElevation(dp(3));
            item.setPadding(dp(14), dp(12), dp(14), dp(12));

            TextView badge = text(doc.type.isEmpty() ? "?" : doc.type.substring(0, 1), 15,
                    ui.dark ? Color.WHITE : Color.WHITE, true);
            badge.setGravity(Gravity.CENTER);
            badge.setBackground(ui.primaryBadge());
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(dp(42), dp(42));
            item.addView(badge, bp);

            LinearLayout info = column();
            info.setPadding(dp(12), 0, dp(8), 0);
            info.addView(text(doc.name, 15, ui.ink, true));
            String sub = doc.type + (doc.number.isEmpty() ? "" : " · " + doc.number)
                    + (doc.expiry.isEmpty() ? "" : " · s/d " + LocalDate.parse(doc.expiry).format(SHOW));
            info.addView(text(sub, 12, ui.muted, false));
            item.addView(info, new LinearLayout.LayoutParams(0, -2, 1));

            item.addView(text(statusText(doc), 12, statusColor(doc), true));
            item.setOnClickListener(v -> showDetail(doc));
            item.setLayoutParams(margins(0, 0, 0, 8));
            return item;
        }
    }

    // ---------- helpers ----------

    private LinearLayout column() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    private LinearLayout row() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.HORIZONTAL); return l; }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setTypeface(Typeface.DEFAULT, bold ? Typeface.BOLD : Typeface.NORMAL);
        return t;
    }

    private Button button(String label, View.OnClickListener listener) {
        return ui.button(this, label, listener);
    }

    private ImageButton iconButton(int icon, String description, View.OnClickListener listener) {
        ImageButton b = new ImageButton(this);
        b.setImageResource(icon);
        b.setImageTintList(ColorStateList.valueOf(ui.muted));
        b.setBackground(ui.solid(false));
        b.setContentDescription(description);
        b.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        b.setPadding(dp(10), dp(10), dp(10), dp(10));
        b.setOnClickListener(listener);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(44), dp(44));
        p.setMargins(dp(3), 0, dp(3), 0);
        b.setLayoutParams(p);
        return b;
    }

    private LinearLayout.LayoutParams margins(int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.setMargins(dp(l), dp(t), dp(r), dp(b));
        return p;
    }

    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
}
