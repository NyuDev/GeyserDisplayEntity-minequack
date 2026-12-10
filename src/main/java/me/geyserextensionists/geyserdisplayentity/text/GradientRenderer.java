package me.geyserextensionists.geyserdisplayentity.text;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.geysermc.geyser.text.MinecraftTranslationRegistry;

import java.lang.reflect.Field;
import java.util.function.Consumer;

/**
 * MineQuack: Geyser's text renderer, with the gradient prefixes in one colour after it (see {@link BedrockGradients}).
 *
 * <p>Geyser turns every Java text a Bedrock player gets (chat, messages, name tags, scoreboard, titles,
 * text displays, item names and lore) into Bedrock text in {@code MessageTranslator}, and each of these paths starts
 * with {@code RENDERER.render(message, locale)}. {@link #install} puts this renderer in its place. It only exists on
 * the proxy, for Bedrock players: Java players never see a difference.
 */
public final class GradientRenderer extends MinecraftTranslationRegistry {

    private final Consumer<String> warn;
    private final boolean debug;
    // Geyser's renderer calls render() again for each child: only the outer call (the whole message) is read
    private final ThreadLocal<int[]> depth = ThreadLocal.withInitial(() -> new int[1]);
    private volatile boolean failed;

    GradientRenderer(Consumer<String> warn, boolean debug) {
        this.warn = warn;
        this.debug = debug;
    }

    @Override
    public Component render(Component component, String locale) {
        int[] d = depth.get();
        Component rendered;
        d[0]++;
        try {
            rendered = super.render(component, locale);
        } finally {
            d[0]--;
        }
        if (d[0] > 0 || failed) return rendered;
        try {
            Component done = BedrockGradients.apply(rendered);
            if (debug && done != rendered) {
                String plain = PlainTextComponentSerializer.plainText().serialize(done);
                warn.accept("[gradients] one colour: " + (plain.length() > 80 ? plain.substring(0, 80) : plain));
            }
            return done;
        } catch (Throwable err) {
            // Never lose a message for this: Geyser's colours from now on
            failed = true;
            warn.accept("Gradient prefixes back to Geyser's colours after an error: " + err);
            return rendered;
        }
    }

    /**
     * Puts this renderer in {@code MessageTranslator.RENDERER}, before Geyser translates anything. Returns null when
     * done (or already done), else why it couldn't (Geyser or Java changed): Geyser's own colours are then kept.
     */
    public static String install(Consumer<String> warn, boolean debug) {
        try {
            Class<?> translator = Class.forName("org.geysermc.geyser.translator.text.MessageTranslator");
            Field field = translator.getDeclaredField("RENDERER");
            field.setAccessible(true);
            Object current = field.get(null);
            if (current instanceof GradientRenderer) return null;
            if (current == null || current.getClass() != MinecraftTranslationRegistry.class) {
                return "RENDERER is " + (current == null ? "null" : current.getClass().getName());
            }
            // A static final field: reflection can't write it, Unsafe can (Java 25 warns once per run, and Velocity's Guice already did)
            Class<?> unsafeClass = Class.forName("sun.misc.Unsafe");
            Field theUnsafe = unsafeClass.getDeclaredField("theUnsafe");
            theUnsafe.setAccessible(true);
            Object unsafe = theUnsafe.get(null);
            Object base = unsafeClass.getMethod("staticFieldBase", Field.class).invoke(unsafe, field);
            long offset = (long) unsafeClass.getMethod("staticFieldOffset", Field.class).invoke(unsafe, field);
            GradientRenderer renderer = new GradientRenderer(warn, debug);
            unsafeClass.getMethod("putObject", Object.class, long.class, Object.class).invoke(unsafe, base, offset, renderer);
            Object now = unsafeClass.getMethod("getObject", Object.class, long.class).invoke(unsafe, base, offset);
            return now == renderer ? null : "RENDERER didn't change";
        } catch (Throwable err) {
            return err.toString();
        }
    }
}
