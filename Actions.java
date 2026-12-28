package com.darger;

import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.TntEntity;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.entity.boss.dragon.EnderDragonPart;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

public final class Actions {
    public static boolean run(ServerPlayerEntity p, Ability a) {
        ServerWorld world = p.getServerWorld();
        return switch (a) {
            case PUNCH -> punch(p, world, 14f);
            case BREAK -> breakPunch(p, world);
            case TELEPORT -> teleport(p, world);
            case INVULNERABLE -> invulnerable(p);
            case SERIOUS -> serious(p, world);
            case GAZE -> gaze(p, world);
            case WOLF -> WolfForm.toggle(p);
            case BYE -> bye(p, world);
            case TNT -> tnt(p, world);
            case FLIGHT -> false;
        };
    }

    /** Живая цель на линии взгляда, не сквозь стены. */
    private static LivingEntity target(ServerPlayerEntity p, double range) {
        Vec3d start = p.getEyePos();
        Vec3d dir = p.getRotationVec(1f);
        HitResult wall = p.raycast(range, 1f, false);
        double max = wall.getType() == HitResult.Type.MISS ? range : wall.getPos().distanceTo(start);
        Box box = p.getBoundingBox().stretch(dir.multiply(max)).expand(1);
        EntityHitResult hit = ProjectileUtil.raycast(p, start, start.add(dir.multiply(max)), box,
                e -> e.isAlive() && e.canHit() && !e.isSpectator() && !WolfForm.isForm(e)
                        && (e instanceof LivingEntity || e instanceof EnderDragonPart),
                max * max);
        if (hit == null) return null;
        Entity e = hit.getEntity();
        if (e instanceof EnderDragonPart part) return part.owner;
        return (LivingEntity) e;
    }

    private static boolean punch(ServerPlayerEntity p, ServerWorld world, float damage) {
        LivingEntity t = target(p, 5);
        if (t == null) return false;
        t.damage(world, p.getDamageSources().playerAttack(p), damage);
        t.takeKnockback(1.5, p.getX() - t.getX(), p.getZ() - t.getZ());
        t.velocityModified = true;
        world.spawnParticles(ParticleTypes.CRIT, t.getX(), t.getBodyY(0.5), t.getZ(), 20, 0.3, 0.3, 0.3, 0.2);
        sound(p, world);
        return true;
    }

    private static boolean breakPunch(ServerPlayerEntity p, ServerWorld world) {
        if (target(p, 5) != null) return punch(p, world, 10f);
        if (!(p.raycast(5, 1f, false) instanceof BlockHitResult hit) || hit.getType() == HitResult.Type.MISS) return false;
        BlockPos c = hit.getBlockPos();
        for (BlockPos pos : BlockPos.iterate(c.add(-1, -1, -1), c.add(1, 1, 1))) {
            BlockState state = world.getBlockState(pos);
            float hardness = state.getHardness(world, pos);
            if (!state.isAir() && hardness >= 0 && hardness < 50 && p.canModifyBlocks()
                    && world.canPlayerModifyAt(p, pos)) {
                world.breakBlock(pos, true, p);
            }
        }
        sound(p, world);
        return true;
    }

    private static boolean teleport(ServerPlayerEntity p, ServerWorld world) {
        Vec3d dir = p.getRotationVec(1f);
        double max = p.raycast(20, 1f, false).getPos().distanceTo(p.getEyePos());
        for (double d = max; d > 1; d -= 0.5) {
            Vec3d to = p.getPos().add(dir.multiply(d));
            if (world.isSpaceEmpty(p, p.getBoundingBox().offset(to.subtract(p.getPos())))) {
                p.requestTeleport(to.x, to.y, to.z);
                p.fallDistance = 0;
                Powers.FALL.remove(p.getUuid());
                world.spawnParticles(ParticleTypes.PORTAL, to.x, to.y + 1, to.z, 40, 0.4, 0.8, 0.4, 0.1);
                return true;
            }
        }
        return false;
    }

    private static boolean invulnerable(ServerPlayerEntity p) {
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 160, 4));
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.FIRE_RESISTANCE, 160, 0));
        p.sendMessage(Text.literal("Неуязвимость на 8 секунд"), true);
        return true;
    }

    private static boolean serious(ServerPlayerEntity p, ServerWorld world) {
        Vec3d eye = p.getEyePos();
        Vec3d dir = p.getRotationVec(1f);
        for (LivingEntity t : world.getEntitiesByClass(LivingEntity.class, p.getBoundingBox().expand(20),
                e -> e != p && e.isAlive() && !WolfForm.isForm(e)
                        && !(e instanceof TameableEntity pet && pet.isOwner(p)))) {
            Vec3d to = t.getBoundingBox().getCenter().subtract(eye);
            if (to.length() <= 20 && to.normalize().dotProduct(dir) > 0.8) {
                t.damage(world, p.getDamageSources().playerAttack(p), 60f);
                t.takeKnockback(3, -dir.x, -dir.z);
                t.velocityModified = true;
            }
        }
        for (int i = 3; i <= 18; i += 5) {
            Vec3d v = eye.add(dir.multiply(i));
            world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, v.x, v.y, v.z, 1, 0, 0, 0, 0);
        }
        sound(p, world);
        return true;
    }

    private static boolean gaze(ServerPlayerEntity p, ServerWorld world) {
        Vec3d eye = p.getEyePos();
        Vec3d dir = p.getRotationVec(1f);
        LivingEntity t = target(p, 30);
        double length = t != null ? eye.distanceTo(t.getPos()) : 30;
        for (double i = 1; i < length; i += 0.5) {
            Vec3d v = eye.add(dir.multiply(i));
            world.spawnParticles(ParticleTypes.FLAME, v.x, v.y - 0.1, v.z, 1, 0, 0, 0, 0);
        }
        if (t != null) {
            t.setOnFireFor(8);
            t.damage(world, p.getDamageSources().playerAttack(p), 12f);
        }
        return true;
    }

    private static boolean bye(ServerPlayerEntity p, ServerWorld world) {
        LivingEntity t = target(p, 64);
        if (t == null || t instanceof PlayerEntity) return false;
        p.getServer().getPlayerManager().broadcast(
                Text.literal("<" + p.getName().getString() + "> bye bye"), false);
        world.spawnParticles(ParticleTypes.POOF, t.getX(), t.getBodyY(0.5), t.getZ(), 40, 0.5, 0.5, 0.5, 0.05);
        // kill() у дракона корректно завершает битву и открывает портал
        if (t instanceof EnderDragonEntity) t.kill(world);
        else t.discard();
        return true;
    }

    private static boolean tnt(ServerPlayerEntity p, ServerWorld world) {
        Vec3d c = p.raycast(30, 1f, false).getPos();
        for (int i = 0; i < 8; i++) {
            double angle = Math.PI * 2 * i / 8;
            TntEntity tnt = new TntEntity(world, c.x + Math.cos(angle) * 3, c.y + 4, c.z + Math.sin(angle) * 3, p);
            tnt.setFuse(30 + i * 3);
            world.spawnEntity(tnt);
        }
        return true;
    }

    private static void sound(ServerPlayerEntity p, ServerWorld world) {
        world.playSound(null, p.getBlockPos(), SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, SoundCategory.PLAYERS, 1f, 0.6f);
    }
}
