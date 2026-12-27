package com.example.clandestinely.ui.theme;

import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.style.MetricAffectingSpan;

import androidx.annotation.NonNull;

/** Makes the "°C" in a big temperature small and raised, so the number stands out. */
public class TemperatureText {

    /** Size of "°C" compared with the number. */
    private static final float UNIT_SCALE = 0.4f;

    /** Height of the digits and capitals in Abhaya Libre, as a share of the text size. */
    private static final float CAP_HEIGHT = 0.6f;

    private TemperatureText() {}

    /** "26°C" with a small "°C" lined up with the top of the number. The text itself doesn't change. */
    public static CharSequence withSmallUnit(@NonNull String text) {
        int unitStart = text.indexOf('°');
        if (unitStart < 0) return text;
        SpannableString result = new SpannableString(text);
        result.setSpan(new RaisedUnitSpan(), unitStart, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return result;
    }

    private static class RaisedUnitSpan extends MetricAffectingSpan {
        @Override
        public void updateDrawState(TextPaint paint) {
            apply(paint);
        }

        @Override
        public void updateMeasureState(@NonNull TextPaint paint) {
            apply(paint);
        }

        private void apply(TextPaint paint) {
            float numberSize = paint.getTextSize();
            paint.setTextSize(numberSize * UNIT_SCALE);
            // Up is negative. Moves the top of the small "C" to the top of the number.
            paint.baselineShift -= Math.round(numberSize * CAP_HEIGHT * (1 - UNIT_SCALE));
        }
    }
}
