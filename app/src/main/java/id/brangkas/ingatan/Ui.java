package id.brangkas.ingatan;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.TextView;

final class Ui {
    final boolean dark;
    final Context context;
    final int ink, muted, purple, stroke, soft, danger, success, warn;

    Ui(Context context, boolean dark) {
        this.context = context;
        this.dark = dark;
        ink = Color.parseColor(dark ? "#F8F5FF" : "#191322");
        muted = Color.parseColor(dark ? "#B6A9CB" : "#756B84");
        purple = Color.parseColor(dark ? "#B57CFF" : "#7C3AED");
        stroke = Color.parseColor(dark ? "#55FFFFFF" : "#99FFFFFF");
        soft = Color.parseColor(dark ? "#2A2038" : "#EDE4FA");
        danger = Color.parseColor(dark ? "#FF8FA3" : "#D6294D");
        success = Color.parseColor(dark ? "#7CE7C1" : "#07835E");
        warn = Color.parseColor(dark ? "#FFD27D" : "#A66200");
    }

    Drawable background() {
        GradientDrawable base = gradient(new int[]{dark ? Color.parseColor("#07050B") : Color.parseColor("#FBFAFF"),
                dark ? Color.parseColor("#170B29") : Color.parseColor("#F1E8FF"),
                dark ? Color.parseColor("#050407") : Color.WHITE}, 0, 0);
        return new LayerDrawable(new Drawable[]{base, new GlowDrawable()});
    }

    private final class GlowDrawable extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        @Override public void draw(Canvas canvas) {
            float radius = Math.min(getBounds().width(), getBounds().height()) * 0.52f;
            glow(canvas, getBounds().width() * 0.18f, getBounds().height() * 0.14f, radius,
                    Color.argb(dark ? 74 : 44, 151, 71, 255));
            glow(canvas, getBounds().width() * 0.92f, getBounds().height() * 0.58f, radius * 0.8f,
                    Color.argb(dark ? 38 : 26, 104, 39, 226));
        }

        private void glow(Canvas canvas, float x, float y, float radius, int color) {
            paint.setShader(new RadialGradient(x, y, radius, color, Color.TRANSPARENT, Shader.TileMode.CLAMP));
            canvas.drawCircle(x, y, radius, paint);
        }

        @Override public void setAlpha(int alpha) { }
        @Override public void setColorFilter(android.graphics.ColorFilter colorFilter) { }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    GradientDrawable heroGlass() {
        int[] colors = new int[]{Color.parseColor("#A970FF"), Color.parseColor("#6D28D9")};
        GradientDrawable g = gradient(colors, dp(26), Color.parseColor("#D9B8FF"));
        g.setStroke(dp(1), Color.parseColor("#E3CCFF"));
        return g;
    }

    GradientDrawable solid(boolean primary) {
        int[] colors = primary
                ? new int[]{Color.parseColor("#8B5CF6"), Color.parseColor("#6D28D9")}
                : dark ? new int[]{Color.parseColor("#251A33"), Color.parseColor("#180F22")}
                : new int[]{Color.WHITE, Color.parseColor("#F5EFFA")};
        int edge = primary ? Color.parseColor("#D9B8FF")
                : dark ? Color.parseColor("#453256") : Color.parseColor("#DCCBEE");
        return gradient(colors, dp(20), edge);
    }

    GradientDrawable primaryBadge() {
        GradientDrawable g = gradient(new int[]{Color.parseColor("#8B5CF6"), Color.parseColor("#6D28D9")}, dp(14),
                Color.parseColor("#D9B8FF"));
        return g;
    }

    Button button(Context context, String label, View.OnClickListener listener) {
        Button b = new Button(context);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(13);
        b.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        b.setTextColor(ink);
        b.setBackground(solid(false));
        b.setStateListAnimator(null);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(dp(12), dp(8), dp(12), dp(8));
        b.setMinHeight(dp(44));
        b.setOnClickListener(listener);
        return b;
    }

    Button primaryButton(Context context, String label, View.OnClickListener listener) {
        Button b = button(context, label, listener);
        b.setBackground(solid(true));
        b.setTextColor(Color.WHITE);
        return b;
    }

    TextView text(Context context, String value, int size, int color, boolean bold) {
        TextView t = new TextView(context);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setTypeface(Typeface.DEFAULT, bold ? Typeface.BOLD : Typeface.NORMAL);
        return t;
    }

    void input(android.widget.EditText input) {
        input.setBackground(solid(false));
        input.setTextColor(ink);
        input.setHintTextColor(muted);
        input.setPadding(dp(16), dp(12), dp(16), dp(12));
        input.setMinHeight(dp(50));
    }

    void spinner(android.widget.Spinner spinner) {
        spinner.setBackground(solid(false));
        spinner.setPopupBackgroundDrawable(solid(false));
        spinner.setPadding(dp(12), dp(6), dp(12), dp(6));
    }

    Builder dialog() { return new Builder(context); }

    final class Builder extends AlertDialog.Builder {
        Builder(Context c) { super(c); }

        @Override public AlertDialog create() {
            AlertDialog d = super.create();
            Window w = d.getWindow();
            if (w != null) {
                w.setBackgroundDrawable(solid(false));
                w.setDimAmount(0.62f);
            }
            return d;
        }
    }

    private GradientDrawable gradient(int[] colors, int radius, int strokeColor) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, colors);
        g.setCornerRadius(radius);
        g.setStroke(Math.max(1, radius == 0 ? 1 : dp(1)), strokeColor);
        return g;
    }

    int dp(int value) { return Math.round(value * context.getResources().getDisplayMetrics().density); }
}
