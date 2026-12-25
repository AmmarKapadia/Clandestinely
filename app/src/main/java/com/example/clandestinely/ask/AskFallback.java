package com.example.clandestinely.ask;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.clandestinely.data.model.Schema;
import com.example.clandestinely.data.weather.WeatherClassifier;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Ask CuacaUM (M3b, FR3.6): the rule-based answer used when Gemini can't answer (offline, slow,
 * daily limit, or its answer failed the guardrail). No AI: it finds the hours the question is
 * about with simple word rules, then summarises the forecast for those hours.
 *
 * Time words understood (English and Malay):
 * - a clock time: "5pm", "5 pm", "17:00", "pukul 5 petang"   → that hour and the next one
 *   ("3:30" or "pukul 3" with no am/pm: whichever of 03:00 / 15:00 comes next)
 * - now / right now / sekarang                                → the next 2 hours
 * - morning / pagi                                            → 06:00–11:00
 * - lunch / noon / tengah hari                                → 12:00–13:00
 * - afternoon / petang                                        → 12:00–17:00
 * - evening / senja                                           → 18:00–20:00
 * - tonight / night / malam                                   → 19:00–23:00
 * - tomorrow / esok                                           → use tomorrow's hours
 * - nothing recognised                                        → the next 3 hours
 * - a time past the end of the forecast                       → {@link Summary#outOfRange}
 */
public final class AskFallback {

    /** The forecast summary for the hours a question is about. */
    public static final class Summary {
        public final String fromSlot;
        public final String toSlot;
        public final List<String> hoursUsed;
        public final int maxRainChancePct;
        public final double maxFeelsLikeC;
        /** Worst US AQI in those hours, or -1 if unknown. */
        public final int maxUsAqi;
        /** The most severe weather state in those hours (WeatherClassifier order). */
        public final String mostSevere;
        /**
         * True if the question names a time after the forecast ends. Then {@link #hoursUsed} is
         * only the last forecast hour, and the numbers shouldn't be shown as an answer.
         */
        public final boolean outOfRange;

        Summary(List<String> hoursUsed, int maxRain, double maxFeels, int maxAqi, String mostSevere,
                boolean outOfRange) {
            this.hoursUsed = hoursUsed;
            this.fromSlot = hoursUsed.get(0);
            this.toSlot = hoursUsed.get(hoursUsed.size() - 1);
            this.maxRainChancePct = maxRain;
            this.maxFeelsLikeC = maxFeels;
            this.maxUsAqi = maxAqi;
            this.mostSevere = mostSevere;
            this.outOfRange = outOfRange;
        }
    }

    private static final Pattern CLOCK_AMPM = Pattern.compile("\\b(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm|a\\.m\\.|p\\.m\\.)");
    private static final Pattern CLOCK_24H = Pattern.compile("\\b(\\d{1,2}):(\\d{2})\\b");
    private static final Pattern PUKUL = Pattern.compile("\\bpukul\\s*(\\d{1,2})(?:[:.](\\d{2}))?\\s*(pagi|tengah hari|tengah malam|petang|malam)?");

    private AskFallback() {
    }

    /**
     * The summary for the hours this question is about, or null if there is no forecast at all.
     * @param hours the forecast hours from the context pack (current hour first)
     */
    @Nullable
    public static Summary summarise(@NonNull String question, @NonNull List<AskContext.Hour> hours) {
        if (hours.isEmpty()) return null;
        List<AskContext.Hour> picked = pickHours(question, hours);
        if (picked.isEmpty()) {          // a time we don't have: say where the forecast ends instead
            AskContext.Hour last = hours.get(hours.size() - 1);
            List<String> lastSlot = new ArrayList<>();
            lastSlot.add(last.slot);
            return new Summary(lastSlot, 0, 0, -1, Schema.STATE_NORMAL, true);
        }

        List<String> slots = new ArrayList<>();
        int maxRain = 0;
        double maxFeels = -100;
        int maxAqi = -1;
        Set<String> states = new LinkedHashSet<>();
        for (AskContext.Hour h : picked) {
            slots.add(h.slot);
            maxRain = Math.max(maxRain, h.rainChancePct);
            maxFeels = Math.max(maxFeels, h.feelsLikeC);
            if (h.usAqi >= 0) maxAqi = Math.max(maxAqi, h.usAqi);
            states.addAll(h.states);
        }
        String worst = WeatherClassifier.mostSevere(new ArrayList<>(states));
        return new Summary(slots, maxRain, maxFeels, maxAqi, worst == null ? Schema.STATE_NORMAL : worst,
                false);
    }

    /** The hours the question is about. Empty if it names a time we don't have. */
    @NonNull
    static List<AskContext.Hour> pickHours(@NonNull String question, @NonNull List<AskContext.Hour> hours) {
        String q = question.toLowerCase(Locale.ROOT);
        boolean tomorrow = has(q, "tomorrow") || has(q, "esok");

        int[] window = clockWindow(q);
        if (window != null && window[2] == 1) {
            // "3:30" / "pukul 3" with no am/pm: try both, use the one that comes first.
            int[] am = {window[0], window[1]};
            int[] pm = {window[0] + 12, window[1] + 12};
            if (tomorrow) {
                // Tomorrow, either could be "next": assume waking hours (7–11 am, 12–6 pm).
                return inWindow(hours, window[0] >= 7 ? am : pm, true);
            }
            List<AskContext.Hour> a = nextTime(hours, am);
            List<AskContext.Hour> p = nextTime(hours, pm);
            if (a.isEmpty()) return p;
            if (p.isEmpty()) return a;
            return hours.indexOf(a.get(0)) <= hours.indexOf(p.get(0)) ? a : p;
        }
        if (window == null) window = wordWindow(q);
        if (window == null) {
            // Nothing recognised: the next 3 hours (or tomorrow morning if they said "tomorrow").
            if (!tomorrow) return new ArrayList<>(hours.subList(0, Math.min(3, hours.size())));
            window = new int[] {6, 11};
        }
        if (window[0] < 0) {   // "now"
            return new ArrayList<>(hours.subList(0, Math.min(2, hours.size())));
        }

        if (tomorrow) return inWindow(hours, window, true);
        return nextTime(hours, window);
    }

    /** Today's hours in the window, or tomorrow's if today's have passed ("tonight" asked at 23:30). */
    private static List<AskContext.Hour> nextTime(List<AskContext.Hour> hours, int[] window) {
        List<AskContext.Hour> today = inWindow(hours, window, false);
        return today.isEmpty() ? inWindow(hours, window, true) : today;
    }

    private static List<AskContext.Hour> inWindow(List<AskContext.Hour> hours, int[] window, boolean tomorrow) {
        List<AskContext.Hour> list = new ArrayList<>();
        for (AskContext.Hour h : hours) {
            if (h.tomorrow == tomorrow && h.hourOfDay >= window[0] && h.hourOfDay <= window[1]) list.add(h);
        }
        return list;
    }

    /**
     * {start, end, ambiguous} for a clock time in the question, or null. ambiguous is 1 when the
     * time could be am or pm ("3:30", "pukul 3"); start is then the am hour (1–11).
     */
    @Nullable
    static int[] clockWindow(String q) {
        Integer hour = null;
        boolean ambiguous = false;
        Matcher m = PUKUL.matcher(q);
        if (m.find()) {
            int h = Integer.parseInt(m.group(1));
            String part = m.group(3);
            if (part == null) {
                ambiguous = h >= 1 && h <= 11;
            } else if ("pagi".equals(part)) {
                if (h == 12) h = 0;
            } else if ("tengah hari".equals(part)) {
                if (h < 6) h += 12;                    // "pukul 1 tengah hari" = 13:00
            } else if ("tengah malam".equals(part) || "malam".equals(part)) {
                if (h == 12) h = 0;                    // "pukul 12 (tengah) malam" = midnight
                else if (h < 12 && !"tengah malam".equals(part)) h += 12;
            } else {                                   // petang
                if (h < 12) h += 12;
            }
            hour = h;
        }
        if (hour == null) {
            m = CLOCK_AMPM.matcher(q);
            if (m.find()) {
                int h = Integer.parseInt(m.group(1));
                boolean pm = m.group(3).startsWith("p");
                if (h == 12) h = pm ? 12 : 0;
                else if (pm) h += 12;
                hour = h;
            }
        }
        if (hour == null) {
            m = CLOCK_24H.matcher(q);
            if (m.find()) {
                hour = Integer.parseInt(m.group(1));
                // "15:00" or "09:00" is clear; "3:30" could be am or pm.
                ambiguous = m.group(1).length() == 1 && hour >= 1;
            }
        }
        if (hour == null || hour < 0 || hour > 23) return null;
        return new int[] {hour, Math.min(23, hour + 1), ambiguous ? 1 : 0};
    }

    /** {start, end} hours for a time word, {-1, -1} for "now", or null. */
    @Nullable
    static int[] wordWindow(String q) {
        if (has(q, "right now") || has(q, "now") || has(q, "sekarang")) return new int[] {-1, -1};
        if (has(q, "tonight") || has(q, "malam ini") || has(q, "night") || has(q, "malam")) return new int[] {19, 23};
        if (has(q, "evening") || has(q, "senja")) return new int[] {18, 20};
        if (has(q, "lunch") || has(q, "noon") || has(q, "tengah hari")) return new int[] {12, 13};
        if (has(q, "afternoon") || has(q, "petang")) return new int[] {12, 17};
        if (has(q, "morning") || has(q, "pagi")) return new int[] {6, 11};
        return null;
    }

    private static boolean has(String q, String word) {
        return Pattern.compile("(?<![\\p{L}])" + Pattern.quote(word) + "(?![\\p{L}])").matcher(q).find();
    }
}