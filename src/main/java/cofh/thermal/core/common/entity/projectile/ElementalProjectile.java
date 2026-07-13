package cofh.thermal.core.common.entity.projectile;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

public abstract class ElementalProjectile extends AbstractHurtingProjectile {

    private Vec3 acceleration = Vec3.ZERO;

    public ElementalProjectile(EntityType<? extends AbstractHurtingProjectile> type, Level world) {

        super(type, world);
    }

    public ElementalProjectile(EntityType<? extends AbstractHurtingProjectile> type, LivingEntity shooter, double accelX, double accelY, double accelZ, Level world) {

        this(type, shooter.getX(), shooter.getY(), shooter.getZ(), accelX, accelY, accelZ, world);
        setOwner(shooter);
        setRot(shooter.getYRot(), shooter.getXRot());
    }

    public ElementalProjectile(EntityType<? extends AbstractHurtingProjectile> type, double x, double y, double z, double accelX, double accelY, double accelZ, Level world) {

        super(type, world);
        moveTo(x, y, z, getYRot(), getXRot());
        reapplyPosition();
        setAcceleration(accelX, accelY, accelZ);
    }

    @Override
    public void tick() {

        Entity owner = getOwner();
        if (level().isClientSide || (owner == null || !owner.isRemoved()) && level().hasChunkAt(blockPosition())) {
            if (!leftOwner) {
                leftOwner = checkLeftOwner();
            }
            if (!level().isClientSide) {
                setSharedFlag(6, isCurrentlyGlowing());
            }
            baseTick();
            if (shouldBurn()) {
                igniteForSeconds(1.0F);
            }
            HitResult entityResult = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
            if (entityResult.getType() != HitResult.Type.MISS && !EventHooks.onProjectileImpact(this, entityResult)) {
                onHit(entityResult);
            }
            checkInsideBlocks();
            Vec3 velocity = getDeltaMovement();
            Vec3 pos = position();
            ProjectileUtil.rotateTowardsMovement(this, 0.2F);
            float resistance = getInertia();
            if (isInWater()) {
                for (int i = 0; i < 4; ++i) {
                    level().addParticle(ParticleTypes.BUBBLE, pos.x + velocity.x * i * 0.25F, pos.y + velocity.y * i * 0.25F, pos.z + velocity.z * i * 0.25F, velocity.x, velocity.y, velocity.z);
                }
                resistance = getWaterInertia();
            }
            level().addParticle(getTrailParticle(), pos.x, pos.y, pos.z, 0.0D, 0.0D, 0.0D);
            setDeltaMovement(velocity.add(acceleration).scale(resistance));
            setPos(pos.x + velocity.x, pos.y + velocity.y, pos.z + velocity.z);
        } else {
            discard();
        }

    }

    protected float getWaterInertia() {

        return 0.8F;
    }

    @Override
    protected boolean shouldBurn() {

        return false;
    }

    @Override
    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {

        super.defineSynchedData(builder);

    }

    @Override
    public boolean hurt(DamageSource source, float amount) {

        return false;
    }

    @Override
    public float getPickRadius() {

        return 0.0F;
    }

    @Override
    public boolean isPickable() {

        return false;
    }

    // region HELPERS
    protected DamageSource damageSource() {

        Entity owner = getOwner();
        return level().damageSources().source(getDamageType(), this, owner == null ? this : owner);
    }

    private void setAcceleration(double x, double y, double z) {

        Vec3 direction = new Vec3(x, y, z);
        acceleration = direction.lengthSqr() == 0.0D ? Vec3.ZERO : direction.normalize().scale(0.1D);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {

        super.addAdditionalSaveData(tag);
        tag.put("power", newDoubleList(acceleration.x, acceleration.y, acceleration.z));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {

        super.readAdditionalSaveData(tag);
        if (tag.contains("power", net.minecraft.nbt.Tag.TAG_LIST)) {
            ListTag power = tag.getList("power", net.minecraft.nbt.Tag.TAG_DOUBLE);
            if (power.size() == 3) {
                acceleration = new Vec3(power.getDouble(0), power.getDouble(1), power.getDouble(2));
            }
        }
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket(ServerEntity serverEntity) {

        Entity owner = getOwner();
        int ownerId = owner == null ? 0 : owner.getId();
        Vec3 position = serverEntity.getPositionBase();
        return new ClientboundAddEntityPacket(
                getId(), getUUID(), position.x(), position.y(), position.z(),
                serverEntity.getLastSentXRot(), serverEntity.getLastSentYRot(), getType(), ownerId,
                acceleration, 0.0D
        );
    }

    @Override
    public void recreateFromPacket(ClientboundAddEntityPacket packet) {

        super.recreateFromPacket(packet);
        setAcceleration(packet.getXa(), packet.getYa(), packet.getZa());
    }

    protected abstract ResourceKey<DamageType> getDamageType();

    protected abstract float getDamage(Entity target);

    protected int getEffectAmplifier(Entity target) {

        return 0;
    }

    protected int getEffectDuration(Entity target) {

        return 100;
    }
    // endregion
}
