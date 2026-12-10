package me.geyserextensionists.geyserdisplayentity.text;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentLike;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.TranslationArgument;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * MineQuack: grade prefixes in gradient, one colour on Bedrock.
 *
 * <p>The network's grade prefixes are written one colour per letter ({@code &x&r&r&g&g&b&b[&x...A&x...d...]}), a
 * gradient that ends on the grade's colour. Java draws it as is. Bedrock only has 28 colours: Geyser gives each letter
 * the closest one on its own, with a distance that weighs the hue heavily, so the letters of one prefix land on
 * different colours (a grey-blue letter of "[Joueur]" becomes aqua). On Bedrock, such a prefix is drawn in one colour:
 * that of its last piece, the "]", which is the grade's colour.
 *
 * <p>What counts as a prefix: a piece that starts with "[", up to the next piece that has a "]" in its first three
 * characters, every piece in between being short (one colour every one or two letters) and coloured; at least three
 * pieces, three different colours and two colours Bedrock doesn't have. A "[" ... "]" in plain colours, or in colours
 * Bedrock has (a rainbow of legacy codes), is left alone. Only the colour changes: text, bold, click and hover stay.
 */
public final class BedrockGradients {

    private BedrockGradients() {
    }

    /** Longest piece inside a prefix (the network writes one colour every one or two letters). */
    static final int MAX_PIECE = 3;
    /** Most pieces between "[" and "]" ("[Resp Builder]" has 8, "[Bêta-test]" 11). */
    static final int MAX_PIECES = 24;

    /** Bedrock's colours, as Geyser writes them: the 16 legacy ones, then the "material" ones (§g to §v). */
    static final int[] PALETTE = {
            0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA,
            0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF,
            0xDDD605, 0xE3D4D1, 0xCECACA, 0x443A3B, 0x971607, 0xB4684D, 0xDEB12D, 0x11A036,
            0x2CBAA8, 0x21497B, 0x9A5CC6, 0xEB7214
    };

    private static final Object BARRIER = new Object();

    /** One text piece, in the order the text is read, with its colour (its own or its parent's). */
    private record Piece(Component node, String text, TextColor color) {
    }

    /** The same component, or a copy where each gradient prefix has one colour. Never throws for a valid component. */
    public static Component apply(Component input) {
        if (input == null) return null;
        List<Object> seq = new ArrayList<>();
        Map<Component, Component> args = new IdentityHashMap<>();
        collect(input, null, seq, args);
        Map<Component, TextColor> recolor = find(seq);
        if (recolor.isEmpty() && args.isEmpty()) return input;
        return rebuild(input, recolor, args);
    }

    private static void collect(Component c, TextColor inherited, List<Object> seq, Map<Component, Component> args) {
        TextColor color = c.color() != null ? c.color() : inherited;
        if (c instanceof TextComponent text) {
            if (!text.content().isEmpty()) seq.add(new Piece(c, text.content(), color));
        } else {
            // A translation Geyser didn't turn into text, a keybind, a score... : read apart, a prefix doesn't cross it
            seq.add(BARRIER);
            if (c instanceof TranslatableComponent tr) {
                for (TranslationArgument arg : tr.arguments()) {
                    if (!(arg.value() instanceof Component a)) continue;
                    Component done = apply(a);
                    if (done != a) args.put(a, done);
                }
            }
        }
        for (Component child : c.children()) collect(child, color, seq, args);
    }

    private static Map<Component, TextColor> find(List<Object> seq) {
        Map<Component, TextColor> recolor = new IdentityHashMap<>();
        int i = 0;
        while (i < seq.size()) {
            int end = prefixEnd(seq, i);
            if (end < 0) {
                i++;
                continue;
            }
            Piece last = (Piece) seq.get(end);
            TextColor target = toPalette(last.color());
            for (int k = i; k <= end; k++) {
                Piece p = (Piece) seq.get(k);
                if (!target.equals(p.color())) recolor.put(p.node(), target);
            }
            i = end + 1;
        }
        return recolor;
    }

    /** Index of the "]" piece of a gradient prefix that starts at {@code start}, or -1. */
    static int prefixEnd(List<Object> seq, int start) {
        if (!(seq.get(start) instanceof Piece first) || !opens(first)) return -1;
        List<TextColor> seen = new ArrayList<>();
        int notOnBedrock = 0;
        for (int k = start; k < seq.size() && k - start < MAX_PIECES; k++) {
            if (!(seq.get(k) instanceof Piece p) || p.color() == null) return -1;
            if (!seen.contains(p.color())) seen.add(p.color());
            if (!onBedrock(p.color())) notOnBedrock++;
            if (k == start) continue;
            if (closes(p)) return k - start + 1 >= 3 && seen.size() >= 3 && notOnBedrock >= 2 ? k : -1;
            if (p.text().strip().length() > MAX_PIECE || p.text().indexOf('[') >= 0) return -1;
        }
        return -1;
    }

    /** "[" or "[" and a letter or two, nothing before it but spaces. */
    private static boolean opens(Piece p) {
        String t = p.text().strip();
        return t.startsWith("[") && t.length() <= MAX_PIECE && t.indexOf(']') < 0 && p.text().stripLeading().startsWith("[");
    }

    /** A "]" in the first characters: the end of the prefix, maybe followed by the name in the same colour. */
    private static boolean closes(Piece p) {
        int at = p.text().indexOf(']');
        return at >= 0 && at < MAX_PIECE;
    }

    static boolean onBedrock(TextColor c) {
        if (c instanceof NamedTextColor) return true;
        int v = c.value();
        for (int p : PALETTE) if (p == v) return true;
        return false;
    }

    /** The colour itself if Bedrock has it, else the closest Bedrock colour by eye (red-mean RGB distance). */
    static TextColor toPalette(TextColor c) {
        if (onBedrock(c)) return c;
        int r = c.red(), g = c.green(), b = c.blue();
        int best = PALETTE[0];
        long bestD = Long.MAX_VALUE;
        for (int p : PALETTE) {
            int pr = p >> 16 & 0xFF, pg = p >> 8 & 0xFF, pb = p & 0xFF;
            long rm = (r + pr) / 2, dr = r - pr, dg = g - pg, db = b - pb;
            long d = ((512 + rm) * dr * dr >> 8) + 4 * dg * dg + ((767 - rm) * db * db >> 8);
            if (d < bestD) {
                bestD = d;
                best = p;
            }
        }
        return TextColor.color(best);
    }

    private static Component rebuild(Component c, Map<Component, TextColor> recolor, Map<Component, Component> args) {
        Component out = c;
        if (c instanceof TranslatableComponent tr && !args.isEmpty()) {
            List<ComponentLike> newArgs = null;
            List<TranslationArgument> old = tr.arguments();
            for (int i = 0; i < old.size(); i++) {
                Object v = old.get(i).value();
                Component done = v instanceof Component a ? args.get(a) : null;
                if (done == null) continue;
                if (newArgs == null) newArgs = new ArrayList<>(old);
                newArgs.set(i, done);
            }
            if (newArgs != null) out = tr.arguments(newArgs);
        }
        List<Component> children = c.children();
        List<Component> newChildren = null;
        for (int i = 0; i < children.size(); i++) {
            Component child = children.get(i);
            Component done = rebuild(child, recolor, args);
            if (done == child) continue;
            if (newChildren == null) newChildren = new ArrayList<>(children);
            newChildren.set(i, done);
        }
        TextColor color = recolor.get(c);
        if (color != null) out = out.color(color);
        if (newChildren != null) out = out.children(newChildren);
        return out;
    }
}
