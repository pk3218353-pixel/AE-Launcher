package com.aelauncher.app;

import android.Manifest;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.ContactsContract;
import android.text.TextUtils;

import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure Java universal drawer search helper:
 * 1) Safe arithmetic expression evaluator (+ - * / ^ ( ) %)
 * 2) Offline unit converter (km/mi, m/ft, cm/in, kg/lb, c/f, l/gal, gb/mb)
 * 3) Optional local contacts search (requires READ_CONTACTS)
 * 4) Quick external search intents (Web, Play Store, YouTube)
 */
public final class AeQuickSearchHelper {

    public static class ContactResult {
        public final long id;
        public final String name;
        public final String lookupKey;

        public ContactResult(long id, String name, String lookupKey) {
            this.id = id;
            this.name = name;
            this.lookupKey = lookupKey;
        }
    }

    private static final Pattern UNIT_PATTERN = Pattern.compile(
            "^\\s*(-?\\d+(?:\\.\\d+)?)\\s*([a-zA-Z°]+)(?:\\s+(?:to|in)\\s+([a-zA-Z°]+))?\\s*$");

    private AeQuickSearchHelper() {
    }

    public static String evaluateMathOrUnit(String rawQuery) {
        if (rawQuery == null) {
            return null;
        }
        String q = rawQuery.trim();
        if (q.length() < 2) {
            return null;
        }
        String unit = tryUnitConversion(q);
        if (unit != null) {
            return unit;
        }
        if (q.matches("[0-9+\\-*/^().%\\s]+")
                && (q.contains("+") || q.contains("-") || q.contains("*")
                || q.contains("/") || q.contains("^") || q.contains("%"))) {
            try {
                double val = new ExprParser(q).parse();
                if (Double.isNaN(val) || Double.isInfinite(val)) {
                    return null;
                }
                return "= " + formatNumber(val);
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private static String tryUnitConversion(String q) {
        Matcher m = UNIT_PATTERN.matcher(q);
        if (!m.matches()) {
            return null;
        }
        double val;
        try {
            val = Double.parseDouble(m.group(1));
        } catch (NumberFormatException e) {
            return null;
        }
        String from = m.group(2).toLowerCase(Locale.US).replace("°", "");
        String to = m.group(3) != null ? m.group(3).toLowerCase(Locale.US).replace("°", "") : null;

        if ("km".equals(from) && (to == null || "mi".equals(to) || "miles".equals(to))) {
            return formatNumber(val) + " km = " + formatNumber(val * 0.621371) + " mi";
        }
        if (("mi".equals(from) || "miles".equals(from)) && (to == null || "km".equals(to))) {
            return formatNumber(val) + " mi = " + formatNumber(val * 1.60934) + " km";
        }
        if ("m".equals(from) && (to == null || "ft".equals(to))) {
            return formatNumber(val) + " m = " + formatNumber(val * 3.28084) + " ft";
        }
        if ("ft".equals(from) && (to == null || "m".equals(to))) {
            return formatNumber(val) + " ft = " + formatNumber(val * 0.3048) + " m";
        }
        if ("cm".equals(from) && (to == null || "in".equals(to))) {
            return formatNumber(val) + " cm = " + formatNumber(val * 0.393701) + " in";
        }
        if ("in".equals(from) && (to == null || "cm".equals(to))) {
            return formatNumber(val) + " in = " + formatNumber(val * 2.54) + " cm";
        }
        if ("kg".equals(from) && (to == null || "lb".equals(to) || "lbs".equals(to))) {
            return formatNumber(val) + " kg = " + formatNumber(val * 2.20462) + " lb";
        }
        if (("lb".equals(from) || "lbs".equals(from)) && (to == null || "kg".equals(to))) {
            return formatNumber(val) + " lb = " + formatNumber(val * 0.453592) + " kg";
        }
        if ("c".equals(from) && (to == null || "f".equals(to))) {
            return formatNumber(val) + " °C = " + formatNumber(val * 9.0 / 5.0 + 32.0) + " °F";
        }
        if ("f".equals(from) && (to == null || "c".equals(to))) {
            return formatNumber(val) + " °F = " + formatNumber((val - 32.0) * 5.0 / 9.0) + " °C";
        }
        if ("l".equals(from) && (to == null || "gal".equals(to))) {
            return formatNumber(val) + " L = " + formatNumber(val * 0.264172) + " gal";
        }
        if ("gal".equals(from) && (to == null || "l".equals(to))) {
            return formatNumber(val) + " gal = " + formatNumber(val * 3.78541) + " L";
        }
        if ("gb".equals(from) && (to == null || "mb".equals(to))) {
            return formatNumber(val) + " GB = " + formatNumber(val * 1024.0) + " MB";
        }
        if ("mb".equals(from) && (to == null || "gb".equals(to))) {
            return formatNumber(val) + " MB = " + formatNumber(val / 1024.0) + " GB";
        }
        return null;
    }

    private static String formatNumber(double v) {
        if (Math.abs(v - Math.rint(v)) < 1e-9 && Math.abs(v) < 1e12) {
            return String.format(Locale.US, "%d", (long) Math.rint(v));
        }
        String s = String.format(Locale.US, "%.4f", v);
        while (s.contains(".") && (s.endsWith("0") || s.endsWith("."))) {
            s = s.substring(0, s.length() - 1);
        }
        return s;
    }

    public static List<ContactResult> queryContacts(Context ctx, String rawQuery, int limit) {
        List<ContactResult> results = new ArrayList<>();
        if (ctx == null || TextUtils.isEmpty(rawQuery) || rawQuery.trim().length() < 2) {
            return results;
        }
        if (!AeSettings.isDrawerContactsEnabled(ctx)
                || ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CONTACTS)
                        != PackageManager.PERMISSION_GRANTED) {
            return results;
        }
        Cursor cursor = null;
        try {
            String[] proj = {
                    ContactsContract.Contacts._ID,
                    ContactsContract.Contacts.DISPLAY_NAME_PRIMARY,
                    ContactsContract.Contacts.LOOKUP_KEY
            };
            String sel = ContactsContract.Contacts.DISPLAY_NAME_PRIMARY + " LIKE ?";
            String[] args = {"%" + rawQuery.trim() + "%"};
            cursor = ctx.getContentResolver().query(
                    ContactsContract.Contacts.CONTENT_URI,
                    proj, sel, args,
                    ContactsContract.Contacts.TIMES_CONTACTED + " DESC");
            while (cursor != null && cursor.moveToNext() && results.size() < limit) {
                long id = cursor.getLong(0);
                String name = cursor.getString(1);
                String key = cursor.getString(2);
                if (!TextUtils.isEmpty(name)) {
                    results.add(new ContactResult(id, name, key));
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
        return results;
    }

    public static void openContact(Context ctx, ContactResult c) {
        try {
            Uri uri = !TextUtils.isEmpty(c.lookupKey)
                    ? ContactsContract.Contacts.getLookupUri(c.id, c.lookupKey)
                    : ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, c.id);
            ctx.startActivity(new Intent(Intent.ACTION_VIEW, uri)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Throwable ignored) {
        }
    }

    public static void openWebSearch(Context ctx, String query) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://www.google.com/search?q=" + Uri.encode(query)));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
        } catch (Throwable ignored) {
        }
    }

    public static void openPlayStoreSearch(Context ctx, String query) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW,
                    Uri.parse("market://search?q=" + Uri.encode(query)));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
        } catch (Throwable e) {
            try {
                ctx.startActivity(new Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://play.google.com/store/search?q=" + Uri.encode(query)))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (Throwable ignored) {
            }
        }
    }

    public static void openYouTubeSearch(Context ctx, String query) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(query)));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
        } catch (Throwable ignored) {
        }
    }

    private static final class ExprParser {
        private final String s;
        private int pos = -1;
        private int ch;

        ExprParser(String s) {
            this.s = s;
        }

        void nextChar() {
            ch = (++pos < s.length()) ? s.charAt(pos) : -1;
        }

        boolean eat(int charToEat) {
            while (ch == ' ') nextChar();
            if (ch == charToEat) {
                nextChar();
                return true;
            }
            return false;
        }

        double parse() {
            nextChar();
            double x = parseExpression();
            while (ch == ' ') nextChar();
            if (pos < s.length()) {
                throw new RuntimeException("Unexpected: " + (char) ch);
            }
            return x;
        }

        double parseExpression() {
            double x = parseTerm();
            for (;;) {
                if (eat('+')) x += parseTerm();
                else if (eat('-')) x -= parseTerm();
                else return x;
            }
        }

        double parseTerm() {
            double x = parseFactor();
            for (;;) {
                if (eat('*')) x *= parseFactor();
                else if (eat('/')) x /= parseFactor();
                else if (eat('%')) x %= parseFactor();
                else return x;
            }
        }

        double parseFactor() {
            if (eat('+')) return parseFactor();
            if (eat('-')) return -parseFactor();
            double x;
            int startPos = this.pos;
            if (eat('(')) {
                x = parseExpression();
                if (!eat(')')) throw new RuntimeException("Missing )");
            } else if ((ch >= '0' && ch <= '9') || ch == '.') {
                while ((ch >= '0' && ch <= '9') || ch == '.') nextChar();
                x = Double.parseDouble(s.substring(startPos, this.pos));
            } else {
                throw new RuntimeException("Unexpected");
            }
            if (eat('^')) x = Math.pow(x, parseFactor());
            return x;
        }
    }
}
