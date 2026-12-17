package com.jihed.comptacore.util;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.util.Locale;

/**
 * Montants en unités mineures (long) : 1 TND = 1000 millimes, 1 EUR = 100 centimes.
 * Jamais de double pour l'argent : aucune erreur d'arrondi cumulée.
 */
public final class Money {
    private Money() {}

    /** Nombre de décimales de la devise (le dinar tunisien en a 3). */
    public static int decimals(String currency) {
        if (currency == null) return 2;
        switch (currency) {
            case "TND":
            case "LYD":
            case "KWD":
            case "BHD":
            case "OMR":
            case "JOD":
                return 3;
            case "JPY":
                return 0;
            default:
                return 2;
        }
    }

    /**
     * Convertit une saisie utilisateur (« 1 250,5 » ou « 1250.500 ») en unités mineures.
     *
     * @throws NumberFormatException si la saisie est vide, négative ou invalide
     */
    public static long parse(String text, String currency) {
        if (text == null) throw new NumberFormatException("vide");
        String s = text.trim()
                .replace(" ", "")
                .replace(" ", "")
                .replace(" ", "")
                .replace(',', '.');
        if (s.isEmpty()) throw new NumberFormatException("vide");
        BigDecimal value = new BigDecimal(s);
        if (value.signum() < 0) throw new NumberFormatException("négatif");
        value = value.setScale(decimals(currency), RoundingMode.HALF_UP);
        BigInteger unscaled = value.unscaledValue();
        if (unscaled.bitLength() > 62) throw new NumberFormatException("trop grand");
        return unscaled.longValue();
    }

    /** « 1 234,500 TND » */
    public static String format(long minor, String currency) {
        return number(minor, currency) + " " + (currency == null ? "" : currency);
    }

    /** Nombre seul, avec séparateur de milliers : « 1 234,500 ». */
    public static String number(long minor, String currency) {
        int d = decimals(currency);
        BigDecimal bd = BigDecimal.valueOf(minor, d);
        NumberFormat nf = NumberFormat.getNumberInstance(Locale.FRANCE);
        nf.setMinimumFractionDigits(d);
        nf.setMaximumFractionDigits(d);
        nf.setGroupingUsed(true);
        return nf.format(bd);
    }

    /** Valeur pour un champ de saisie, sans séparateur de milliers : « 1234,500 ». */
    public static String plain(long minor, String currency) {
        int d = decimals(currency);
        return BigDecimal.valueOf(minor, d).toPlainString().replace('.', ',');
    }

    /** Valeur pour l'export CSV (point-virgule comme séparateur de champs, virgule décimale). */
    public static String csv(long minor, String currency) {
        return plain(minor, currency);
    }
}
