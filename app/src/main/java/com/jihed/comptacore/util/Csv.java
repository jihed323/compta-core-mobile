package com.jihed.comptacore.util;

import java.util.List;

/** Construction de CSV compatible Excel français : séparateur « ; », champs protégés par des guillemets. */
public final class Csv {
    private Csv() {}

    public static String escape(String value) {
        if (value == null) return "";
        String v = value;
        // Protection contre l'injection de formules dans Excel / LibreOffice.
        if (!v.isEmpty()) {
            char c = v.charAt(0);
            if (c == '=' || c == '+' || c == '@' || c == '\t' || c == '\r') {
                v = "'" + v;
            }
        }
        boolean needsQuotes = v.indexOf(';') >= 0 || v.indexOf('"') >= 0
                || v.indexOf('\n') >= 0 || v.indexOf('\r') >= 0;
        if (v.indexOf('"') >= 0) v = v.replace("\"", "\"\"");
        return needsQuotes ? "\"" + v + "\"" : v;
    }

    public static void appendRow(StringBuilder sb, List<String> cells) {
        for (int i = 0; i < cells.size(); i++) {
            if (i > 0) sb.append(';');
            sb.append(escape(cells.get(i)));
        }
        sb.append("\r\n");
    }
}
