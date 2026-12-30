package com.yojanasathi.common;

/** Formats rupee amounts with Indian digit grouping, e.g. 250000 -> "Rs 2,50,000". */
public final class Money {

    private Money() {
    }

    public static String rupees(long amount) {
        return "Rs " + group(amount);
    }

    static String group(long amount) {
        String sign = amount < 0 ? "-" : "";
        String digits = Long.toString(Math.abs(amount));
        if (digits.length() <= 3) {
            return sign + digits;
        }
        String last3 = digits.substring(digits.length() - 3);
        String rest = digits.substring(0, digits.length() - 3);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < rest.length(); i++) {
            if (i > 0 && (rest.length() - i) % 2 == 0) {
                sb.append(',');
            }
            sb.append(rest.charAt(i));
        }
        return sign + sb + "," + last3;
    }
}
