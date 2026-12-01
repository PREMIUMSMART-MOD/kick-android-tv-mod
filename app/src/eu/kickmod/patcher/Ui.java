package eu.kickmod.patcher;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ReplacementSpan;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.Interpolator;
import android.view.animation.LinearInterpolator;
import android.view.animation.PathInterpolator;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.TextView;

/**
 * Klocki interfejsu TV: jednostka ekranu, fonty, szklo, przyciski, pierscien postepu.
 * Wszystkie wymiary podaje sie w pikselach projektu 1920x1080 (kanwa "Patcher TV: nowy wyglad"),
 * a p() przelicza je na piksele urzadzenia. Szklo nie rozmywa obrazu na zywo, wiec dziala tez na Androidzie 8-10.
 */
final class Ui {
    static final int LIME = 0xff53fc18, INK = 0xff052106, WHITE = 0xfff4f7f5;
    static final Interpolator SPRING = new PathInterpolator(.3f, 1.35f, .5f, 1f);
    static final Interpolator GLIDE = new PathInterpolator(.34f, 1.46f, .5f, 1f);
    static final Interpolator EASE = new PathInterpolator(.2f, .9f, .3f, 1f);
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    final Activity activity;
    final float u;
    final Typeface tight700, tight800, inter400, inter500, inter600, inter650, inter700;

    @SuppressWarnings("deprecation")
    Ui(Activity activity) {
        this.activity = activity;
        DisplayMetrics metrics = new DisplayMetrics();
        activity.getWindowManager().getDefaultDisplay().getRealMetrics(metrics);
        int width = Math.max(metrics.widthPixels, metrics.heightPixels), height = Math.min(metrics.widthPixels, metrics.heightPixels);
        u = Math.min(width / 1920f, height / 1080f);
        tight700 = font("InterTight", 700);
        tight800 = font("InterTight", 800);
        inter400 = font("Inter", 400);
        inter500 = font("Inter", 500);
        inter600 = font("Inter", 600);
        inter650 = font("Inter", 650);
        inter700 = font("Inter", 700);
    }

    int p(float value) { return Math.round(value * u); }
    static int tint(int rgb, float alpha) { return (Math.round(alpha * 255) << 24) | (rgb & 0xffffff); }
    static int white(float alpha) { return tint(0xffffff, alpha); }
    static int lime(float alpha) { return tint(LIME, alpha); }
    static int black(float alpha) { return tint(0, alpha); }

    private Typeface font(String name, int weight) {
        return new Typeface.Builder(activity.getAssets(), "fonts/" + name + ".ttf").setFontVariationSettings("'wght' " + weight).build();
    }

    Drawable icon(String name) {
        int id = activity.getResources().getIdentifier("ic_" + name, "drawable", activity.getPackageName());
        return activity.getDrawable(id).mutate();
    }

    Drawable drawable(String name) {
        return activity.getDrawable(activity.getResources().getIdentifier(name, "drawable", activity.getPackageName()));
    }

    FrameLayout frame() {
        FrameLayout view = new FrameLayout(activity);
        view.setClipChildren(false);
        view.setClipToPadding(false);
        return view;
    }

    TextView text(CharSequence value, float size, int color, Typeface face) {
        TextView view = new TextView(activity);
        view.setText(value);
        view.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * u);
        view.setTextColor(color);
        view.setTypeface(face);
        view.setIncludeFontPadding(false);
        return view;
    }

    void place(ViewGroup parent, View view, float x, float y, float w, float h) {
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(w < 0 ? WRAP : p(w), h < 0 ? WRAP : p(h));
        params.leftMargin = p(x);
        params.topMargin = p(y);
        parent.addView(view, params);
    }

    /** Kladzie napis jak pole tekstu CSS: y to gora pola, lineHeight to wysokosc wiersza. Szerokosc ujemna = wg tresci. */
    void placeText(ViewGroup parent, TextView view, float x, float y, float w, float lineHeight) {
        Paint.FontMetricsInt metrics = view.getPaint().getFontMetricsInt();
        float extra = lineHeight * u - (metrics.descent - metrics.ascent);
        view.setLineSpacing(extra, 1f);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(w < 0 ? WRAP : p(w), WRAP);
        params.leftMargin = p(x);
        params.topMargin = Math.round(y * u + extra / 2f);
        parent.addView(view, params);
    }

    /** Napis z ikona przed albo po; ikona bierze kolor napisu, wiec zmienia sie razem z fokusem. */
    CharSequence label(String text, String before, String after, float iconSize, float gap) {
        SpannableStringBuilder builder = new SpannableStringBuilder();
        if (before != null) {
            builder.append("#");
            builder.setSpan(new IconSpan(icon(before), p(iconSize), 0, p(gap), 0), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        builder.append(text);
        if (after != null) {
            int at = builder.length();
            builder.append("#");
            builder.setSpan(new IconSpan(icon(after), p(iconSize), p(gap), 0, 0), at, at + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return builder;
    }

    CharSequence tinted(String text, String before, float iconSize, float gap, int iconColor) {
        SpannableStringBuilder builder = new SpannableStringBuilder("#" + text);
        builder.setSpan(new IconSpan(icon(before), p(iconSize), 0, p(gap), iconColor), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return builder;
    }

    // ------------------------------------------------------------------ szklo

    Glass glass() { return new Glass(u); }

    Glass panel(float radius) {
        return glass().radius(radius).base(tint(0x050d0a, .38f)).fill(white(.115f), white(.035f), .48f, white(.06f))
            .stroke(white(.12f)).highlight(white(.28f)).shadow(black(.8f), 90, -40, 50);
    }

    Glass buttonRest() {
        return glass().fill(white(.16f), white(.07f)).stroke(white(.16f)).highlight(white(.3f)).shadow(black(.7f), 30, -16, 16);
    }

    Glass buttonPrimary() {
        return glass().fill(lime(.4f), lime(.16f)).stroke(lime(.62f)).highlight(white(.4f)).glow(lime(.7f), 44, -12).shadow(black(.7f), 30, -16, 16);
    }

    Glass focus() {
        return glass().fill(0xffa6ff7e, LIME, .52f, 0xff3ad80a).stroke(tint(0xb0ff8c, .9f)).highlight(white(.6f), 2)
            .glow(lime(.8f), 80, -8).shadow(black(.85f), 60, -18, 30);
    }

    Glass lens() {
        return glass().fill(lime(.36f), lime(.13f), .62f, white(.08f)).stroke(lime(.58f)).highlight(white(.38f)).glow(lime(.8f), 36, -8);
    }

    Glass chip(float fill, float stroke) { return glass().base(white(fill)).stroke(white(stroke)); }

    Glass sheet() {
        return glass().radius(60).base(tint(0x101b15, .86f)).fill(white(.17f), white(.06f), .5f, white(.09f))
            .stroke(white(.17f)).highlight(white(.36f)).shadow(black(.9f), 120, -30, 60);
    }

    /** Przycisk-pigulka: szklo w spoczynku, pelna limonka pod pilotem. */
    Button pill(String text, String before, String after, boolean primary, boolean small) {
        Button view = new Button(activity);
        view.setId(View.generateViewId());
        view.setText(label(text, before, after, small ? 28 : 32, small ? 14 : 16));
        view.setContentDescription(text);
        view.setTextSize(TypedValue.COMPLEX_UNIT_PX, (small ? 27 : 30) * u);
        view.setTypeface(inter600);
        view.setAllCaps(false);
        view.setIncludeFontPadding(false);
        view.setLetterSpacing(-.005f);
        view.setGravity(Gravity.CENTER);
        view.setMaxLines(1);
        view.setPadding(p(small ? 32 : 44), 0, p(small ? 32 : 44), 0);
        view.setMinWidth(0);
        view.setMinimumWidth(0);
        view.setMinHeight(0);
        view.setMinimumHeight(0);
        view.setStateListAnimator(null);
        view.setOutlineProvider(null);
        view.setBackground(new PillBackground(primary ? buttonPrimary() : buttonRest(), focus()));
        view.setTextColor(new ColorStateList(new int[][]{{android.R.attr.state_focused}, {}}, new int[]{INK, primary ? 0xffedffe6 : 0xffffffff}));
        view.setFocusable(true);
        view.setFocusableInTouchMode(true);
        view.setOnFocusChangeListener((v, focused) -> lift(v, focused, 1.07f));
        return view;
    }

    static void lift(View view, boolean focused, float scale) {
        view.animate().scaleX(focused ? scale : 1).scaleY(focused ? scale : 1).setInterpolator(SPRING).setDuration(240).start();
    }

    /** Przycisk wylaczony przygasa, bo sam kolor napisu nie wystarcza na szkle. */
    static void enable(View view, boolean enabled) {
        view.setEnabled(enabled);
        view.setAlpha(enabled ? 1f : .4f);
    }

    // ------------------------------------------------------------------ klasy rysujace

    /** Ikona w wierszu napisu: wysrodkowana w pionie, w kolorze napisu albo w kolorze stalym. */
    static final class IconSpan extends ReplacementSpan {
        private final Drawable icon;
        private final int size, before, after, color;

        IconSpan(Drawable icon, int size, int before, int after, int color) {
            this.icon = icon; this.size = size; this.before = before; this.after = after; this.color = color;
            icon.setBounds(0, 0, size, size);
        }

        @Override public int getSize(Paint paint, CharSequence text, int start, int end, Paint.FontMetricsInt metrics) {
            return before + size + after;
        }

        @Override public void draw(Canvas canvas, CharSequence text, int start, int end, float x, int top, int y, int bottom, Paint paint) {
            Paint.FontMetrics metrics = paint.getFontMetrics();
            icon.setTint(color != 0 ? color : paint.getColor());
            canvas.save();
            canvas.translate(x + before, y + (metrics.ascent + metrics.descent) / 2f - size / 2f);
            icon.draw(canvas);
            canvas.restore();
        }
    }

    /** Kropka "jest aktualizacja" na koncu napisu. */
    static final class DotSpan extends ReplacementSpan {
        private final int size, before;
        private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);

        DotSpan(int size, int before) { this.size = size; this.before = before; }

        @Override public int getSize(Paint paint, CharSequence text, int start, int end, Paint.FontMetricsInt metrics) { return before + size; }

        @Override public void draw(Canvas canvas, CharSequence text, int start, int end, float x, int top, int y, int bottom, Paint paint) {
            Paint.FontMetrics metrics = paint.getFontMetrics();
            boolean onLime = paint.getColor() == INK;
            dot.setColor(onLime ? INK : LIME);
            if (onLime) dot.clearShadowLayer(); else dot.setShadowLayer(size * .6f, 0, 0, lime(.9f));
            canvas.drawCircle(x + before + size / 2f, y + (metrics.ascent + metrics.descent) / 2f, size / 2f, dot);
        }
    }

    /** Zaokraglona tafla: podklad, pionowy gradient, obrys, jasna gorna krawedz, poswiata i cien poza ksztaltem. */
    static final class Glass extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final RectF box = new RectF(), inner = new RectF();
        private final float u;
        private float radius = 9999, strokeWidth = 1.5f, highlightWidth = 1.5f, glowBlur, glowSpread, shadowBlur, shadowSpread, shadowDy;
        private int base, stroke, highlight, glow, shadow;
        private int[] fill;
        private float[] stops;

        Glass(float u) { this.u = u; }
        Glass radius(float value) { radius = value; return this; }
        Glass base(int color) { base = color; return this; }
        Glass fill(int top, int bottom) { fill = new int[]{top, bottom}; stops = null; return this; }
        Glass fill(int top, int middle, float at, int bottom) { fill = new int[]{top, middle, bottom}; stops = new float[]{0, at, 1}; return this; }
        Glass stroke(int color) { stroke = color; return this; }
        Glass stroke(int color, float width) { stroke = color; strokeWidth = width; return this; }
        Glass highlight(int color) { highlight = color; return this; }
        Glass highlight(int color, float width) { highlight = color; highlightWidth = width; return this; }
        Glass glow(int color, float blur, float spread) { glow = color; glowBlur = blur; glowSpread = spread; return this; }
        Glass shadow(int color, float blur, float spread, float dy) { shadow = color; shadowBlur = blur; shadowSpread = spread; shadowDy = dy; return this; }

        @Override public void draw(Canvas canvas) {
            box.set(getBounds());
            if (box.isEmpty()) return;
            float r = Math.min(radius * u, Math.min(box.width(), box.height()) / 2f);
            path.rewind();
            path.addRoundRect(box, r, r, Path.Direction.CW);
            if (shadow != 0 || glow != 0) {
                int saved = canvas.save();
                canvas.clipOutPath(path);
                if (shadow != 0) halo(canvas, shadow, shadowBlur, shadowSpread, shadowDy, r);
                if (glow != 0) halo(canvas, glow, glowBlur, glowSpread, 0, r);
                canvas.restoreToCount(saved);
            }
            paint.setStyle(Paint.Style.FILL);
            if (base != 0) {
                paint.setColor(base);
                canvas.drawPath(path, paint);
            }
            if (fill != null) {
                paint.setColor(0xffffffff);
                paint.setShader(new LinearGradient(0, box.top, 0, box.bottom, fill, stops, Shader.TileMode.CLAMP));
                canvas.drawPath(path, paint);
                paint.setShader(null);
            }
            paint.setStyle(Paint.Style.STROKE);
            if (stroke != 0) {
                float w = Math.max(1f, strokeWidth * u);
                inner.set(box);
                inner.inset(w / 2f, w / 2f);
                paint.setStrokeWidth(w);
                paint.setColor(stroke);
                canvas.drawRoundRect(inner, Math.max(0, r - w / 2f), Math.max(0, r - w / 2f), paint);
            }
            if (highlight != 0) {
                float w = Math.max(1f, highlightWidth * u);
                inner.set(box);
                inner.inset(w / 2f, w / 2f);
                paint.setStrokeWidth(w);
                paint.setColor(0xffffffff);
                paint.setShader(new LinearGradient(0, box.top, 0, box.top + Math.max(r * .7f, 10 * u), highlight, highlight & 0xffffff, Shader.TileMode.CLAMP));
                canvas.drawRoundRect(inner, Math.max(0, r - w / 2f), Math.max(0, r - w / 2f), paint);
                paint.setShader(null);
            }
            paint.setStyle(Paint.Style.FILL);
        }

        /** Odpowiednik CSS box-shadow: rozmyty ksztalt rysowany tylko poza tafla (wnetrze jest wyciete). */
        private void halo(Canvas canvas, int color, float blur, float spread, float dy, float r) {
            inner.set(box);
            inner.inset(Math.max(1f, -spread * u), Math.max(1f, -spread * u));
            if (inner.isEmpty()) return;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xff000000 | (color & 0xffffff));
            paint.setShadowLayer(Math.max(1f, blur * u * .5f), 0, dy * u, color);
            float corner = Math.min(Math.max(0, r + spread * u), Math.min(inner.width(), inner.height()) / 2f);
            canvas.drawRoundRect(inner, corner, corner, paint);
            paint.clearShadowLayer();
        }

        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter filter) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /** Tlo przycisku: jedna tafla w spoczynku, druga pod pilotem. */
    static final class PillBackground extends Drawable {
        private final Glass rest, focused;

        PillBackground(Glass rest, Glass focused) { this.rest = rest; this.focused = focused; }

        @Override public boolean isStateful() { return true; }
        @Override protected boolean onStateChange(int[] state) { invalidateSelf(); return true; }

        @Override public void draw(Canvas canvas) {
            boolean focus = false;
            for (int value : getState()) if (value == android.R.attr.state_focused) focus = true;
            Glass glass = focus ? focused : rest;
            if (glass == null) return;
            glass.setBounds(getBounds());
            glass.draw(canvas);
        }

        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter filter) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /** Tapeta: ciemne tlo z limonkowa i morska poswiata. Rysowana raz, w polowie rozdzielczosci, potem tylko kopiowana. */
    final class Wallpaper extends Drawable {
        private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
        private Bitmap cache;

        @Override protected void onBoundsChange(Rect bounds) { cache = null; }

        @Override public void draw(Canvas canvas) {
            Rect bounds = getBounds();
            if (bounds.isEmpty()) return;
            if (cache == null) cache = render(bounds.width(), bounds.height());
            canvas.drawBitmap(cache, null, bounds, paint);
        }

        private Bitmap render(int width, int height) {
            float k = Math.min(1f, 960f / width);
            Bitmap bitmap = Bitmap.createBitmap(Math.max(1, Math.round(width * k)), Math.max(1, Math.round(height * k)), Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bitmap);
            canvas.scale(bitmap.getWidth() / 1920f, bitmap.getHeight() / 1080f);
            Paint q = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
            double angle = Math.toRadians(160);
            float dx = (float) Math.sin(angle), dy = (float) -Math.cos(angle), half = (Math.abs(1920 * dx) + Math.abs(1080 * dy)) / 2f;
            q.setShader(new LinearGradient(960 - dx * half, 540 - dy * half, 960 + dx * half, 540 + dy * half,
                new int[]{0xff07150e, 0xff04080a, 0xff03060c}, new float[]{0, .52f, 1}, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, 1920, 1080, q);
            blob(canvas, q, 1766, -130, 1150, 800, 0, tint(0x53fc18, .32f), .66f);
            blob(canvas, q, 38, 1188, 1250, 950, 0, tint(0x009e8c, .52f), .64f);
            blob(canvas, q, 2035, 1145, 1000, 900, 0, tint(0x124e96, .5f), .62f);
            blob(canvas, q, 1570, -5, 550, 165, -17, tint(0xaaff78, .34f), 1);
            blob(canvas, q, 280, 830, 600, 180, -17, tint(0x00d6ba, .26f), 1);
            blob(canvas, q, 1210, 585, 650, 165, -17, tint(0x1ebe6e, .13f), 1);
            blob(canvas, q, 1680, 970, 500, 150, -17, tint(0x2878dc, .2f), 1);
            canvas.save();
            canvas.translate(960, 454);
            canvas.scale(2496, 1080);
            q.setShader(new RadialGradient(0, 0, 1, new int[]{0, 0, 0x80000000}, new float[]{0, .42f, 1}, Shader.TileMode.CLAMP));
            canvas.drawPaint(q);
            canvas.restore();
            return bitmap;
        }

        private void blob(Canvas canvas, Paint q, float cx, float cy, float rx, float ry, float degrees, int color, float end) {
            canvas.save();
            canvas.translate(cx, cy);
            canvas.rotate(degrees);
            canvas.scale(rx, ry);
            q.setShader(new RadialGradient(0, 0, 1, new int[]{color, color & 0xffffff, color & 0xffffff}, new float[]{0, end, 1}, Shader.TileMode.CLAMP));
            canvas.drawPaint(q);
            canvas.restore();
        }

        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter filter) {}
        @Override public int getOpacity() { return PixelFormat.OPAQUE; }
    }

    /** Kolo z ikona: znaczek kroku na pasku, godlo "gotowe", ikona okna. */
    final class Disc extends View {
        private Glass back;
        private Drawable icon;
        private int iconSize, color;

        Disc() { super(activity); }

        void set(Glass back, String iconName, float iconSize, int color) {
            this.back = back;
            this.icon = iconName == null ? null : icon(iconName);
            this.iconSize = p(iconSize);
            this.color = color;
            invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            if (back != null) {
                back.setBounds(0, 0, getWidth(), getHeight());
                back.draw(canvas);
            }
            if (icon == null) return;
            int left = (getWidth() - iconSize) / 2, top = (getHeight() - iconSize) / 2;
            icon.setBounds(left, top, left + iconSize, top + iconSize);
            icon.setTint(color);
            icon.draw(canvas);
        }
    }

    /** Segment paska krokow: numer albo ptaszek i nazwa. Soczewke pod biezacym krokiem rysuje osobny widok. */
    final class Step extends View {
        private final String number, label;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Glass focusGlass = focus();
        private final Glass badgeRest = chip(.12f, .16f), badgeDone = glass().base(lime(.15f)).stroke(lime(.5f)),
            badgeFocus = glass().base(black(.12f)).stroke(black(.2f));
        private final Drawable check = icon("check");
        private boolean current, done;

        Step(int number, String label) {
            super(activity);
            this.number = String.valueOf(number);
            this.label = label;
            setId(View.generateViewId());
            setFocusable(true);
            setFocusableInTouchMode(true);
            setClickable(true);
            setContentDescription("Step " + number + ", " + label);
        }

        void state(boolean current, boolean done) {
            this.current = current;
            this.done = done;
            invalidate();
        }

        @Override protected void onFocusChanged(boolean gained, int direction, Rect previous) {
            super.onFocusChanged(gained, direction, previous);
            lift(this, gained, 1.07f);
            invalidate();
        }

        @Override public CharSequence getAccessibilityClassName() { return Button.class.getName(); }

        @Override protected void onDraw(Canvas canvas) {
            boolean focused = isFocused();
            if (focused) {
                focusGlass.setBounds(0, 0, getWidth(), getHeight());
                focusGlass.draw(canvas);
            }
            int color = focused ? INK : current ? 0xffffffff : white(.64f);
            paint.setTypeface(inter600);
            paint.setTextSize(28 * u);
            float badge = 40 * u, gap = 16 * u, x = (getWidth() - badge - gap - paint.measureText(label)) / 2f, middle = getHeight() / 2f;
            Glass back = focused ? badgeFocus : done ? badgeDone : badgeRest;
            back.setBounds(Math.round(x), Math.round(middle - badge / 2f), Math.round(x + badge), Math.round(middle + badge / 2f));
            back.draw(canvas);
            if (done) {
                int size = p(24), left = Math.round(x + (badge - size) / 2f), top = Math.round(middle - size / 2f);
                check.setBounds(left, top, left + size, top + size);
                check.setTint(focused ? INK : LIME);
                check.draw(canvas);
            } else {
                paint.setTypeface(inter700);
                paint.setTextSize(23 * u);
                paint.setColor(color);
                paint.setTextAlign(Paint.Align.CENTER);
                canvas.drawText(number, x + badge / 2f, middle - (paint.ascent() + paint.descent()) / 2f, paint);
                paint.setTextAlign(Paint.Align.LEFT);
            }
            paint.setTypeface(inter600);
            paint.setTextSize(28 * u);
            paint.setColor(color);
            canvas.drawText(label, x + badge + gap, middle - (paint.ascent() + paint.descent()) / 2f, paint);
        }
    }

    /** Pierscien postepu z procentem w srodku; w trybie bez procentu kreci sie luk. */
    final class Ring extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF arc = new RectF();
        private float shown, angle;
        private int target;
        private boolean spinning;
        private ValueAnimator animator;

        Ring() { super(activity); }

        void progress(int percent) {
            spinning = false;
            if (percent == target && animator != null) return;
            target = percent;
            if (animator != null) animator.cancel();
            animator = ValueAnimator.ofFloat(shown, percent);
            animator.setDuration(percent < shown ? 0 : 160);
            animator.setInterpolator(new LinearInterpolator());
            animator.addUpdateListener(a -> { shown = (float) a.getAnimatedValue(); invalidate(); });
            animator.start();
        }

        void reset(boolean indeterminate) {
            if (animator != null) animator.cancel();
            animator = null;
            shown = 0;
            target = 0;
            spinning = indeterminate;
            invalidate();
        }

        void spin(float degrees) {
            if (!spinning) return;
            angle = degrees;
            invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            float size = Math.min(getWidth(), getHeight()), stroke = size * 18 / 360f, radius = size * 156 / 360f, cx = getWidth() / 2f, cy = getHeight() / 2f;
            arc.set(cx - radius, cy - radius, cx + radius, cy + radius);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(stroke);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setColor(white(.11f));
            canvas.drawOval(arc, paint);
            paint.setColor(LIME);
            paint.setShadowLayer(19 * u, 0, 0, lime(.5f));
            if (spinning) canvas.drawArc(arc, angle - 90, 96, false, paint);
            else if (shown > 0) canvas.drawArc(arc, -90, 360 * Math.min(100, shown) / 100f, false, paint);
            paint.clearShadowLayer();
            paint.setStyle(Paint.Style.FILL);
            if (spinning) return;
            String value = String.valueOf(Math.round(shown));
            paint.setTypeface(tight700);
            paint.setTextSize(124 * u);
            paint.setLetterSpacing(-.04f);
            float numberWidth = paint.measureText(value), baseline = cy - (paint.ascent() + paint.descent()) / 2f;
            paint.setTypeface(inter600);
            paint.setTextSize(44 * u);
            paint.setLetterSpacing(0);
            float percentWidth = paint.measureText("%"), x = cx - (numberWidth + 4 * u + percentWidth) / 2f;
            paint.setColor(white(.6f));
            canvas.drawText("%", x + numberWidth + 4 * u, baseline - 10 * u, paint);
            paint.setTypeface(tight700);
            paint.setTextSize(124 * u);
            paint.setLetterSpacing(-.04f);
            paint.setColor(0xffffffff);
            canvas.drawText(value, x, baseline, paint);
            paint.setLetterSpacing(0);
        }
    }

    /** Znaczek fazy: puste kolko (czeka), krecacy sie luk (trwa), ptaszek (zrobione). */
    final class PhaseIcon extends Drawable {
        static final int WAITING = 0, ACTIVE = 1, DONE = 2;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF arc = new RectF();
        private final Drawable check = icon("check");
        private int state;
        private float angle;

        void state(int value) { state = value; invalidateSelf(); }
        void spin(float degrees) { if (state == ACTIVE) { angle = degrees; invalidateSelf(); } }

        @Override public void draw(Canvas canvas) {
            Rect bounds = getBounds();
            float size = bounds.width(), radius = size * 8 / 24f;
            if (state == DONE) {
                check.setBounds(bounds);
                check.setTint(LIME);
                check.draw(canvas);
                return;
            }
            arc.set(bounds.exactCenterX() - radius, bounds.exactCenterY() - radius, bounds.exactCenterX() + radius, bounds.exactCenterY() + radius);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(size * 2 / 24f);
            paint.setStrokeCap(Paint.Cap.ROUND);
            if (state == ACTIVE) {
                paint.setColor(LIME);
                canvas.drawArc(arc, angle - 90, 90, false, paint);
            } else {
                paint.setColor(white(.5f));
                canvas.drawOval(arc, paint);
            }
        }

        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter filter) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /** Kafel dolnego paska "oryginal, patch, twoj mod". */
    final class Tile extends FrameLayout {
        private final Disc disc = new Disc();
        private final String iconName;
        final TextView title, detail;

        Tile(String iconName, String titleText, String detailText) {
            super(activity);
            this.iconName = iconName;
            setClipChildren(false);
            place(this, disc, 34, 44, 76, 76);
            title = text(titleText, 30, 0xffffffff, inter650);
            placeText(this, title, 134, 46.4f, 380, 36);
            detail = text(detailText, 24, white(.68f), inter400);
            detail.setMaxLines(1);
            detail.setEllipsize(TextUtils.TruncateAt.END);
            placeText(this, detail, 134, 86.4f, 380, 31.2f);
            state(false, false);
        }

        /** Biezacy kafel swieci obrysem, zrobiony dostaje limonkowy ptaszek (jedno nie wyklucza drugiego). */
        void state(boolean current, boolean done) {
            Glass back = panel(46);
            if (current) back.stroke(lime(.55f)).highlight(white(.4f)).glow(lime(.6f), 60, -18);
            setBackground(back);
            setAlpha(current ? 1f : done ? .86f : .6f);
            if (done) disc.set(glass().base(lime(.15f)).stroke(lime(.5f)), "check", 36, LIME);
            else disc.set(chip(.1f, .16f), iconName, 36, 0xffffffff);
        }
    }

    /** Rozmyta, przyciemniona kopia ekranu pod okno: jednorazowa, w 1/8 rozdzielczosci. */
    static Bitmap backdrop(View source) {
        int width = Math.max(1, source.getWidth() / 8), height = Math.max(1, source.getHeight() / 8);
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.scale(width / (float) Math.max(1, source.getWidth()), height / (float) Math.max(1, source.getHeight()));
        source.draw(canvas);
        int[] pixels = new int[width * height], buffer = new int[width * height];
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height);
        for (int pass = 0; pass < 3; pass++) {
            box(pixels, buffer, width, height, 3, true);
            box(buffer, pixels, width, height, 3, false);
        }
        bitmap.setPixels(pixels, 0, width, 0, 0, width, height);
        return bitmap;
    }

    private static void box(int[] from, int[] to, int width, int height, int radius, boolean horizontal) {
        int lines = horizontal ? height : width, length = horizontal ? width : height, step = horizontal ? 1 : width;
        for (int line = 0; line < lines; line++) {
            int start = horizontal ? line * width : line;
            for (int i = 0; i < length; i++) {
                int r = 0, g = 0, b = 0, count = 0;
                for (int k = Math.max(0, i - radius); k <= Math.min(length - 1, i + radius); k++) {
                    int color = from[start + k * step];
                    r += (color >> 16) & 255;
                    g += (color >> 8) & 255;
                    b += color & 255;
                    count++;
                }
                to[start + i * step] = 0xff000000 | ((r / count) << 16) | ((g / count) << 8) | (b / count);
            }
        }
    }
}
