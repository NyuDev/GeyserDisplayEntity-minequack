package me.geyserextensionists.geyserdisplayentity.text;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.geysermc.geyser.translator.text.MessageTranslator;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Gradient prefixes on Bedrock. Uses the network's real prefixes (LuckPerms, 23/11/2026) and Geyser's real translator:
 * prints what a Bedrock player gets before and after (the "§" codes), then checks it.
 * Run: java -cp "classes;test-classes;Geyser-Velocity.jar;velocity.jar" ...GradientTest [out.tsv]
 */
public class GradientTest {
    static int fails = 0;

    static void check(String what, boolean ok) {
        OUT.println((ok ? "ok   " : "FAIL ") + what);
        if (!ok) fails++;
    }

    static final PrintStream OUT = new PrintStream(System.out, true, StandardCharsets.UTF_8);

    // Same reader as roles.sk (rolSer) and cmdspy.sk (cspSer): & codes, &x&r&r&g&g&b&b colours
    static final LegacyComponentSerializer AMP = LegacyComponentSerializer.builder().character('&').hexColors()
            .useUnusualXRepeatedCharacterHexFormat().build();

    // group -> prefix, as in LuckPerms (prefix.<prio>.<text>), and the grade colour (the last one)
    static final Map<String, String> PREFIXES = new LinkedHashMap<>();
    static final Map<String, NamedTextColor> GRADE = new LinkedHashMap<>();

    static void grade(String group, NamedTextColor colour, String prefix) {
        PREFIXES.put(group, prefix);
        GRADE.put(group, colour);
    }

    static {
        grade("default", NamedTextColor.GRAY, "&x&c&7&c&f&d&8[&x&c&3&c&a&d&1J&x&b&f&c&4&c&bo&x&b&b&b&f&c&4u&x&b&6&b&a&b&ee&x&b&2&b&5&b&7u&x&a&e&a&f&b&1r&x&a&a&a&a&a&a] &7");
        grade("admin", NamedTextColor.RED, "&x&f&f&8&f&5&7[&x&f&f&8&5&5&7A&x&f&f&7&c&5&6d&x&f&f&7&2&5&6m&x&f&f&6&8&5&6i&x&f&f&5&f&5&5n&x&f&f&5&5&5&5] &c");
        grade("builder", NamedTextColor.DARK_AQUA, "&x&3&c&c&9&a&0[&x&3&5&c&5&a&1B&x&2&d&c&1&a&3u&x&2&6&b&d&a&4i&x&1&e&b&a&a&5l&x&1&7&b&6&a&6d&x&0&f&b&2&a&8e&x&0&8&a&e&a&9r&x&0&0&a&a&a&a] &3");
        grade("com", NamedTextColor.DARK_GREEN, "&x&6&c&c&6&3&c[&x&5&1&b&f&2&dC&x&3&6&b&8&1&eo&x&1&b&b&1&0&fm&x&0&0&a&a&0&0] &2");
        grade("dev", NamedTextColor.DARK_BLUE, "&x&3&f&5&b&e&8[&x&2&f&4&4&d&9D&x&2&0&2&e&c&9e&x&1&0&1&7&b&av&x&0&0&0&0&a&a] &1");
        grade("helper", NamedTextColor.AQUA, "&x&8&a&d&7&f&f[&x&8&2&d&d&f&fH&x&7&b&e&2&f&fe&x&7&3&e&8&f&fl&x&6&c&e&e&f&fp&x&6&4&f&4&f&fe&x&5&d&f&9&f&fr&x&5&5&f&f&f&f] &b");
        grade("mod", NamedTextColor.GOLD, "&x&f&f&d&2&4&a[&x&f&f&c&8&3&bM&x&f&f&b&e&2&do&x&f&f&b&4&1&ed&x&f&f&a&a&0&0] &6");
        grade("betatesteur", NamedTextColor.WHITE, "&x&c&9&d&d&f&f[&x&c&e&e&0&f&fB&x&d&4&e&4&f&fê&x&d&9&e&7&f&ft&x&d&f&e&b&f&fa&x&e&4&e&e&f&f-&x&e&9&f&1&f&ft&x&e&f&f&5&f&fe&x&f&4&f&8&f&fs&x&f&a&f&c&f&ft&x&f&f&f&f&f&f] &f");
    }

    /** The other prefixes, read from the file given by -Dgrades=... (group TAB colour TAB prefix), if any. */
    static void moreGrades() throws Exception {
        String f = System.getProperty("grades");
        if (f == null) return;
        for (String line : java.nio.file.Files.readAllLines(java.nio.file.Path.of(f), StandardCharsets.UTF_8)) {
            String[] p = line.split("\t");
            if (p.length == 3) grade(p[0], NamedTextColor.NAMES.value(p[1]), p[2]);
        }
    }

    /** Text pieces in reading order, with their colour (their own or their parent's). */
    static List<Object[]> pieces(Component c) {
        List<Object[]> out = new ArrayList<>();
        walk(c, null, out);
        return out;
    }

    static void walk(Component c, TextColor inherited, List<Object[]> out) {
        TextColor color = c.color() != null ? c.color() : inherited;
        if (c instanceof TextComponent t && !t.content().isEmpty()) out.add(new Object[]{t.content(), color});
        for (Component child : c.children()) walk(child, color, out);
    }

    /** Colour of every piece of the "[...]" and the name colour after it. */
    static String colours(Component c) {
        StringBuilder sb = new StringBuilder();
        for (Object[] p : pieces(c)) sb.append(p[0]).append('=').append(p[1] == null ? "-" : p[1].toString()).append(' ');
        return sb.toString().trim();
    }

    static boolean prefixIn(Component c, TextColor colour) {
        boolean in = false;
        for (Object[] p : pieces(c)) {
            String t = (String) p[0];
            if (t.contains("[")) in = true;
            if (in && !colour.equals(p[1])) return false;
            if (t.contains("]")) return in;
        }
        return false;
    }

    public static void main(String[] a) throws Exception {
        moreGrades();
        String name = "Canard42";
        Map<String, String> before = new LinkedHashMap<>();
        // What a Bedrock player gets today: Geyser alone
        for (Map.Entry<String, String> e : PREFIXES.entrySet()) {
            before.put(e.getKey(), MessageTranslator.convertMessage(AMP.deserialize(e.getValue() + name), "fr_fr"));
        }
        Component cmdspy = AMP.deserialize("&6⚑ CmdSpy &8» &7hub | " + PREFIXES.get("default") + name + "&7: &f/survie");
        Component join = AMP.deserialize("&a[+] " + PREFIXES.get("default") + name);
        String spyBefore = MessageTranslator.convertMessage(cmdspy, "fr_fr");
        String joinBefore = MessageTranslator.convertMessage(join, "fr_fr");
        // Messages without a gradient prefix: Bedrock must get exactly the same text after
        List<Component> ordinary = List.of(
                AMP.deserialize("&a[&bV&cI&dP&e] &fBob : salut [tout] le monde"),
                AMP.deserialize("&6&l⚑ Modération &8» &fBienvenue sur &x&f&f&8&8&0&0MineQuack&7 !"),
                AMP.deserialize("&x&f&f&0&0&0&0B&x&f&f&4&0&0&0l&x&f&f&8&0&0&0a&x&f&f&c&0&0&0c&x&f&f&f&f&0&0k&r jack"),
                Component.translatable("chat.type.text", Component.text("Bob"), Component.text("[test] ok")),
                Component.translatable("multiplayer.player.joined", AMP.deserialize("&eBob")),
                Component.text("Ligne 1\nLigne 2", net.kyori.adventure.text.format.Style.style(NamedTextColor.GREEN, net.kyori.adventure.text.format.TextDecoration.BOLD)));
        List<String> ordinaryBefore = new ArrayList<>();
        for (Component c : ordinary) ordinaryBefore.add(MessageTranslator.convertMessage(c, "fr_fr"));
        net.kyori.adventure.text.format.Style italic = net.kyori.adventure.text.format.Style.style(net.kyori.adventure.text.format.TextDecoration.ITALIC);
        Component itemName = AMP.deserialize(PREFIXES.get("default") + "Canard42");
        String itemBefore = MessageTranslator.convertMessageAfterClientStyle(itemName, "fr_fr", italic);

        // 1. Each prefix + name: the "[...]" in the grade colour, the name as it was
        for (Map.Entry<String, String> e : PREFIXES.entrySet()) {
            Component in = AMP.deserialize(e.getValue() + name);
            Component out = BedrockGradients.apply(in);
            check(e.getKey() + " : [...] en " + GRADE.get(e.getKey()) + " -> " + colours(out), prefixIn(out, GRADE.get(e.getKey())));
            List<Object[]> ps = pieces(out);
            Object[] last = ps.get(ps.size() - 1);
            check(e.getKey() + " : pseudo inchangé", name.equals(last[0]) || ((String) last[0]).endsWith(name));
            // compact(): "] " and the name share a colour, Adventure may glue them into one piece
            Component glued = BedrockGradients.apply(in.compact());
            check(e.getKey() + " : même chose avec les morceaux recollés -> " + colours(glued), prefixIn(glued, GRADE.get(e.getKey())));
        }

        // 2. The prefix inside a longer message (cmdspy, join message), several times, nested in a parent
        Component spy = BedrockGradients.apply(cmdspy);
        check("cmdspy : [Joueur] en gris", prefixIn(spy, NamedTextColor.GRAY));
        check("cmdspy : le reste garde ses couleurs", colours(spy).startsWith("⚑ CmdSpy =gold » =dark_gray hub | =gray"));
        Component two = Component.text().append(AMP.deserialize(PREFIXES.get("admin") + "A"))
                .append(Component.text(" et ")).append(AMP.deserialize(PREFIXES.get("helper") + "B")).build();
        Component twoOut = BedrockGradients.apply(two);
        check("deux préfixes dans un message : " + colours(twoOut), colours(twoOut).contains("[=red A=red d=red")
                && colours(twoOut).contains("[=aqua H=aqua"));
        Component nested = Component.text("", NamedTextColor.GRAY).append(Component.text("Chez ")).append(
                Component.text("").append(AMP.deserialize(PREFIXES.get("mod")))).append(Component.text("Nyu"));
        check("préfixe imbriqué : " + colours(BedrockGradients.apply(nested)), prefixIn(BedrockGradients.apply(nested), NamedTextColor.GOLD));

        // 3. Left alone (the same object back)
        String[] alone = {
                "&a[&bV&cI&dP&e] &fBob",                  // a rainbow of colours Bedrock has
                "&f[lol] c'est moi",                      // a plain [ ] in chat
                "&7[&aOK&7] fait",                        // [ ] in legacy colours
                "&x&f&f&0&0&0&0B&x&f&f&4&0&0&0l&x&f&f&8&0&0&0a&x&f&f&c&0&0&0c&x&f&f&f&f&0&0k",  // a gradient without [ ]
                "&x&f&f&0&0&0&0[&x&0&0&f&f&0&0x&7 sans fin",  // a "[" never closed
                "&x&f&f&8&f&5&7[&x&f&f&5&5&5&5] &cvide",   // "[]": too short
                "Bonjour tout le monde",
        };
        for (String s : alone) {
            Component in = AMP.deserialize(s);
            check("inchangé : " + s, BedrockGradients.apply(in) == in);
        }
        check("inchangé : texte sans couleur", BedrockGradients.apply(Component.text("[Admin] x")) instanceof Component c && c.color() == null);

        // 4. A prefix in a translation argument Geyser keeps as a translation
        Component tr = Component.translatable("mq.inconnu", AMP.deserialize(PREFIXES.get("dev") + "Zed"));
        Component trOut = BedrockGradients.apply(tr);
        check("argument d'une traduction", trOut != tr && prefixIn(((net.kyori.adventure.text.TranslatableComponent) trOut).arguments().get(0).asComponent(), NamedTextColor.DARK_BLUE));

        // 5. Closest Bedrock colour of a colour Bedrock lacks: by eye, not by hue
        check("#C7CFD8 (gris bleuté) -> gris, pas aqua : " + BedrockGradients.toPalette(TextColor.color(0xC7CFD8)),
                !BedrockGradients.toPalette(TextColor.color(0xC7CFD8)).equals(NamedTextColor.AQUA)
                        && !BedrockGradients.toPalette(TextColor.color(0xC7CFD8)).equals(NamedTextColor.BLUE));

        // 6. Through Geyser's real translator, after the flattener is installed
        String why = GradientRenderer.install(s -> OUT.println("  journal : " + s), false);
        check("installé dans MessageTranslator", why == null);
        check("deuxième installation sans effet", GradientRenderer.install(s -> { }, false) == null);
        String out = a.length > 0 ? a[0] : null;
        StringBuilder tsv = new StringBuilder();
        for (Map.Entry<String, String> e : PREFIXES.entrySet()) {
            String after = MessageTranslator.convertMessage(AMP.deserialize(e.getValue() + name), "fr_fr");
            String code = "§" + legacyCode(GRADE.get(e.getKey()));
            int open = after.indexOf('['), close = after.indexOf(']');
            String inside = after.substring(open, close + 1);
            check(e.getKey() + " : Bedrock reçoit " + after.replace('§', '&') + " (avant : " + before.get(e.getKey()).replace('§', '&') + ")",
                    after.substring(0, open).endsWith(code) && !inside.contains("§"));
            tsv.append(e.getKey()).append('\t').append(before.get(e.getKey())).append('\t').append(after).append('\n');
        }
        String spyAfter = MessageTranslator.convertMessage(cmdspy, "fr_fr");
        String joinAfter = MessageTranslator.convertMessage(join, "fr_fr");
        check("cmdspy : " + spyAfter.replace('§', '&'), spyAfter.contains("§7hub | [Joueur] Canard42"));
        for (int i = 0; i < ordinary.size(); i++) {
            String after = MessageTranslator.convertMessage(ordinary.get(i), "fr_fr");
            check("sans préfixe, Bedrock reçoit la même chose : " + after.replace('§', '&'), after.equals(ordinaryBefore.get(i)));
        }
        String itemAfter = MessageTranslator.convertMessageAfterClientStyle(itemName, "fr_fr", italic);
        check("nom d'objet : " + itemAfter.replace('§', '&') + " (avant : " + itemBefore.replace('§', '&') + ")",
                !itemAfter.substring(itemAfter.indexOf('['), itemAfter.indexOf(']')).contains("§") && itemAfter.contains("§7[Joueur]"));
        tsv.append("objet\t").append(itemBefore).append('\t').append(itemAfter).append('\n');
        tsv.append("cmdspy\t").append(spyBefore).append('\t').append(spyAfter).append('\n');
        tsv.append("connexion\t").append(joinBefore).append('\t').append(joinAfter).append('\n');
        if (out != null) java.nio.file.Files.writeString(java.nio.file.Path.of(out), tsv.toString(), StandardCharsets.UTF_8);

        OUT.println(fails == 0 ? "TOUT BON" : fails + " ECHEC(S)");
        System.exit(fails == 0 ? 0 : 1);
    }

    static char legacyCode(NamedTextColor c) {
        String order = "0123456789abcdef";
        List<NamedTextColor> named = List.of(NamedTextColor.BLACK, NamedTextColor.DARK_BLUE, NamedTextColor.DARK_GREEN,
                NamedTextColor.DARK_AQUA, NamedTextColor.DARK_RED, NamedTextColor.DARK_PURPLE, NamedTextColor.GOLD,
                NamedTextColor.GRAY, NamedTextColor.DARK_GRAY, NamedTextColor.BLUE, NamedTextColor.GREEN, NamedTextColor.AQUA,
                NamedTextColor.RED, NamedTextColor.LIGHT_PURPLE, NamedTextColor.YELLOW, NamedTextColor.WHITE);
        return order.charAt(named.indexOf(c));
    }
}
