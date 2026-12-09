package com.fatemagecraft.grail;

/**
 * A Servant parameter or skill rank as canon writes it: E to A, then EX, each with up to three "+"
 * (TYPE-MOON wiki "Servant": parameters "Strength, Endurance, Agility, Mana, Luck, Noble Phantasm").
 * {@code ?} (unknown, as EMIYA's Noble Phantasm) counts as C. {@link #value()} is 1 for E .. 5 for A,
 * 6 for EX, and half a step for each "+" [gap-fill: the scale].
 */
public record Rank(String text, float value) {
    public static Rank of(String text) {
        String t = text.trim();
        int plus = 0;
        while (t.endsWith("+")) { plus++; t = t.substring(0, t.length() - 1); }
        float base = switch (t) {
            case "E" -> 1; case "D" -> 2; case "C", "?" -> 3; case "B" -> 4; case "A" -> 5; case "EX" -> 6;
            default -> throw new IllegalArgumentException("rank " + text);
        };
        return new Rank(text.trim(), base + 0.5f * plus);
    }

    @Override public String toString() { return text; }
}
