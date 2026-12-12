package de.hugoutils;

import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Liest Preise aus Lore-/Tooltip-Zeilen. Reine Java-Logik. */
public final class PriceParser {
    private static final String NUM = "(\\d+(?:[.,' ]\\d{3})*(?:[.,]\\d+)?)\\s*(mrd|mio|[kmbt])?(?![a-zäöü])";
    private static final Pattern KEYWORD = Pattern.compile("(preis|price|kosten|cost|gebot|bid|sofortkauf|buy|zahlt|pays|wert|worth)[^0-9$€]*[$€]?\\s*" + NUM);
    private static final Pattern CURRENCY = Pattern.compile("[$€]\\s*" + NUM + "|" + NUM + "\\s*[$€]");
    private static final Pattern PER_UNIT = Pattern.compile("pro\\s*(stück|stk|item)|/\\s*(stück|stk|item|each)|je\\s*stück|stückpreis|each|per\\s*(item|unit|piece)|price per");

    public record Price(double value, boolean perUnit) {
        public double unit(int count) {
            return perUnit ? value : value / Math.max(1, count);
        }
    }

    private PriceParser() {}

    public static String clean(String s) {
        return s.replaceAll("§.", "").trim();
    }

    public static Price find(List<String> lines) {
        for (Pattern p : new Pattern[]{KEYWORD, CURRENCY}) {
            for (String raw : lines) {
                String line = clean(raw).toLowerCase(Locale.ROOT);
                Matcher m = p.matcher(line);
                if (!m.find()) continue;
                String num;
                String suffix;
                if (p == KEYWORD) {
                    num = m.group(2);
                    suffix = m.group(3);
                } else {
                    num = m.group(1) != null ? m.group(1) : m.group(3);
                    suffix = m.group(1) != null ? m.group(2) : m.group(4);
                }
                double v = parse(num, suffix);
                if (v > 0) return new Price(v, PER_UNIT.matcher(line).find());
            }
        }
        return null;
    }

    /** Versteht 1.000.000 | 1,000,000 | 1,5k | 2.5M | 1 000. */
    public static double parse(String num, String suffix) {
        if (num == null) return -1;
        String n = num.replace(" ", "").replace("'", "");
        int dot = n.lastIndexOf('.');
        int comma = n.lastIndexOf(',');
        if (dot >= 0 && comma >= 0) {
            char dec = dot > comma ? '.' : ',';
            n = n.replace(dec == '.' ? "," : ".", "").replace(dec, '.');
        } else if (dot >= 0 || comma >= 0) {
            char sep = dot >= 0 ? '.' : ',';
            int last = n.lastIndexOf(sep);
            boolean repeated = n.indexOf(sep) != last;
            boolean thousands = repeated || (n.length() - last - 1 == 3 && (suffix == null || suffix.isEmpty()));
            n = thousands ? n.replace(String.valueOf(sep), "") : n.replace(sep, '.');
        }
        double v;
        try {
            v = Double.parseDouble(n);
        } catch (NumberFormatException e) {
            return -1;
        }
        if (suffix == null) return v;
        return switch (suffix.toLowerCase(Locale.ROOT)) {
            case "k" -> v * 1e3;
            case "m", "mio" -> v * 1e6;
            case "b", "mrd" -> v * 1e9;
            case "t" -> v * 1e12;
            default -> v;
        };
    }

    public static String format(double v) {
        if (Math.abs(v) >= 1e9) return trim(v / 1e9) + "B";
        if (Math.abs(v) >= 1e6) return trim(v / 1e6) + "M";
        if (Math.abs(v) >= 1e4) return trim(v / 1e3) + "k";
        return trim(v);
    }

    private static String trim(double v) {
        String s = String.format(Locale.GERMANY, "%,.2f", v);
        return s.endsWith(",00") ? s.substring(0, s.length() - 3) : s;
    }
}
