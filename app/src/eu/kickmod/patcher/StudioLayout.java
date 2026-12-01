package eu.kickmod.patcher;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.SpannableStringBuilder;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.File;
import java.util.Locale;
import java.util.function.IntConsumer;

/**
 * Interfejs TV wedlug kanwy "Patcher TV: nowy wyglad", wariant B: jedna akcja na ekran, fokus pilota w limonce.
 * Polozenia sa w pikselach projektu 1920x1080, zmierzone na ekranie wzorcowym (Ui przelicza je na urzadzenie).
 */
final class StudioLayout {
    static final int INFO = 0, WARN = 1, ERROR = 2, GOOD = 3;
    static final int SUPPORTED = 1, OTHER_VERSION = 2;
    private static final String[] PHASES = {"Verifying the original", "Applying modifications", "Signing on this TV", "Verifying the result"};
    private static final String[] PHASE_LABELS = {"Verify original", "Apply modifications", "Sign on this TV", "Verify result"};
    private static final int[] PHASE_AT = {0, 15, 83, 96};
    private static final int START = 0, PATCH = 1, WORK = 2, READY = 3;
    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT, WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    final Activity activity;
    final FrameLayout root;
    final Button download, haveFile, choose, downloads, cancel, install, save, goPatch, updates;
    final View[] nav = new View[3];
    IntConsumer select = value -> {};
    long seconds;

    private final Ui ui;
    private final Ui.Wallpaper wallpaper;
    private final SupportProfile support;
    private final FrameLayout stage, pipeline;
    private final FrameLayout[] page = new FrameLayout[4];
    private final Ui.Tile[] tiles = new Ui.Tile[3];
    private final Ui.Ring ring;
    private final Ui.PhaseIcon[] phaseIcons = new Ui.PhaseIcon[4];
    private final TextView[] phaseChips = new TextView[4];
    private final LinearLayout phaseRow;
    private final TextView workTitle, workDetail, readyBody, toast;
    private final View lens, readyFull, readyEmpty;
    private final ValueAnimator spin = ValueAnimator.ofFloat(0, 360);
    private final Runnable hideToast;
    private int section, shown = -1;
    private boolean working, presenting, hasResult;
    private FrameLayout sheet;
    private View sheetReturn;

    StudioLayout(Activity activity, SupportProfile support) {
        this.activity = activity;
        this.support = support;
        ui = new Ui(activity);
        root = ui.frame();
        wallpaper = ui.new Wallpaper();
        root.setBackground(wallpaper);
        stage = ui.frame();
        root.addView(stage, new FrameLayout.LayoutParams(ui.p(1920), ui.p(1080), Gravity.CENTER));

        View markGlow = new View(activity);
        markGlow.setBackground(ui.glass().radius(19).shadow(Ui.lime(.55f), 30, -8, 12));
        ui.place(stage, markGlow, 80, 68, 64, 64);
        ImageView mark = new ImageView(activity);
        mark.setImageDrawable(ui.drawable("mark"));
        ui.place(stage, mark, 80, 68, 64, 64);
        TextView name = ui.text("KICK ANDROID TV MOD", 25, 0xffffffff, ui.tight800);
        name.setLetterSpacing(.11f);
        ui.placeText(stage, name, 164, 67.8f, -1, 28.8f);
        ui.placeText(stage, ui.text("Patcher " + versionName() + " · unofficial", 23, Ui.white(.6f), ui.inter400), 164, 100.6f, -1, 27.6f);

        updates = ui.pill("Updates", "refresh", null, false, true);
        FrameLayout.LayoutParams updateAt = new FrameLayout.LayoutParams(WRAP, ui.p(72), Gravity.TOP | Gravity.END);
        updateAt.topMargin = ui.p(62);
        updateAt.rightMargin = ui.p(80);
        stage.addView(updates, updateAt);

        FrameLayout steps = ui.frame();
        steps.setBackground(ui.panel(9999));
        ui.place(stage, steps, 567, 56, 786, 84);
        lens = new View(activity);
        lens.setBackground(ui.lens());
        ui.place(steps, lens, 6, 6, 258, 72);
        String[] labels = {"Original", "Patch", "Install"};
        for (int i = 0; i < nav.length; i++) {
            final int index = i;
            Ui.Step step = ui.new Step(i + 1, labels[i]);
            ui.place(steps, step, 6 + 258 * i, 6, 258, 72);
            step.setOnFocusChangeListener((v, focused) -> { if (focused && !working && !presenting) select.accept(index); });
            step.setOnClickListener(v -> { select.accept(index); primary().requestFocus(); });
            nav[i] = step;
        }

        for (int i = 0; i < page.length; i++) {
            page[i] = ui.frame();
            page[i].setVisibility(View.GONE);
            stage.addView(page[i], new FrameLayout.LayoutParams(MATCH, MATCH));
        }

        eyebrow(page[START], "STEP 1", " OF 3 · THE ORIGINAL");
        heading(page[START], "A better Kick.", "Starts here.", true, 118, 291.8f);
        body(page[START], "Download Kick for Android TV " + support.version + " from APKMirror, then bring the file here. Everything else happens on this TV.", 557.8f, 1090);
        download = ui.pill("Get original APKM", null, "arrow_up_right", true, false);
        haveFile = ui.pill("I have the file", null, "arrow_right", false, false);
        actions(page[START], 691.8f, download, haveFile);

        eyebrow(page[PATCH], "STEP 2", " OF 3 · MAKE IT YOURS");
        heading(page[PATCH], "Original in.", "Your mod out.", false, 100, 291.8f);
        body(page[PATCH], "Choose the APKM you downloaded. This TV checks it, applies the profile and signs a new app.", 421.8f, 1090);
        choose = ui.pill("Choose APKM", "package", null, true, false);
        downloads = ui.pill("Open Downloads", "folder", null, false, false);
        actions(page[PATCH], 555.8f, choose, downloads);
        features(page[PATCH]);

        ring = ui.new Ring();
        ui.place(page[WORK], ring, 795, 194, 330, 330);
        workTitle = ui.text(PHASES[0], 56, 0xffffffff, ui.tight700);
        workTitle.setLetterSpacing(-.014f);
        workTitle.setGravity(Gravity.CENTER_HORIZONTAL);
        ui.placeText(page[WORK], workTitle, 0, 558, 1920, 61.6f);
        workDetail = body(page[WORK], "", 631.6f, 1500);
        phaseRow = row();
        for (int i = 0; i < phaseChips.length; i++) {
            phaseIcons[i] = ui.new PhaseIcon();
            phaseIcons[i].setBounds(0, 0, ui.p(36), ui.p(36));
            TextView chip = ui.text(PHASE_LABELS[i], 27, Ui.white(.5f), ui.inter500);
            chip.setBackground(ui.chip(.06f, .09f));
            chip.setGravity(Gravity.CENTER_VERTICAL);
            chip.setPadding(ui.p(14), 0, ui.p(24), 0);
            chip.setCompoundDrawables(phaseIcons[i], null, null, null);
            chip.setCompoundDrawablePadding(ui.p(14));
            phaseChips[i] = chip;
            phaseRow.addView(chip, gap(new LinearLayout.LayoutParams(WRAP, ui.p(60)), i, 14));
        }
        center(page[WORK], phaseRow, 713.6f, 60);
        cancel = ui.pill("Cancel", "close", null, false, false);
        actions(page[WORK], 821.6f, cancel);

        FrameLayout full = ui.frame(), empty = ui.frame();
        page[READY].addView(full, new FrameLayout.LayoutParams(MATCH, MATCH));
        page[READY].addView(empty, new FrameLayout.LayoutParams(MATCH, MATCH));
        readyFull = full;
        readyEmpty = empty;
        Ui.Disc emblem = ui.new Disc();
        emblem.set(ui.glass().fill(0xffa6ff7e, Ui.LIME, .55f, 0xff33cc08).highlight(Ui.white(.65f), 2).glow(Ui.lime(.7f), 90, -6).shadow(Ui.black(.8f), 60, -20, 30),
            "check", 64, Ui.INK);
        ui.place(full, emblem, 898, 232, 124, 124);
        heading(full, "Your mod is ready.", null, false, 100, 386);
        readyBody = body(full, "", 512, 1320);
        install = ui.pill("Install on this TV", "download", null, true, false);
        save = ui.pill("Save a copy", "save", null, false, false);
        actions(full, 598, install, save);
        TextView footnote = ui.text("Keep this patcher installed. It holds the signing key for future updates.", 25, Ui.white(.58f), ui.inter400);
        footnote.setGravity(Gravity.CENTER_HORIZONTAL);
        ui.placeText(full, footnote, 0, 710, 1920, 35);
        Ui.Disc hollow = ui.new Disc();
        hollow.set(ui.glass().base(Ui.white(.06f)).stroke(Ui.white(.2f), 2), "package", 64, Ui.white(.72f));
        ui.place(empty, hollow, 898, 232, 124, 124);
        heading(empty, "Nothing to install yet.", null, false, 100, 386);
        body(empty, "Patch the original first. Your mod will be waiting here.", 512, 1320);
        goPatch = ui.pill("Go to Patch", null, "arrow_right", true, false);
        actions(empty, 598, goPatch);

        // Pasek kafli ma zapas na cienie (56 px nad i 60 pod kaflami), bo przy wygaszaniu idzie przez warstwe sprzetowa,
        // ktora obcina wszystko poza swoimi granicami.
        pipeline = ui.frame();
        ui.place(stage, pipeline, 0, 800, 1920, 280);
        String[][] tileText = {{"package", "Original APKM", "Kick for Android TV " + support.version}, {"spark", "6 modifications", "Applied and signed on this TV"},
            {"tv", "Your mod", "Installs beside the official app"}};
        for (int i = 0; i < tiles.length; i++) {
            tiles[i] = ui.new Tile(tileText[i][0], tileText[i][1], tileText[i][2]);
            ui.place(pipeline, tiles[i], 80 + 610 * i, 56, 540, 164);
            if (i == 0) continue;
            ImageView chevron = new ImageView(activity);
            Drawable arrow = ui.icon("chevron_right");
            arrow.setTint(Ui.white(.36f));
            chevron.setImageDrawable(arrow);
            ui.place(pipeline, chevron, 80 + 610 * i - 53, 56 + 64, 36, 36);
        }

        toast = ui.flatText("", 26, Ui.WHITE, ui.inter500);
        toast.setBackground(ui.glass().base(Ui.tint(0x0c1611, .92f)).stroke(Ui.white(.18f)).highlight(Ui.white(.3f)).shadow(Ui.black(.85f), 60, -20, 30));
        toast.setGravity(Gravity.CENTER_VERTICAL);
        toast.setMaxLines(1);
        toast.setMaxWidth(ui.p(1500));
        toast.setEllipsize(TextUtils.TruncateAt.END);
        toast.setPadding(ui.p(24), 0, ui.p(32), 0);
        toast.setVisibility(View.INVISIBLE);
        toast.setAlpha(0);
        center(stage, toast, 150, 68);
        hideToast = () -> toast.animate().alpha(0).translationY(-ui.p(30)).setDuration(220).withEndAction(() -> toast.setVisibility(View.INVISIBLE)).start();

        spin.setDuration(1000);
        spin.setRepeatCount(ValueAnimator.INFINITE);
        spin.setInterpolator(new LinearInterpolator());
        spin.addUpdateListener(animation -> ring.spin((float) animation.getAnimatedValue()));   // tylko zapis kopii (bez procentu)
        updateState("Updates", false);
        present(0, null);
    }

    // ------------------------------------------------------------------ stan ekranu

    void present(int action, File result) {
        if (working || presenting) return;
        presenting = true;
        section = action == 0 ? 0 : action <= 2 ? 1 : 2;
        hasResult = result != null;
        if (hasResult) {
            String size = String.format(Locale.ROOT, "%.1f MB", result.length() / 1048576.0);
            readyBody.setText("Kick Android TV MOD " + support.version + " · " + size + ". Verified and signed on this TV"
                + (seconds > 0 ? " in " + seconds + " seconds." : "."));
            tiles[2].detail.setText(support.version + " · " + size + " · ready to install");
        } else tiles[2].detail.setText("Installs beside the official app");
        readyFull.setVisibility(hasResult ? View.VISIBLE : View.GONE);
        readyEmpty.setVisibility(hasResult ? View.GONE : View.VISIBLE);
        show(section == 0 ? START : section == 1 ? PATCH : READY);
        presenting = false;
    }

    void working(boolean value) {
        dismiss();
        presenting = true;
        working = value;
        for (View step : nav) {
            step.setEnabled(!value);
            step.setAlpha(value && step != nav[1] ? .4f : 1f);
        }
        Ui.enable(updates, !value);
        pipeline.animate().alpha(value ? 0 : 1).translationY(value ? ui.p(30) : 0).setDuration(300).setInterpolator(Ui.EASE).withLayer().start();
        if (value) {
            ring.reset(false);
            phaseRow.setVisibility(View.VISIBLE);
            workDetail.setText("Keep the patcher open. Your original file stays unchanged.");
            phases(0);
            show(WORK);
        } else {
            spin.cancel();
            show(section == 0 ? START : section == 1 ? PATCH : READY);
        }
        presenting = false;
    }

    /** Postep pracy: procent trafia do pierscienia, a przy patchowaniu wyznacza tez faze. */
    void progress(int percent, String detail) {
        ring.progress(percent);
        if (phaseRow.getVisibility() == View.VISIBLE) {
            int active = 0;
            for (int i = 1; i < PHASE_AT.length; i++) if (percent >= PHASE_AT[i]) active = i;
            phases(active);
        } else if (detail != null) workDetail.setText(detail);
    }

    void saving() {
        working(true);
        ring.reset(true);
        if (!spin.isStarted()) spin.start();
        phaseRow.setVisibility(View.GONE);
        workTitle.setText("Saving your copy");
        workDetail.setText("Keep the patcher open while the APK is written.");
        moveLens(section);
    }

    void updating(String version) {
        working(true);
        phaseRow.setVisibility(View.GONE);
        workTitle.setText("Updating the patcher");
        workDetail.setText("Downloading patcher " + version + ". It is verified on this TV before Android asks for your approval.");
        moveLens(section);
    }

    void updateState(String label, boolean ready) {
        SpannableStringBuilder text = new SpannableStringBuilder(ui.label(label, "refresh", null, 28, 14));
        if (ready) {
            int at = text.length();
            text.append("#");
            text.setSpan(new Ui.DotSpan(ui.p(14), ui.p(14)), at, at + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        updates.setText(text);
        updates.setContentDescription(label);
    }

    void toast(String message) {
        toast.removeCallbacks(hideToast);
        toast.animate().cancel();
        toast.setText(ui.tinted(message, "info", 30, 14, Ui.LIME));
        if (toast.getVisibility() != View.VISIBLE) {
            toast.setVisibility(View.VISIBLE);
            toast.setTranslationY(-ui.p(30));
        }
        toast.animate().alpha(1).translationY(0).setDuration(320).setInterpolator(Ui.SPRING).start();
        toast.postDelayed(hideToast, 3200);
    }

    void focusPrimary() { primary().requestFocus(); }

    void close() {
        spin.cancel();
        toast.removeCallbacks(hideToast);
    }

    private Button primary() { return working ? cancel : section == 0 ? download : section == 1 ? choose : hasResult ? install : goPatch; }

    private void show(int index) {
        int step = index == START ? 0 : index == READY ? 2 : 1;
        for (int i = 0; i < page.length; i++) page[i].setVisibility(i == index ? View.VISIBLE : View.GONE);
        if (shown != index) {
            page[index].setAlpha(0);
            page[index].setTranslationY(ui.p(26));
            page[index].animate().alpha(1).translationY(0).setDuration(320).setInterpolator(Ui.EASE).withLayer().start();
            shown = index;
        }
        moveLens(step);
        for (int i = 0; i < nav.length; i++) {
            boolean done = hasResult ? i < 2 : step == 1 && i == 0;   // ptaszek tylko za to, co naprawde zrobione
            ((Ui.Step) nav[i]).state(i == step, done);
            tiles[i].state(i == step && !working, done);
        }
        wire(step);
    }

    private void moveLens(int step) {
        lens.animate().translationX(ui.p(258) * step).setDuration(460).setInterpolator(Ui.GLIDE).start();
    }

    /** Strzalki pilota: pasek krokow u gory, pod nim jeden rzad przyciskow biezacego ekranu. */
    private void wire(int step) {
        Button[] row = working ? new Button[]{cancel} : section == 0 ? new Button[]{download, haveFile}
            : section == 1 ? new Button[]{choose, downloads} : hasResult ? new Button[]{install, save} : new Button[]{goPatch};
        View[] top = {nav[0], nav[1], nav[2], updates};
        for (int i = 0; i < top.length; i++) {
            top[i].setNextFocusLeftId(top[Math.max(0, i - 1)].getId());
            top[i].setNextFocusRightId(top[Math.min(top.length - 1, i + 1)].getId());
            top[i].setNextFocusUpId(top[i].getId());
            top[i].setNextFocusDownId(row[0].getId());
        }
        for (int i = 0; i < row.length; i++) {
            row[i].setNextFocusLeftId(row[Math.max(0, i - 1)].getId());
            row[i].setNextFocusRightId(row[Math.min(row.length - 1, i + 1)].getId());
            row[i].setNextFocusUpId(working ? row[i].getId() : nav[step].getId());
            row[i].setNextFocusDownId(row[i].getId());
        }
    }

    private void phases(int active) {
        workTitle.setText(PHASES[active]);
        for (int i = 0; i < phaseChips.length; i++) {
            phaseIcons[i].state(i < active ? Ui.PhaseIcon.DONE : i == active ? Ui.PhaseIcon.ACTIVE : Ui.PhaseIcon.WAITING);
            phaseChips[i].setTextColor(i < active ? Ui.white(.8f) : i == active ? 0xffffffff : Ui.white(.5f));
            phaseChips[i].setTypeface(i == active ? ui.inter650 : ui.inter500);
        }
    }

    private String versionName() {
        try { return activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0).versionName; }
        catch (Exception missing) { return ""; }
    }

    // ------------------------------------------------------------------ skladanie ekranow

    private void eyebrow(FrameLayout parent, String strong, String rest) {
        SpannableString value = new SpannableString(strong + rest);
        value.setSpan(new ForegroundColorSpan(Ui.LIME), 0, strong.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        TextView view = ui.text(value, 25, Ui.white(.58f), ui.inter700);
        view.setLetterSpacing(.17f);
        view.setGravity(Gravity.CENTER_HORIZONTAL);
        ui.placeText(parent, view, 0, 236, 1920, 33.8f);
    }

    private void heading(FrameLayout parent, String first, String second, boolean twoLines, float size, float y) {
        SpannableString value = new SpannableString(second == null ? first : first + (twoLines ? "\n" : " ") + second);
        if (second != null) value.setSpan(new ForegroundColorSpan(0xffb4f79a), first.length() + 1, value.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        TextView view = ui.text(value, size, 0xffffffff, ui.tight700);
        view.setLetterSpacing(-.022f);
        view.setGravity(Gravity.CENTER_HORIZONTAL);
        ui.placeText(parent, view, 0, y, 1920, size);
    }

    private TextView body(FrameLayout parent, String value, float y, float width) {
        TextView view = ui.text(value, 31, Ui.white(.76f), ui.inter400);
        view.setGravity(Gravity.CENTER_HORIZONTAL);
        ui.placeText(parent, view, (1920 - width) / 2f, y, width, 44);
        return view;
    }

    private void actions(FrameLayout parent, float y, Button... buttons) {
        LinearLayout row = row();
        for (int i = 0; i < buttons.length; i++) row.addView(buttons[i], gap(new LinearLayout.LayoutParams(WRAP, ui.p(82)), i, 24));
        center(parent, row, y, 82);
    }

    private void features(FrameLayout parent) {
        String[][] items = {{"clock", "Live latency 3 / 5 / 8 s"}, {"raid", "Automatic raids"}, {"wave", "Audio compressor"},
            {"filter", "Category filters"}, {"chat_off", "Chat hidden by default"}, {"hd", "1080p by default"}};
        TextView[] chips = new TextView[items.length];
        int[] width = new int[3];
        for (int i = 0; i < items.length; i++) {
            chips[i] = ui.text(ui.tinted(items[i][1], items[i][0], 28, 12, Ui.LIME), 25, Ui.white(.88f), ui.inter500);
            chips[i].setBackground(ui.chip(.07f, .1f));
            chips[i].setGravity(Gravity.CENTER_VERTICAL);
            chips[i].setPadding(ui.p(18), 0, ui.p(24), 0);
            chips[i].measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
            width[i % 3] = Math.max(width[i % 3], chips[i].getMeasuredWidth());
        }
        LinearLayout grid = new LinearLayout(activity);
        grid.setOrientation(LinearLayout.VERTICAL);
        for (int line = 0; line < 2; line++) {
            LinearLayout cells = row();
            for (int column = 0; column < 3; column++)
                cells.addView(chips[line * 3 + column], gap(new LinearLayout.LayoutParams(width[column], ui.p(56)), column, 14));
            LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(WRAP, WRAP);
            at.topMargin = line == 0 ? 0 : ui.p(14);
            grid.addView(cells, at);
        }
        center(parent, grid, 677.8f, -1);
    }

    private LinearLayout row() {
        LinearLayout view = new LinearLayout(activity);
        view.setOrientation(LinearLayout.HORIZONTAL);
        view.setClipChildren(false);
        view.setClipToPadding(false);
        return view;
    }

    private LinearLayout.LayoutParams gap(LinearLayout.LayoutParams params, int index, float space) {
        if (index > 0) params.leftMargin = ui.p(space);
        return params;
    }

    private void center(FrameLayout parent, View view, float y, float height) {
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(WRAP, height < 0 ? WRAP : ui.p(height), Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        params.topMargin = ui.p(y);
        parent.addView(view, params);
    }

    // ------------------------------------------------------------------ okna

    boolean sheetOpen() { return sheet != null; }

    /** Zamyka otwarte okno i oddaje fokus temu, kto go mial. Zwraca false, gdy nic nie bylo otwarte. */
    boolean dismiss() {
        if (sheet == null) return false;
        root.removeView(sheet);
        sheet = null;
        stage.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
        View back = sheetReturn;
        sheetReturn = null;
        if (back != null && back.isShown() && back.isEnabled()) back.requestFocus();
        else primary().requestFocus();
        return true;
    }

    void message(int kind, String title, String text, String primaryLabel, Runnable onPrimary, String secondaryLabel, Runnable onSecondary) {
        LinearLayout panel = openSheet(920);
        Ui.Disc disc = ui.new Disc();
        if (kind == ERROR) disc.set(ui.glass().base(Ui.tint(0xff7a59, .16f)).stroke(Ui.tint(0xff7a59, .46f)), "alert", 42, 0xffffa892);
        else if (kind == GOOD) disc.set(ui.glass().base(Ui.lime(.14f)).stroke(Ui.lime(.45f)), "refresh", 42, Ui.LIME);
        else disc.set(ui.chip(.12f, .18f), kind == WARN ? "alert" : "info", 42, Ui.WHITE);
        panel.addView(disc, new LinearLayout.LayoutParams(ui.p(84), ui.p(84)));
        stack(panel, sheetTitle(title), 28, 55);
        stack(panel, ui.text(text, 29, Ui.white(.78f), ui.inter400), 18, 42);
        Button first = sheetButton(panel, primaryLabel, kind == GOOD ? "download" : null, true, 40, onPrimary);
        if (secondaryLabel != null) sheetButton(panel, secondaryLabel, null, false, 14, onSecondary);
        first.requestFocus();
    }

    /** Lista plikow z folderu Download; marks: SUPPORTED, OTHER_VERSION albo 0. */
    void files(String title, String subtitle, String note, String[] names, String[] details, int[] marks, IntConsumer onPick) {
        LinearLayout panel = openSheet(1240);
        LinearLayout header = row();
        header.setGravity(Gravity.CENTER_VERTICAL);
        Ui.Disc disc = ui.new Disc();
        disc.set(ui.chip(.12f, .18f), "folder", 42, Ui.WHITE);
        header.addView(disc, new LinearLayout.LayoutParams(ui.p(84), ui.p(84)));
        LinearLayout titles = new LinearLayout(activity);
        titles.setOrientation(LinearLayout.VERTICAL);
        stack(titles, sheetTitle(title), 0, 55);
        stack(titles, ui.text(subtitle, 29, Ui.white(.78f), ui.inter400), 8, 42);
        LinearLayout.LayoutParams titlesAt = new LinearLayout.LayoutParams(0, WRAP, 1);
        titlesAt.leftMargin = ui.p(26);
        header.addView(titles, titlesAt);
        panel.addView(header, new LinearLayout.LayoutParams(MATCH, WRAP));

        LinearLayout list = new LinearLayout(activity);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setClipChildren(false);
        list.setClipToPadding(false);
        View first = null;
        for (int i = 0; i < names.length; i++) {
            final int index = i;
            View item = fileRow(names[i], details[i], marks[i]);
            item.setOnClickListener(v -> { dismiss(); onPick.accept(index); });
            LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(MATCH, ui.p(112));
            at.topMargin = ui.p(i == 0 ? 0 : 12);
            list.addView(item, at);
            if (first == null) first = item;
        }
        LinearLayout.LayoutParams listAt = new LinearLayout.LayoutParams(MATCH, WRAP);
        listAt.topMargin = ui.p(30);
        if (names.length > 4) {
            ScrollView scroll = new ScrollView(activity);
            scroll.setVerticalScrollBarEnabled(false);
            scroll.addView(list, new FrameLayout.LayoutParams(MATCH, WRAP));
            listAt.height = ui.p(4 * 124 - 12);
            panel.addView(scroll, listAt);
        } else panel.addView(list, listAt);
        TextView hint = ui.text(ui.tinted(note, "info", 28, 12, Ui.white(.62f)), 24, Ui.white(.62f), ui.inter400);
        stack(panel, hint, 28, 34.8f);
        if (first != null) first.requestFocus();
    }

    private LinearLayout openSheet(float width) {
        dismiss();
        sheetReturn = activity.getCurrentFocus();
        FrameLayout overlay = ui.frame();
        overlay.setClickable(true);
        // Tlo okna: gotowa tapeta pod przyciemnieniem. Wczesniej liczone bylo rozmycie calego ekranu (do 150 ms na boxie).
        Bitmap backdrop = wallpaper.bitmap(root.getWidth(), root.getHeight());
        overlay.setBackground(new LayerDrawable(new Drawable[]{new BitmapDrawable(activity.getResources(), backdrop), new ColorDrawable(Ui.tint(0x020604, .62f))}));
        stage.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        root.addView(overlay, new FrameLayout.LayoutParams(MATCH, MATCH));
        LinearLayout panel = new LinearLayout(activity) {
            @Override public boolean hasOverlappingRendering() { return false; }
        };
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setClipChildren(false);
        panel.setClipToPadding(false);
        panel.setBackground(ui.sheet());
        panel.setPadding(ui.p(56), ui.p(56), ui.p(56), ui.p(50));
        overlay.addView(panel, new FrameLayout.LayoutParams(ui.p(width), WRAP, Gravity.CENTER));
        panel.setAlpha(0);
        panel.setScaleX(.95f);
        panel.setScaleY(.95f);
        panel.animate().alpha(1).scaleX(1).scaleY(1).setDuration(360).setInterpolator(Ui.SPRING).start();
        sheet = overlay;
        return panel;
    }

    private TextView sheetTitle(String value) {
        TextView view = ui.text(value, 50, 0xffffffff, ui.tight700);
        view.setLetterSpacing(-.012f);
        return view;
    }

    /** Napis w kolumnie okna z wysokoscia wiersza jak w CSS (margines liczony od gory pola CSS). */
    private void stack(LinearLayout parent, TextView view, float marginTop, float lineHeight) {
        android.graphics.Paint.FontMetricsInt metrics = view.getPaint().getFontMetricsInt();
        float extra = lineHeight * ui.u - (metrics.descent - metrics.ascent);
        view.setLineSpacing(extra, 1f);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(MATCH, WRAP);
        params.topMargin = Math.round(marginTop * ui.u + extra / 2f);
        params.bottomMargin = Math.round(extra / 2f);
        parent.addView(view, params);
    }

    private Button sheetButton(LinearLayout panel, String label, String icon, boolean primaryStyle, float marginTop, Runnable action) {
        Button button = ui.pill(label, icon, null, primaryStyle, false);
        button.setOnFocusChangeListener((v, focused) -> Ui.lift(v, focused, 1.035f));
        button.setOnClickListener(v -> { dismiss(); if (action != null) action.run(); });
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(MATCH, ui.p(84));
        params.topMargin = ui.p(marginTop);
        panel.addView(button, params);
        return button;
    }

    private View fileRow(String name, String detail, int mark) {
        FrameLayout item = ui.frame();
        item.setId(View.generateViewId());
        item.setFocusable(true);
        item.setFocusableInTouchMode(true);
        item.setClickable(true);
        item.setContentDescription(name + ", " + detail);
        item.setBackground(new Ui.PillBackground(ui.glass().radius(36).base(Ui.white(.07f)).stroke(Ui.white(.1f)), ui.focus().radius(36)));
        Ui.Disc tile = ui.new Disc();
        ui.place(item, tile, 24, 24, 64, 64);
        TextView title = ui.text(name, 29, Ui.WHITE, ui.inter600);
        title.setMaxLines(1);
        title.setEllipsize(TextUtils.TruncateAt.END);
        ui.placeText(item, title, 112, 19.2f, 760, 39.15f);
        TextView line = ui.text(detail, 24, Ui.white(.64f), ui.inter400);
        ui.placeText(item, line, 112, 60.4f, 760, 32.4f);
        TextView chip = null;
        if (mark != 0) {
            boolean ok = mark == SUPPORTED;
            chip = ui.text(ok ? ui.label("Supported", "check", null, 24, 8) : "Other version", 24, 0, ui.inter600);
            chip.setGravity(Gravity.CENTER_VERTICAL);
            chip.setPadding(ui.p(20), 0, ui.p(20), 0);
            FrameLayout.LayoutParams at = new FrameLayout.LayoutParams(WRAP, ui.p(46), Gravity.END | Gravity.CENTER_VERTICAL);
            at.rightMargin = ui.p(28);
            item.addView(chip, at);
        }
        final TextView badge = chip;
        final boolean supported = mark == SUPPORTED;
        Runnable paint = () -> {
            boolean focused = item.isFocused();
            tile.set(ui.glass().radius(20).base(focused ? Ui.black(.1f) : Ui.white(.1f)), "package", 34, focused ? Ui.INK : Ui.WHITE);
            title.setTextColor(focused ? Ui.INK : Ui.WHITE);
            line.setTextColor(focused ? Ui.tint(Ui.INK, .7f) : Ui.white(.64f));
            if (badge == null) return;
            badge.setTextColor(focused ? Ui.INK : supported ? 0xff9bff70 : Ui.white(.86f));
            badge.setBackground(focused ? ui.glass().base(Ui.black(.1f)).stroke(Ui.black(.2f))
                : supported ? ui.glass().base(Ui.lime(.13f)).stroke(Ui.lime(.42f)) : ui.chip(.09f, .14f));
        };
        paint.run();
        item.setOnFocusChangeListener((v, focused) -> { Ui.lift(v, focused, 1.025f); paint.run(); });
        return item;
    }
}
