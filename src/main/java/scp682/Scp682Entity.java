package scp682;

import java.util.List;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.ai.control.AquaticMoveControl;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.pathing.AmphibiousSwimNavigation;
import net.minecraft.entity.ai.pathing.EntityNavigation;
import net.minecraft.entity.ai.pathing.PathNodeType;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

public class Scp682Entity extends PathAwareEntity {
    public static final byte ATTACK = 70, ROAR = 71, PAIN = 72;
    private static final double HOME_RADIUS = 16, SIGHT = 12;

    private BlockPos home;
    private int calm, attackCooldown, roarTimer = 200, doorTicks, painCooldown;
    private BlockPos door;

    // только для анимации на клиенте
    public byte action;
    public int actionStart;
    public float moveSpeed, walkDistance, prevWalkDistance;

    public Scp682Entity(EntityType<? extends Scp682Entity> type, World world) {
        super(type, world);
        this.moveControl = new AquaticMoveControl(this, 85, 10, 1.0f, 1.0f, false);
        this.setPathfindingPenalty(PathNodeType.WATER, 0.0f);
        this.setPersistent();
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
                .add(EntityAttributes.MAX_HEALTH, 1000)
                .add(EntityAttributes.MOVEMENT_SPEED, 0.22)
                .add(EntityAttributes.FOLLOW_RANGE, 32)
                .add(EntityAttributes.STEP_HEIGHT, 1.0)
                .add(EntityAttributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    public void setHome(BlockPos pos) {
        this.home = pos;
    }

    public void calmFor(int ticks) {
        this.calm = ticks;
        this.setTarget(null);
        this.getNavigation().stop();
    }

    @Override
    public EntityNavigation createNavigation(World world) {
        return new AmphibiousSwimNavigation(this, world);
    }

    @Override
    public void initGoals() {
        this.goalSelector.add(5, new LookAroundGoal(this));
    }

    @Override
    public void tick() {
        super.tick();
        if (getWorld() instanceof ServerWorld world) {
            // SCP-682 только один: лишние (например через /summon) исчезают
            Scp682State state = Scp682State.get(world.getServer());
            if (state.uuid == null) {
                state.uuid = getUuid();
                state.markDirty();
            } else if (!state.uuid.equals(getUuid()) || state.captured) {
                discard();
            }
        } else {
            double dx = getX() - prevX, dz = getZ() - prevZ;
            float speed = (float) Math.sqrt(dx * dx + dz * dz);
            moveSpeed += (speed - moveSpeed) * 0.3f;
            prevWalkDistance = walkDistance;
            walkDistance += speed;
        }
    }

    @Override
    public void mobTick(ServerWorld world) {
        super.mobTick(world);
        if (home == null) home = getBlockPos();
        if (attackCooldown > 0) attackCooldown--;
        if (painCooldown > 0) painCooldown--;
        if (--roarTimer <= 0) roar(world);
        if (calm > 0) {
            calm--;
            return;
        }

        LivingEntity target = getTarget();
        if (target != null && !isPrey(target)) {
            setTarget(null);
            target = null;
        }
        if (age % 10 == 0) {
            List<LivingEntity> list = world.getEntitiesByClass(LivingEntity.class,
                    getBoundingBox().expand(SIGHT, 6, SIGHT), this::isPrey);
            LivingEntity nearest = null;
            for (LivingEntity candidate : list) {
                if (nearest == null || squaredDistanceTo(candidate) < squaredDistanceTo(nearest)) nearest = candidate;
            }
            if (nearest != null && target == null && roarTimer < 500) roar(world);
            target = nearest;
            setTarget(nearest);
            if (nearest != null) {
                getNavigation().startMovingTo(nearest, 1.35);
            } else if (home.getSquaredDistance(getBlockPos()) > 16) {
                getNavigation().startMovingTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 1.0);
            }
        }

        if (target != null) {
            getLookControl().lookAt(target, 30, 30);
            if (attackCooldown == 0 && getBoundingBox().expand(1.2, 0.6, 1.2).intersects(target.getBoundingBox())
                    && canSee(target)) {
                attackCooldown = 30;
                world.sendEntityStatus(this, ATTACK);
                target.damage(world, getDamageSources().mobAttack(this), 10000f);
            }
            breakDoors(world);
        }
    }

    private boolean isPrey(LivingEntity e) {
        if (e == this || !e.isAlive() || e instanceof ArmorStandEntity || e instanceof Scp682Entity) return false;
        if (e instanceof PlayerEntity p && (p.isCreative() || p.isSpectator())) return false;
        // того, кто держит пустую клетку, она не трогает, иначе её не поймать
        if (e instanceof PlayerEntity p && (p.getMainHandStack().isOf(Scp682Mod.CAGE)
                || p.getOffHandStack().isOf(Scp682Mod.CAGE))) return false;
        return home == null || home.getSquaredDistance(e.getBlockPos()) <= HOME_RADIUS * HOME_RADIUS;
    }

    /** Ломает только деревянные двери. Железные в этот тег не входят. */
    private void breakDoors(ServerWorld world) {
        if (door == null) {
            if (age % 10 != 0) return;
            BlockPos center = getBlockPos();
            for (BlockPos pos : BlockPos.iterate(center.add(-2, 0, -2), center.add(2, 2, 2))) {
                if (world.getBlockState(pos).isIn(BlockTags.WOODEN_DOORS)) {
                    door = pos.toImmutable();
                    doorTicks = 0;
                    break;
                }
            }
            return;
        }
        BlockState state = world.getBlockState(door);
        if (!state.isIn(BlockTags.WOODEN_DOORS) || door.getSquaredDistance(getBlockPos()) > 16) {
            world.setBlockBreakingInfo(getId(), door, -1);
            door = null;
            return;
        }
        doorTicks++;
        world.setBlockBreakingInfo(getId(), door, doorTicks / 4);
        if (doorTicks % 10 == 0) world.sendEntityStatus(this, ATTACK);
        if (doorTicks >= 40) {
            world.breakBlock(door, true, this);
            door = null;
        }
    }

    private void roar(ServerWorld world) {
        roarTimer = 600 + random.nextInt(600);
        world.playSound(null, getBlockPos(), Scp682Mod.ROAR, SoundCategory.HOSTILE, 2.5f, 1.0f);
        world.sendEntityStatus(this, ROAR);
    }

    @Override
    public void handleStatus(byte status) {
        if (status == ATTACK || status == ROAR || status == PAIN) {
            action = status;
            actionStart = age;
        } else {
            super.handleStatus(status);
        }
    }

    @Override
    public void travel(Vec3d input) {
        if (isTouchingWater()) {
            updateVelocity(getMovementSpeed() * 0.5f, input);
            move(MovementType.SELF, getVelocity());
            setVelocity(getVelocity().multiply(0.9));
        } else {
            super.travel(input);
        }
    }

    // --- бессмертие и «никуда не уходит» ---

    @Override
    public boolean damage(ServerWorld world, DamageSource source, float amount) {
        if (painCooldown == 0 && source.getAttacker() instanceof LivingEntity) {
            painCooldown = 60;
            world.sendEntityStatus(this, PAIN);
        }
        return false;
    }

    @Override public void kill(ServerWorld world) { }
    @Override public void onStruckByLightning(ServerWorld world, LightningEntity lightning) { }
    @Override public boolean canHaveStatusEffect(StatusEffectInstance effect) { return false; }
    @Override public boolean cannotDespawn() { return true; }
    @Override public boolean canImmediatelyDespawn(double distanceSquared) { return false; }
    @Override public boolean canUsePortals(boolean allowVehicles) { return false; }
    @Override public boolean startRiding(Entity entity, boolean force) { return false; }
    @Override public boolean canBeLeashed() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean isPushedByFluids() { return false; }

    @Override
    public void tickInVoid() {
        if (home != null) {
            requestTeleport(home.getX() + 0.5, home.getY() + 1, home.getZ() + 0.5);
            setVelocity(0, 0, 0);
        }
    }

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        if (home != null) nbt.putLong("Home", home.asLong());
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        if (nbt.contains("Home")) home = BlockPos.fromLong(nbt.getLong("Home"));
    }
}
