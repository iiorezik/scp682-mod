package scp682;

import java.util.UUID;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.PersistentState;

/** Одно состояние на весь мир: кто настоящий SCP-682 и где он. */
public class Scp682State extends PersistentState {
    public UUID uuid;
    public boolean captured;
    public int captureId;
    public int ticksLeft;
    public UUID holder;
    public NbtCompound data = new NbtCompound();
    public String dimension = "minecraft:overworld";
    public double x, y, z;

    private static final Type<Scp682State> TYPE = new Type<>(Scp682State::new, Scp682State::read, null);

    public static Scp682State get(MinecraftServer server) {
        return server.getOverworld().getPersistentStateManager().getOrCreate(TYPE, "scp682");
    }

    private static Scp682State read(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
        Scp682State s = new Scp682State();
        if (nbt.containsUuid("uuid")) s.uuid = nbt.getUuid("uuid");
        if (nbt.containsUuid("holder")) s.holder = nbt.getUuid("holder");
        s.captured = nbt.getBoolean("captured");
        s.captureId = nbt.getInt("captureId");
        s.ticksLeft = nbt.getInt("ticksLeft");
        s.data = nbt.getCompound("data");
        s.dimension = nbt.getString("dimension");
        s.x = nbt.getDouble("x");
        s.y = nbt.getDouble("y");
        s.z = nbt.getDouble("z");
        return s;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
        if (uuid != null) nbt.putUuid("uuid", uuid);
        if (holder != null) nbt.putUuid("holder", holder);
        nbt.putBoolean("captured", captured);
        nbt.putInt("captureId", captureId);
        nbt.putInt("ticksLeft", ticksLeft);
        nbt.put("data", data);
        nbt.putString("dimension", dimension);
        nbt.putDouble("x", x);
        nbt.putDouble("y", y);
        nbt.putDouble("z", z);
        return nbt;
    }
}
