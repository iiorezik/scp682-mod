package scp682;

import net.minecraft.entity.Entity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.world.World;

public class FilledCageItem extends Item {
    public FilledCageItem(Settings settings) {
        super(settings);
    }

    @Override
    public ActionResult useOnBlock(ItemUsageContext context) {
        if (!(context.getWorld() instanceof ServerWorld world) || context.getPlayer() == null) return ActionResult.SUCCESS;
        ItemStack stack = context.getStack();
        if (!Containment.isActive(world.getServer(), stack)) return ActionResult.FAIL;
        BlockPos pos = context.getBlockPos().offset(context.getSide());
        double x = pos.getX() + 0.5, y = pos.getY(), z = pos.getZ() + 0.5;
        if (!world.isSpaceEmpty(new Box(x - 0.45, y, z - 0.45, x + 0.45, y + 1.2, z + 0.45))) return ActionResult.FAIL;
        if (!Containment.release(world, x, y, z)) return ActionResult.FAIL;
        stack.decrement(1);
        context.getPlayer().getInventory().offerOrDrop(new ItemStack(Scp682Mod.CAGE));
        return ActionResult.SUCCESS;
    }

    @Override
    public void inventoryTick(ItemStack stack, World world, Entity entity, int slot, boolean selected) {
        // старая клетка (рептилия уже вышла) исчезает
        if (world instanceof ServerWorld server && !Containment.isActive(server.getServer(), stack)) {
            stack.setCount(0);
        }
    }
}
