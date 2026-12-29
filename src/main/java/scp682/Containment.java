package scp682;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;

/** Первое появление, таймер клетки и выпуск. */
public final class Containment {
    public static final int CAGE_TICKS = 100 * 20;

    public static void tick(MinecraftServer server) {
        Scp682State state = Scp682State.get(server);
        if (state.captured) {
            tickCage(server, state);
        } else if (state.uuid == null && server.getTicks() % 100 == 0) {
            trySpawn(server.getOverworld(), state);
        }
    }

    private static void trySpawn(ServerWorld world, Scp682State state) {
        if (world.getPlayers().isEmpty()) return;
        ServerPlayerEntity player = world.getPlayers().get(0);
        double angle = world.random.nextDouble() * Math.PI * 2;
        double distance = 40 + world.random.nextInt(40);
        int x = (int) Math.floor(player.getX() + Math.cos(angle) * distance);
        int z = (int) Math.floor(player.getZ() + Math.sin(angle) * distance);
        if (!world.isChunkLoaded(x >> 4, z >> 4)) return;
        int y = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
        Scp682Entity entity = Scp682Mod.SCP682.create(world, SpawnReason.EVENT);
        if (entity == null) return;
        entity.refreshPositionAndAngles(x + 0.5, y, z + 0.5, world.random.nextFloat() * 360, 0);
        if (!world.isSpaceEmpty(entity)) return;
        entity.setHome(new BlockPos(x, y, z));
        state.uuid = entity.getUuid();
        state.markDirty();
        world.spawnEntity(entity);
    }

    public static void capture(Scp682Entity entity, PlayerEntity player, Hand hand) {
        MinecraftServer server = player.getServer();
        Scp682State state = Scp682State.get(server);
        if (state.captured || entity.isRemoved()) return;
        NbtCompound data = new NbtCompound();
        if (!entity.saveSelfNbt(data)) return;
        state.data = data;
        state.uuid = entity.getUuid();
        state.captured = true;
        state.captureId++;
        state.ticksLeft = CAGE_TICKS;
        state.holder = player.getUuid();
        remember(state, player);
        entity.discard();

        ItemStack filled = new ItemStack(Scp682Mod.FILLED_CAGE);
        NbtCompound tag = new NbtCompound();
        tag.putInt("capture", state.captureId);
        filled.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(tag));
        ItemStack empty = player.getStackInHand(hand);
        if (empty.getCount() == 1) {
            player.setStackInHand(hand, filled);
        } else {
            empty.decrement(1);
            player.getInventory().offerOrDrop(filled);
        }
    }

    /** true, если в этой клетке всё ещё сидит SCP-682. */
    public static boolean isActive(MinecraftServer server, ItemStack stack) {
        Scp682State state = Scp682State.get(server);
        NbtComponent component = stack.get(DataComponentTypes.CUSTOM_DATA);
        return state.captured && component != null && component.copyNbt().getInt("capture") == state.captureId;
    }

    public static boolean release(ServerWorld world, double x, double y, double z) {
        Scp682State state = Scp682State.get(world.getServer());
        if (!state.captured) return false;
        Entity entity = net.minecraft.entity.EntityType
                .loadEntityWithPassengers(state.data, world, SpawnReason.EVENT, e -> e);
        if (!(entity instanceof Scp682Entity scp)) return false;
        scp.refreshPositionAndAngles(x, y, z, scp.getYaw(), 0);
        scp.setVelocity(0, 0, 0);
        scp.setHome(BlockPos.ofFloored(x, y, z));
        scp.calmFor(100);
        state.captured = false;
        state.holder = null;
        state.markDirty();
        if (!world.spawnEntity(scp)) {
            state.captured = true;
            return false;
        }
        world.playSound(null, BlockPos.ofFloored(x, y, z), SoundEvents.BLOCK_ANVIL_DESTROY, SoundCategory.BLOCKS, 1f, 0.8f);
        return true;
    }

    private static void remember(Scp682State state, PlayerEntity player) {
        state.dimension = player.getWorld().getRegistryKey().getValue().toString();
        state.x = player.getX();
        state.y = player.getY();
        state.z = player.getZ();
        state.markDirty();
    }

    private static void tickCage(MinecraftServer server, Scp682State state) {
        ServerPlayerEntity holder = state.holder == null ? null : server.getPlayerManager().getPlayer(state.holder);
        ItemStack carried = null;
        if (holder != null && holder.isAlive()) {
            for (int i = 0; i < holder.getInventory().size(); i++) {
                ItemStack stack = holder.getInventory().getStack(i);
                if (stack.isOf(Scp682Mod.FILLED_CAGE) && isActive(server, stack)) carried = stack;
            }
            if (carried != null) remember(state, holder);
        }
        state.ticksLeft--;
        state.markDirty();
        if (state.ticksLeft > 0) {
            if (carried != null && state.ticksLeft % 20 == 0) {
                holder.sendMessage(Text.translatable("message.scp682.timer", state.ticksLeft / 20), true);
            }
            return;
        }
        ServerWorld world = server.getWorld(RegistryKey.of(RegistryKeys.WORLD, Identifier.of(state.dimension)));
        if (world == null) world = server.getOverworld();
        world.getChunk(BlockPos.ofFloored(state.x, state.y, state.z));
        if (release(world, state.x, state.y, state.z)) {
            if (carried != null) {
                carried.decrement(1);
                holder.sendMessage(Text.translatable("message.scp682.broke"), false);
            }
        } else {
            state.ticksLeft = 20;
        }
    }
}
