package me.geyserextensionists.geyserdisplayentity.entity;

import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.protocol.bedrock.data.entity.EntityFlag;
import org.geysermc.geyser.entity.spawn.EntitySpawnContext;
import org.geysermc.geyser.entity.type.living.monster.cubemob.SulfurCubeEntity;
import org.geysermc.geyser.inventory.GeyserItemStack;
import org.geysermc.geyser.item.Items;
import org.geysermc.mcprotocollib.protocol.data.game.entity.metadata.MetadataTypes;
import org.geysermc.mcprotocollib.protocol.data.game.entity.metadata.type.BooleanEntityMetadata;
import org.geysermc.mcprotocollib.protocol.data.game.entity.metadata.type.IntEntityMetadata;
import org.geysermc.mcprotocollib.protocol.data.game.entity.metadata.type.ObjectEntityMetadata;

/**
 * MineQuack: a sulfur cube drawn at its Java size. Geyser draws every adult at Bedrock's size 2; Java has any size
 * (the cube_scale metadata). The swallowed block: Bedrock draws it at a fixed size and place, right for size 2 only,
 * so for any other size the body holds a conduit (drawn invisible by Bedrock) and the extension draws the block
 * itself, as a display that exists only on the Bedrock client, scaled to the body.
 */
public class SizedSulfurCubeEntity extends SulfurCubeEntity {
    // The size Bedrock draws an adult at (scale 1)
    private static final float ADULT_SIZE = 2f;
    // How much of the body the swallowed block fills
    private static final float BLOCK_IN_BODY = 0.96f;

    private int size = 1;
    private GeyserItemStack swallowed = GeyserItemStack.EMPTY;
    private ItemDisplayEntity block;
    private Vector3f blockAt;
    private float blockYaw;

    public SizedSulfurCubeEntity(EntitySpawnContext context) {
        super(context);
    }

    @Override
    public void setCubeScale(IntEntityMetadata metadata) {
        int before = size;
        size = Math.max(1, metadata.getPrimitiveValue());
        applySize();
        if (before != size) {
            sendBody();
            removeBlock();
            showBlock();
        }
    }

    // (the size alone decides: a baby is a small size)
    @Override
    public void setBaby(BooleanEntityMetadata metadata) {
        applySize();
    }

    @Override
    public void setBody(GeyserItemStack stack) {
        swallowed = stack == null ? GeyserItemStack.EMPTY : stack;
        sendBody();
        removeBlock();
        showBlock();
    }

    private boolean drawsBlock() {
        return size != ADULT_SIZE;
    }

    private void sendBody() {
        if (!drawsBlock() || swallowed.isEmpty()) {
            super.setBody(swallowed);
            return;
        }
        super.setBody(GeyserItemStack.of(session, Items.CONDUIT.javaId(), 1));
    }

    private void applySize() {
        setFlag(EntityFlag.BABY, false);
        setScale(size / ADULT_SIZE);
    }

    @Override
    public void spawnEntity() {
        // (the body faces where the cube looks)
        setYaw(getHeadYaw());
        super.spawnEntity();
        showBlock();
    }

    @Override
    public void updateHeadLookRotation(float headYaw) {
        setYaw(headYaw);
        super.updateHeadLookRotation(headYaw);
        // (seated on a display, its seat keeps its Java angle)
        if (vehicle instanceof ItemDisplayEntity display && display.getPassengers().contains(this)) {
            display.placeRiders();
        }
    }

    @Override
    public void despawnEntity() {
        removeBlock();
        super.despawnEntity();
    }

    private void showBlock() {
        if (block != null || !valid || !drawsBlock() || swallowed.isEmpty()) return;
        float body = size / ADULT_SIZE;
        float side = body * BLOCK_IN_BODY;
        ItemDisplayEntity display = ItemDisplayEntity.clientOnly(session);
        display.setDisplayedItem(swallowed.getItemStack());
        display.setScale(new ObjectEntityMetadata<>(12, MetadataTypes.VECTOR3, Vector3f.from(side, side, side)));
        display.setTranslation(new ObjectEntityMetadata<>(11, MetadataTypes.VECTOR3, Vector3f.from(0f, body / 2f, 0f)));
        blockAt = position;
        blockYaw = getHeadYaw();
        display.moveAbsoluteRaw(position, blockYaw, 0f, blockYaw, true, true);
        display.spawnEntity();
        block = display;
    }

    private void removeBlock() {
        if (block == null) return;
        block.despawnEntity();
        block = null;
    }

    private void moveBlock(boolean teleported) {
        if (block == null) return;
        if (!teleported && position.equals(blockAt) && getHeadYaw() == blockYaw) return;
        blockAt = position;
        blockYaw = getHeadYaw();
        block.moveAbsoluteRaw(position, blockYaw, 0f, blockYaw, true, teleported);
    }

    @Override
    public void tick() {
        super.tick();
        moveBlock(false);
    }

    @Override
    public void moveAbsolute(Vector3f position, float yaw, float pitch, float headYaw, boolean isOnGround, boolean teleported) {
        super.moveAbsolute(position, yaw, pitch, headYaw, isOnGround, teleported);
        moveBlock(teleported);
    }

    @Override
    public void moveRelative(double relX, double relY, double relZ, float yaw, float pitch, float headYaw, boolean isOnGround) {
        super.moveRelative(relX, relY, relZ, yaw, pitch, headYaw, isOnGround);
        moveBlock(false);
    }
}
