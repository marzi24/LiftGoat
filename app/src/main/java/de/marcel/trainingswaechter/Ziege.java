package de.marcel.trainingswaechter;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Toast;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Das Maskottchen von LiftGoat: eine Ziege, die mit dir trainiert.
 *
 * Sie steht oben im Reiter „Training“, neben dem Pausen-Timer, in der Zusammenfassung nach dem
 * Training und in den Benachrichtigungen. Welche Stimmung passt, steht in {@link #lage}.
 * Antippen verrät den Grund.
 */
final class Ziege {

    private Ziege() {}

    enum Stimmung {
        /** Normalzustand: Curl mit der Kurzhantel. */
        BEREIT(R.drawable.ziege_bereit, "Die Ziege ist bereit"),
        /** Heute gab es eine neue Bestleistung. */
        REKORD(R.drawable.ziege_rekord, "Die Ziege feiert deinen Rekord"),
        /** Letztes Training ist lange her. */
        VERMISST(R.drawable.ziege_vermisst, "Die Ziege wartet mit verschränkten Armen");

        final int bild;
        final String beschreibung;

        Stimmung(int bild, String beschreibung) {
            this.bild = bild;
            this.beschreibung = beschreibung;
        }
    }

    /** Ab so vielen Tagen ohne Training verschränkt die Ziege die Arme. */
    static final int VERMISST_TAGE = 7;

    /** Größe der Bilder in ihrem eigenen Raster (siehe viewportWidth/-Height). */
    private static final float BREITE = 560f;
    private static final float HOEHE = 600f;
    /** Mitte und Größe der Hantelscheibe im Pausen-Bild. */
    private static final float SCHEIBE_X = 142f;
    private static final float SCHEIBE_Y = 512f;
    private static final float SCHEIBE_GROESSE = 0.66f;

    /** Stimmung und der passende Spruch. */
    static final class Lage {
        final Stimmung stimmung;
        final String spruch;

        Lage(Stimmung stimmung, String spruch) {
            this.stimmung = stimmung;
            this.spruch = spruch;
        }
    }

    /** Welche Stimmung passt gerade? Der erste zutreffende Punkt gewinnt. */
    static Lage lage(Daten d, LocalDate heute) {
        if (d.trainings.isEmpty()) return new Lage(Stimmung.BEREIT, "Hi! Ich bin bereit. Und du?");

        LocalDate letzter = null;
        boolean heuteTrainiert = false;
        for (Daten.Training t : d.trainings) {
            LocalDate tag = t.tag();
            if (letzter == null || tag.isAfter(letzter)) letzter = tag;
            if (!tag.equals(heute)) continue;
            heuteTrainiert = true;
            // 1. Heute eine Bestleistung geschafft
            if (!t.vonUhr() && !Statistik.rekordeImTraining(d, t).isEmpty()) {
                return new Lage(Stimmung.REKORD, "Neuer Rekord heute. Du bist der GOAT!");
            }
        }
        // 2. Heute schon trainiert
        if (heuteTrainiert) return new Lage(Stimmung.BEREIT, "Für heute geschafft. Stark!");

        // 3. Lange nicht trainiert
        long tage = ChronoUnit.DAYS.between(letzter, heute);
        if (tage >= VERMISST_TAGE) {
            return new Lage(Stimmung.VERMISST, "Auch mal wieder da? Dein letztes Training war vor " + tage + " Tagen.");
        }
        return new Lage(Stimmung.BEREIT, "Na, was steht heute an?");
    }

    /** Kopf im Reiter „Training“: links Name und Datum, rechts die Ziege, die auf der Karte darunter steht. */
    static void kopf(MainActivity a, LinearLayout root, String titel, String unterzeile) {
        LinearLayout z = Ui.zeile(a);
        z.setGravity(Gravity.BOTTOM);
        z.setPadding(0, Ui.dp(a, 6), Ui.dp(a, 6), 0);

        LinearLayout texte = Ui.spalte(a);
        Ui.kopf(texte, titel, unterzeile);
        LinearLayout.LayoutParams tlp = Ui.gewicht(1);
        tlp.gravity = Gravity.CENTER_VERTICAL;
        z.addView(texte, tlp);

        Lage l = lage(a.daten, LocalDate.now());
        ImageView v = bild(a, l.stimmung);
        v.setContentDescription(l.stimmung.beschreibung + ". " + l.spruch);
        v.setOnClickListener(x -> Toast.makeText(a, l.spruch, Toast.LENGTH_LONG).show());
        z.addView(v, new LinearLayout.LayoutParams(Ui.dp(a, 112), Ui.dp(a, 120)));
        root.addView(z, Ui.breit());
    }

    static ImageView bild(Context c, Stimmung s) {
        ImageView v = new ImageView(c);
        v.setImageResource(s.bild);
        v.setContentDescription(s.beschreibung);
        return v;
    }

    /** Kleines Bild für Benachrichtigungen. */
    static Bitmap bitmap(Context c, Stimmung s) {
        Bitmap b = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(b);
        einpassen(canvas, 256, 256);
        malen(c.getDrawable(s.bild), canvas);
        return b;
    }

    /** Wie {@link #bitmap}, aber die Pausen-Ziege. Die Zeit steht daneben in der Benachrichtigung. */
    static Bitmap pauseBitmap(Context c) {
        Bitmap b = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(b);
        einpassen(canvas, 256, 256);
        malen(c.getDrawable(R.drawable.ziege_pause_hinten), canvas);
        scheibe(canvas, new Paint(Paint.ANTI_ALIAS_FLAG), 1f, null);
        malen(c.getDrawable(R.drawable.ziege_pause_vorn), canvas);
        return b;
    }

    // ------------------------------------------------------------------ Zeichnen

    /** Rechnet in das Raster der Bilder um: Seitenverhältnis bleibt, mittig und unten ausgerichtet. */
    private static void einpassen(Canvas canvas, int breite, int hoehe) {
        float k = Math.min(breite / BREITE, hoehe / HOEHE);
        canvas.translate((breite - BREITE * k) / 2f, hoehe - HOEHE * k);
        canvas.scale(k, k);
    }

    private static void malen(Drawable d, Canvas canvas) {
        if (d == null) return;
        d.setBounds(0, 0, (int) BREITE, (int) HOEHE);
        d.draw(canvas);
    }

    /** Hantelscheibe mit Ring für die restliche Pause; ohne Text stehen zwei Pausen-Striche darin. */
    private static void scheibe(Canvas canvas, Paint p, float anteil, String zeit) {
        canvas.save();
        canvas.translate(SCHEIBE_X, SCHEIBE_Y);
        canvas.scale(SCHEIBE_GROESSE, SCHEIBE_GROESSE);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF1C2236);
        canvas.drawCircle(0, 0, 74, p);
        p.setColor(0xFF3B4460);
        canvas.drawCircle(0, 0, 67, p);

        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(12);
        p.setColor(0xFF5B6688);
        canvas.drawCircle(0, 0, 54, p);
        float f = Math.max(0f, Math.min(1f, anteil));
        if (f > 0.002f) {
            p.setColor(0xFFFFB03A);
            canvas.drawArc(-54, -54, 54, 54, -90, 360 * f, false, p);
        }

        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFF4F6FB);
        canvas.drawCircle(0, 0, 38, p);
        p.setColor(0xFF1C2236);
        if (zeit == null) {
            canvas.drawRoundRect(-14, -16, -4, 16, 4, 4, p);
            canvas.drawRoundRect(4, -16, 14, 16, 4, 4, p);
        } else {
            p.setTypeface(Typeface.DEFAULT_BOLD);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(zeit.length() > 4 ? 23 : 28);
            canvas.drawText(zeit, 0, 10, p);
        }
        canvas.restore();
    }

    /** Die Ziege am Pausen-Timer: Ihre Hantelscheibe zeigt live, wie viel Pause noch übrig ist. */
    static final class PauseView extends View {
        private final Drawable hinten;
        private final Drawable vorn;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float anteil = 1f;
        private String zeit = "0:00";

        PauseView(Context c) {
            super(c);
            hinten = c.getDrawable(R.drawable.ziege_pause_hinten);
            vorn = c.getDrawable(R.drawable.ziege_pause_vorn);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);  // die Zeit steht daneben als Text
        }

        void zeige(float anteil, String zeit) {
            this.anteil = anteil;
            this.zeit = zeit;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            canvas.save();
            einpassen(canvas, getWidth(), getHeight());
            malen(hinten, canvas);
            scheibe(canvas, p, anteil, zeit);
            malen(vorn, canvas);
            canvas.restore();
        }
    }

    /** Inhalt der Zusammenfassung nach dem Training: oben die Ziege, darunter die Zahlen. */
    static View zusammenfassung(Context c, String text, boolean rekord) {
        LinearLayout k = Ui.spalte(c);
        k.setPadding(Ui.dp(c, 24), Ui.dp(c, 12), Ui.dp(c, 24), 0);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(Ui.dp(c, 168), Ui.dp(c, 180));
        blp.gravity = Gravity.CENTER_HORIZONTAL;
        blp.bottomMargin = Ui.dp(c, 14);
        k.addView(bild(c, rekord ? Stimmung.REKORD : Stimmung.BEREIT), blp);
        k.addView(Ui.text(c, text, 16, R.color.text, false), Ui.breit());
        android.widget.ScrollView s = new android.widget.ScrollView(c);
        s.addView(k);
        return s;
    }
}
