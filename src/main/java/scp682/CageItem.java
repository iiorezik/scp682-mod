package scp682;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;

public class CageItem extends Item {
    public CageItem(Settings settings) {
        super(settings);
    }

    @Override
    public ActionResult useOnEntity(ItemStack stack, PlayerEntity user, LivingEntity entity, Hand hand) {
        if (!(entity instanceof Scp682Entity scp)) return ActionResult.PASS;
        if (!user.getWorld().isClient) {
            stack.decrement(1);
            Containment.capture(scp, user);
        }
        return ActionResult.SUCCESS;
    }
}
