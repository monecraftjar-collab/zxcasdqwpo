package com.darger;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.passive.WolfEntity;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Игрок становится невидимым и маленьким, а его позицию повторяет модель волка. */
public final class WolfForm {
    private static final Map<UUID, WolfEntity> FORMS = new HashMap<>();
    private static final String TAG = "darger_form";

    public static boolean active(ServerPlayerEntity p) {
        return FORMS.containsKey(p.getUuid());
    }

    public static boolean isForm(Entity e) {
        return e.getCommandTags().contains(TAG);
    }

    public static boolean toggle(ServerPlayerEntity p) {
        if (active(p)) {
            revert(p);
            return true;
        }
        WolfEntity wolf = spawn(p);
        if (wolf == null) return false;
        FORMS.put(p.getUuid(), wolf);
        scale(p, 0.5);
        effects(p);
        return true;
    }

    private static WolfEntity spawn(ServerPlayerEntity p) {
        WolfEntity wolf = EntityType.WOLF.create(p.getServerWorld(), SpawnReason.TRIGGERED);
        if (wolf == null) return null;
        wolf.setAiDisabled(true);
        wolf.setInvulnerable(true);
        wolf.setSilent(true);
        wolf.setNoGravity(true);
        wolf.noClip = true;
        wolf.addCommandTag(TAG);
        wolf.refreshPositionAndAngles(p.getX(), p.getY(), p.getZ(), p.getYaw(), 0);
        p.getServerWorld().spawnEntity(wolf);
        return wolf;
    }

    private static void effects(ServerPlayerEntity p) {
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.INVISIBILITY, 40, 0, false, false));
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 40, 1, false, false));
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.JUMP_BOOST, 40, 1, false, false));
    }

    public static void tick(ServerPlayerEntity p) {
        WolfEntity wolf = FORMS.get(p.getUuid());
        if (wolf == null) return;
        if (wolf.isRemoved() || wolf.getWorld() != p.getWorld()) {
            wolf.discard();
            wolf = spawn(p);
            if (wolf == null) {
                revert(p);
                return;
            }
            FORMS.put(p.getUuid(), wolf);
        }
        wolf.refreshPositionAndAngles(p.getX(), p.getY(), p.getZ(), p.getYaw(), 0);
        wolf.setBodyYaw(p.getYaw());
        wolf.setHeadYaw(p.getYaw());
        if (p.age % 20 == 0) effects(p);
    }

    public static void revert(ServerPlayerEntity p) {
        WolfEntity wolf = FORMS.remove(p.getUuid());
        if (wolf == null) return;
        wolf.discard();
        scale(p, 1.0);
        p.removeStatusEffect(StatusEffects.INVISIBILITY);
        p.removeStatusEffect(StatusEffects.SPEED);
        p.removeStatusEffect(StatusEffects.JUMP_BOOST);
    }

    private static void scale(ServerPlayerEntity p, double value) {
        EntityAttributeInstance attr = p.getAttributeInstance(EntityAttributes.SCALE);
        if (attr != null) attr.setBaseValue(value);
    }
}
