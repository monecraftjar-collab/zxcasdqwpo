package com.darger;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.world.World;

public class MysteryItem extends Item {
    public MysteryItem(Settings settings) {
        super(settings);
    }

    @Override
    public ActionResult use(World world, PlayerEntity user, Hand hand) {
        if (user instanceof ServerPlayerEntity player && Powers.awaken(player)) {
            user.getStackInHand(hand).decrementUnlessCreative(1, user);
        }
        return ActionResult.SUCCESS;
    }
}
