package com.jihed.comptacore.util;

import com.google.firebase.Timestamp;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

public final class DateUtils {
    private DateUtils() {}

    private static final Locale FR = Locale.FRANCE;

    public static String date(Timestamp ts) {
        return ts == null ? "" : date(ts.toDate());
    }

    public static String date(Date d) {
        return d == null ? "" : new SimpleDateFormat("dd/MM/yyyy", FR).format(d);
    }

    public static String dateTime(Timestamp ts) {
        return ts == null ? "" : new SimpleDateFormat("dd/MM/yyyy HH:mm", FR).format(ts.toDate());
    }

    /** « oct. 2026 » */
    public static String monthShort(Date d) {
        return new SimpleDateFormat("MMM yy", FR).format(d);
    }

    /** « octobre 2026 » */
    public static String monthLong(Date d) {
        String s = new SimpleDateFormat("LLLL yyyy", FR).format(d);
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    public static String fileStamp() {
        return new SimpleDateFormat("yyyyMMdd_HHmm", FR).format(new Date());
    }

    public static Date startOfDay(Date d) {
        Calendar c = Calendar.getInstance();
        c.setTime(d);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTime();
    }

    /** Premier instant du mois courant décalé de {@code monthOffset} mois (0 = ce mois, -1 = mois dernier). */
    public static Date startOfMonth(int monthOffset) {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.DAY_OF_MONTH, 1);
        c.add(Calendar.MONTH, monthOffset);
        return startOfDay(c.getTime());
    }

    public static Date startOfYear() {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.MONTH, Calendar.JANUARY);
        c.set(Calendar.DAY_OF_MONTH, 1);
        return startOfDay(c.getTime());
    }

    public static Date addDays(Date d, int days) {
        Calendar c = Calendar.getInstance();
        c.setTime(d);
        c.add(Calendar.DAY_OF_YEAR, days);
        return c.getTime();
    }

    /** Clé de regroupement mensuel : année * 12 + mois. */
    public static int monthKey(Date d) {
        Calendar c = Calendar.getInstance();
        c.setTime(d);
        return c.get(Calendar.YEAR) * 12 + c.get(Calendar.MONTH);
    }

    /** Les sélecteurs de date Material renvoient minuit UTC : on retrouve le même jour calendaire en heure locale. */
    public static Date utcPickerToLocal(long utcMillis) {
        Calendar u = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        u.setTimeInMillis(utcMillis);
        Calendar l = Calendar.getInstance();
        l.clear();
        l.set(u.get(Calendar.YEAR), u.get(Calendar.MONTH), u.get(Calendar.DAY_OF_MONTH), 0, 0, 0);
        return l.getTime();
    }

    /** Inverse : jour calendaire local → minuit UTC, pour pré-sélectionner un sélecteur de date Material. */
    public static long localToUtcPicker(Date local) {
        Calendar l = Calendar.getInstance();
        l.setTime(local);
        Calendar u = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        u.clear();
        u.set(l.get(Calendar.YEAR), l.get(Calendar.MONTH), l.get(Calendar.DAY_OF_MONTH), 0, 0, 0);
        return u.getTimeInMillis();
    }
}
