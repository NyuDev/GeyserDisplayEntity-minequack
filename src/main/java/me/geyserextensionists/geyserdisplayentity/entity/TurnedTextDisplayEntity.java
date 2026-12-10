package me.geyserextensionists.geyserdisplayentity.entity;

import java.awt.Color;
import java.util.Optional;
import me.geyserextensionists.geyserdisplayentity.GeyserDisplayEntity;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.cloudburstmc.math.imaginary.Quaternionf;
import org.cloudburstmc.math.matrix.Matrix4f;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector4f;
import org.cloudburstmc.protocol.bedrock.data.debugshape.DebugShape;
import org.cloudburstmc.protocol.bedrock.data.debugshape.DebugText;
import org.cloudburstmc.protocol.bedrock.packet.DebugDrawerPacket;
import org.geysermc.geyser.entity.spawn.EntitySpawnContext;
import org.geysermc.geyser.entity.type.DisplayBaseEntity;
import org.geysermc.geyser.entity.type.Entity;
import org.geysermc.geyser.entity.type.TextDisplayEntity;
import org.geysermc.geyser.entity.type.Tickable;
import org.geysermc.geyser.translator.text.MessageTranslator;
import org.geysermc.mcprotocollib.protocol.data.game.entity.metadata.EntityMetadata;

/**
 * Text display for Bedrock, on top of Geyser 2.12.2's primitive texts (since its build 1311 Geyser draws a text
 * display itself, as a DebugText shape attached to an invisible entity). What this class adds:
 * <ul>
 * <li>the translation turned with the display (Java turns it with the yaw and pitch; Geyser adds it unturned, so
 * a text with a sideways translation was drawn beside its place);</li>
 * <li>"bedrock:" custom names: "bedrock:hide" draws nothing on Bedrock, "bedrock:&lt;text&gt;" draws that text
 * instead (Java never shows the name);</li>
 * <li>text-displays.max-distance: the Bedrock client stops drawing the text beyond it;</li>
 * <li>the lift computed by HeadTextStack, so that the texts above a player's head clear the Bedrock name tag
 * (minequack.17).</li>
 * </ul>
 * {@link #updatePrimitiveText()} is Geyser's own with these changes; Geyser calls it whenever the shape has to be
 * sent again.
 */
public class TurnedTextDisplayEntity extends TextDisplayEntity implements Tickable {
    private static final String MARK = "bedrock:";
    private static final Color DEFAULT_BACKGROUND = new Color(0, 0, 0, 64);
    /** Java line height and the anchor offsets Geyser uses for primitive texts. */
    private static final float JAVA_LINE_HEIGHT = 0.25f;
    private static final float BEDROCK_LINE_HEIGHT = 0.26607144f;
    private static final float BEDROCK_SCALE_FACTOR = 0.9395973f;
    private static final float BEDROCK_ANCHOR_OFFSET = 0.025f;

    /** Text from a "bedrock:" custom name ("" for "bedrock:hide"); null when the Java text is shown. */
    private String bedrockText;
    /** Whether a shape of ours is on the client (so that an empty text removes it once). */
    private boolean drawn;

    /** Height added on Bedrock so that the texts above a head do not overlap (HeadTextStack). */
    private float stackLift;
    /** Geyser id of the player whose head this text is above, -1 when none. */
    long stackOwner = -1;

    public TurnedTextDisplayEntity(EntitySpawnContext context) {
        super(context);
    }

    @Override
    public void setCustomName(EntityMetadata<Optional<Component>, ?> entityMetadata) {
        Component component = entityMetadata.getValue().orElse(null);
        String name = component == null ? "" : LegacyComponentSerializer.legacySection().serialize(component);
        if (name.startsWith(MARK)) {
            String rest = name.substring(MARK.length());
            String text = rest.equals("hide") ? "" : rest;
            if (!text.equals(this.bedrockText)) {
                this.bedrockText = text;
                this.setDisplayDataDirty();
            }
            if (!this.nametag.isEmpty()) {
                // the marker is never shown as a name
                this.nametag = "";
                this.updateNameTag();
            }
            return;
        }
        if (this.bedrockText != null) {
            this.bedrockText = null;
            this.setDisplayDataDirty();
        }
        super.setCustomName(entityMetadata);
    }

    /** What the Bedrock player sees of this text, wrapped like Geyser does ("" when nothing). */
    String shownText() {
        if (this.bedrockText != null) {
            return this.bedrockText.isEmpty() ? "" : MessageTranslator.wrapLines(this.bedrockText, this.getLineWidth());
        }
        return this.getText();
    }

    float getStackLift() {
        return this.stackLift;
    }

    /** New lift from HeadTextStack; the shape is sent again when it changes. */
    void setStackLift(float lift) {
        if (Math.abs(lift - this.stackLift) < 0.005f) {
            return;
        }
        this.stackLift = lift;
        if (this.valid) {
            this.updatePrimitiveText();
        }
    }

    @Override
    public void tick() {
        if (this.valid) {
            HeadTextStack.maybeLayout(this.session);
        }
    }

    @Override
    public void updatePrimitiveText() {
        if (!this.isSendUpdates() || this.isHidden()) {
            return;
        }
        this.clearDisplayDataDirty();
        String shown = this.shownText();
        if (shown.isEmpty()) {
            if (this.drawn) {
                this.drawn = false;
                DebugDrawerPacket packet = new DebugDrawerPacket();
                packet.getShapes().add(new DebugShape(this.geyserId));
                this.session.sendUpstreamPacket(packet);
            }
            return;
        }
        DebugText text = new DebugText();
        this.applyTransformation(text, shown);
        text.setId(this.geyserId);
        Color base = this.getColor() == null && this.getTextOpacity() != -1 ? Color.WHITE : this.getColor();
        int opacity = this.getTextOpacity() < 0 ? this.getTextOpacity() + 256 : this.getTextOpacity();
        text.setColor(base == null ? null : new Color(base.getRed(), base.getGreen(), base.getBlue(), opacity));
        Entity vehicle = this.getVehicle();
        if (vehicle != null) {
            text.setAttachedToEntityId(vehicle.geyserId());
            text.setPosition(text.getPosition().add(0.0f, vehicle.getBoundingBoxHeight() - 0.2f, 0.0f));
        } else {
            text.setAttachedToEntityId(this.geyserId);
        }
        text.setUseRotation(this.getBillboard() != DisplayBaseEntity.Billboard.CENTER);
        float range = this.getViewDistance() < 0.0f ? 0.0f : this.getViewDistance() * 64.0f;
        float max = (float) GeyserDisplayEntity.getExtension().getConfigManager().getTextMaxDistance();
        if (max > 0.0f && range > max) {
            range = max;
        }
        text.setMaximumRenderDistance(range);
        text.setBackgroundColor(this.isDefaultBackground() ? DEFAULT_BACKGROUND : this.getBackgroundColor());
        text.setDepthTest(!this.isSeeThrough());
        text.setDimension(this.session.getBedrockDimension().bedrockId());
        text.setText(shown);
        DebugDrawerPacket packet = new DebugDrawerPacket();
        packet.getShapes().add(text);
        this.session.sendUpstreamPacket(packet);
        this.drawn = true;
    }

    @Override
    public void despawnEntity() {
        this.drawn = false;
        super.despawnEntity();
    }

    /** Geyser's applyTransformation, with the translation turned with the display and the HeadTextStack lift. */
    private void applyTransformation(DebugText text, String shown) {
        Matrix4f orientation = Matrix4f.createRotation(Quaternionf.fromAngleDegAxis(-this.getYaw(), Vector3f.UNIT_Y))
            .mul(Matrix4f.createRotation(Quaternionf.fromAngleDegAxis(this.getPitch(), Vector3f.UNIT_X)));
        Matrix4f lsr = Matrix4f.createRotation(this.getLeftRotation())
            .mul(Matrix4f.createScaling(Vector4f.from(this.getBaseScale(), 1.0f)))
            .mul(Matrix4f.createRotation(this.getRightRotation()));
        Matrix4f matrix = orientation.mul(lsr).mul(Matrix4f.createRotation(Quaternionf.fromAngleDegAxis(180.0f, Vector3f.UNIT_Y)));
        float m00 = matrix.get(0, 0);
        float m01 = matrix.get(0, 1);
        float m02 = matrix.get(0, 2);
        float m10 = matrix.get(1, 0);
        float m11 = matrix.get(1, 1);
        float m12 = matrix.get(1, 2);
        float m20 = matrix.get(2, 0);
        float m21 = matrix.get(2, 1);
        float m22 = matrix.get(2, 2);
        double sx = Math.sqrt(m00 * m00 + m10 * m10 + m20 * m20);
        double sy = Math.sqrt(m01 * m01 + m11 * m11 + m21 * m21);
        double sz = Math.sqrt(m02 * m02 + m12 * m12 + m22 * m22);
        if (sx == 0.0 || sy == 0.0) {
            text.setScale(0.0f);
        } else {
            text.setScale((float) ((sx + sy) / 2.0 * BEDROCK_SCALE_FACTOR));
        }
        double ix = sx == 0.0 ? 0.0 : 1.0 / sx;
        double iy = sy == 0.0 ? 0.0 : 1.0 / sy;
        double iz = sz == 0.0 ? 0.0 : 1.0 / sz;
        double r00 = m00 * ix;
        double r10 = m10 * ix;
        double r20 = m20 * ix;
        double r21 = m21 * iy;
        double r22 = m22 * iz;
        double x = Math.atan2(r21, r22);
        double y = Math.atan2(-r20, Math.hypot(r00, r10));
        double z = Math.atan2(r10, r00);
        text.setRotation(Vector3f.from(Math.toDegrees(x), Math.toDegrees(y), Math.toDegrees(z)));
        int lines = shown.split("\n", -1).length;
        Vector4f anchor = matrix.transform(0.0f, JAVA_LINE_HEIGHT * lines - BEDROCK_ANCHOR_OFFSET, 0.0f, 1.0f);
        Vector3f position = Vector3f.from(anchor.getX(), anchor.getY(), anchor.getZ());
        if (lines > 1 && sy != 0.0) {
            Vector4f up = matrix.transform(0.0f, 1.0f, 0.0f, 0.0f).normalize().mul(BEDROCK_LINE_HEIGHT * (lines - 1) / 2.0f);
            position = position.sub(up.getX(), up.getY(), up.getZ());
        }
        Vector3f t = this.getBaseTranslation();
        if (this.getBillboard() != DisplayBaseEntity.Billboard.CENTER && (t.getX() != 0.0f || t.getZ() != 0.0f || this.getPitch() != 0.0f)) {
            // Java applies the translation after turning the display (a centred text turns with the camera: left
            // unturned, as Geyser does)
            Vector4f turned = orientation.transform(t.getX(), t.getY(), t.getZ(), 0.0f);
            t = Vector3f.from(turned.getX(), turned.getY(), turned.getZ());
        }
        text.setPosition(position.add(t).add(0.0f, this.stackLift, 0.0f));
    }
}
