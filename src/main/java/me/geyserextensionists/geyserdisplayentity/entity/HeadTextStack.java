package me.geyserextensionists.geyserdisplayentity.entity;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import me.geyserextensionists.geyserdisplayentity.GeyserDisplayEntity;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.protocol.bedrock.data.entity.EntityFlag;
import org.geysermc.geyser.entity.type.LivingEntity;
import org.geysermc.geyser.entity.type.Tickable;
import org.geysermc.geyser.entity.type.player.PlayerEntity;
import org.geysermc.geyser.entity.type.player.SessionPlayerEntity;
import org.geysermc.geyser.session.GeyserSession;

/**
 * Texts above a player's head, seen from Bedrock (minequack.17, sizes from Geyser's primitive texts since
 * minequack.18).
 *
 * On Java the servers stack their text displays above the name tag (head top + 0.57) with the Java size of each
 * text. Bedrock draws a player's own name tag higher than Java (its top about head top + 0.73, measured on a
 * Bedrock 26.6x capture: the lowest text sat on the name tag), so on Bedrock the lowest text covers the name tag.
 * Since Geyser 2.12.2 a text display keeps its Java size on Bedrock (0.25 block per line at scale 1).
 *
 * For each Bedrock player, every ~2 ticks: each text display that is not riding anything is given to the head it
 * is above (within 0.6 block sideways to start, 3 blocks to stay, its bottom between head top - 0.35 and head top
 * + 4.5). Per head, from the lowest Java text up, a text is lifted only as much as needed to clear the Bedrock
 * name tag and the text below it. Java players never see any of it: only the Bedrock position changes.
 */
final class HeadTextStack {
    /** One line of a text display at scale 1, in blocks (the same on Java and, since Geyser 2.12.2, Bedrock). */
    static final float TEXT_LINE = 0.25f;
    /** One line of a Bedrock name tag, in blocks. */
    static final float NAME_LINE = 0.29f;
    /** Space between two texts. */
    static final float GAP = 0.05f;
    /** Lowest bottom (above the head top) for a text over a visible Bedrock name tag of one line. */
    static final float NAME_CLEAR = 0.80f;
    static final float ATTACH = 0.6f;
    static final float KEEP = 3.0f;
    static final float LOW = -0.35f;
    static final float HIGH = 4.5f;
    private static final long PERIOD_NANOS = 90_000_000L;
    private static final boolean DEBUG = Boolean.getBoolean("gde.debugStack");

    private static final Map<GeyserSession, long[]> LAST = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Field ATTRIBUTE_SCALE;
    private static volatile boolean warned;

    static {
        Field f = null;
        try {
            f = LivingEntity.class.getDeclaredField("attributeScale");
            f.setAccessible(true);
        } catch (Throwable ignored) {
        }
        ATTRIBUTE_SCALE = f;
    }

    private HeadTextStack() {
    }

    static final class Head {
        long id;
        float x;
        float top;
        float z;
        boolean name;
        int nameLines = 1;
    }

    static final class Text {
        TurnedTextDisplayEntity entity;
        float x;
        float bottom;
        float z;
        int lines;
        float scale = 1.0f;
        long owner = -1;
        float lift;
    }

    static void maybeLayout(GeyserSession session) {
        long now = System.nanoTime();
        long[] last = LAST.computeIfAbsent(session, s -> new long[] {now - PERIOD_NANOS});
        if (now - last[0] < PERIOD_NANOS) {
            return;
        }
        last[0] = now;
        try {
            layout(session);
        } catch (Throwable t) {
            if (!warned) {
                warned = true;
                GeyserDisplayEntity.getExtension().logger().warning("Texts above heads (Bedrock): " + t);
            }
        }
    }

    private static void layout(GeyserSession session) {
        List<Head> heads = new ArrayList<>();
        SessionPlayerEntity self = session.getPlayerEntity();
        if (self != null) {
            heads.add(head(self, false));
        }
        session.getEntityCache().forEachPlayerEntity(p -> {
            if (p != self && p.isValid()) {
                String tag = p.getNametag();
                boolean shown = tag != null && !tag.isBlank() && !p.getFlag(EntityFlag.INVISIBLE);
                Head h = head(p, shown);
                if (shown) {
                    h.nameLines = tag.split("\n", -1).length;
                }
                heads.add(h);
            }
        });
        List<Text> texts = new ArrayList<>();
        for (Tickable t : session.getEntityCache().getTickableEntities()) {
            if (!(t instanceof TurnedTextDisplayEntity e) || !e.isValid()) {
                continue;
            }
            String shown = e.getVehicle() != null ? "" : e.shownText();
            if (shown.isBlank()) {
                e.stackOwner = -1;
                e.setStackLift(0.0f);
                continue;
            }
            Vector3f p = e.getPosition();
            Vector3f tr = e.getBaseTranslation();
            Vector3f sc = e.getBaseScale();
            Text x = new Text();
            x.entity = e;
            x.x = p.getX() + (tr == null ? 0.0f : tr.getX());
            x.z = p.getZ() + (tr == null ? 0.0f : tr.getZ());
            x.bottom = p.getY() + (tr == null ? 0.0f : tr.getY());
            x.lines = shown.split("\n", -1).length;
            x.scale = sc == null || sc.getY() <= 0.0f ? 1.0f : sc.getY();
            x.owner = e.stackOwner;
            texts.add(x);
        }
        assign(heads, texts);
        for (Text x : texts) {
            x.entity.stackOwner = x.owner;
            if (DEBUG && Math.abs(x.entity.getStackLift() - x.lift) >= 0.005f) {
                GeyserDisplayEntity.getExtension().logger().info("[stack] " + session.bedrockUsername() + " text "
                    + x.entity.getEntityId() + " head " + x.owner + " lines " + x.lines + " lift " + x.lift);
            }
            x.entity.setStackLift(x.lift);
        }
    }

    private static Head head(PlayerEntity p, boolean name) {
        Head h = new Head();
        h.id = p.geyserId();
        Vector3f pos = p.getPosition();
        float scale = 1.0f;
        if (ATTRIBUTE_SCALE != null) {
            try {
                scale = ATTRIBUTE_SCALE.getFloat(p);
            } catch (Throwable ignored) {
            }
        }
        h.x = pos.getX();
        h.z = pos.getZ();
        h.top = pos.getY() + p.getBoundingBoxHeight() * (scale > 0.0f ? scale : 1.0f);
        h.name = name;
        return h;
    }

    /** Gives each text to the head it is above and computes its lift (no Geyser call: tested on its own). */
    static void assign(List<Head> heads, List<Text> texts) {
        Map<Long, Head> byId = new HashMap<>();
        Map<Long, List<Text>> groups = new HashMap<>();
        for (Text t : texts) {
            Head best = null;
            float bestD = Float.MAX_VALUE;
            for (Head h : heads) {
                float dy = t.bottom - h.top;
                if (dy < LOW || dy > HIGH) {
                    continue;
                }
                float dx = t.x - h.x;
                float dz = t.z - h.z;
                float d2 = dx * dx + dz * dz;
                float lim = t.owner == h.id ? KEEP : ATTACH;
                if (d2 <= lim * lim && d2 < bestD) {
                    best = h;
                    bestD = d2;
                }
            }
            t.lift = 0.0f;
            t.owner = best == null ? -1 : best.id;
            if (best != null) {
                byId.put(best.id, best);
                groups.computeIfAbsent(best.id, k -> new ArrayList<>()).add(t);
            }
        }
        for (Map.Entry<Long, List<Text>> g : groups.entrySet()) {
            Head h = byId.get(g.getKey());
            List<Text> list = g.getValue();
            list.sort(Comparator.comparingDouble(t -> t.bottom));
            float cursor = h.name ? h.top + NAME_CLEAR + (h.nameLines - 1) * NAME_LINE : -Float.MAX_VALUE;
            for (Text t : list) {
                float want = Math.max(t.bottom, cursor);
                t.lift = want - t.bottom;
                cursor = want + t.lines * TEXT_LINE * t.scale + GAP;
            }
        }
    }
}
