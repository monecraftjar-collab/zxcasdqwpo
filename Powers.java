package com.darger;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.entity.TntEntity;
import net.minecraft.entity.boss.WitherEntity;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.passive.WolfEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.WorldSavePath;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class Powers {
    private static final Gson GSON = new Gson();
    private static final Map<String, PlayerData> DATA = new HashMap<>();
    private static final Map<UUID, int[]> READY = new HashMap<>();
    private static final Map<UUID, Vec3d> LAST_POS = new HashMap<>();
    static final Map<UUID, Float> FALL = new HashMap<>();

    public static PlayerData data(ServerPlayerEntity p) {
        return DATA.computeIfAbsent(p.getUuidAsString(), k -> new PlayerData());
    }

    public static boolean awaken(ServerPlayerEntity p) {
        PlayerData d = data(p);
        if (d.awake) return false;
        d.awake = true;
        p.sendMessage(Text.literal("Сила Darger пробудилась! Z, X, Numpad 0").formatted(Formatting.DARK_PURPLE), false);
        return true;
    }

    static void add(ServerPlayerEntity p, Ability a, float amount) {
        PlayerData d = data(p);
        if (!d.awake || d.unlocked(a)) return;
        d.progress[a.ordinal()] += amount;
        if (d.unlocked(a)) {
            p.sendMessage(Text.literal("Открыта способность: " + a.title).formatted(Formatting.GOLD), false);
        }
    }

    public static void register() {
        ServerPlayNetworking.registerGlobalReceiver(Net.Action.ID, (payload, context) -> {
            ServerPlayerEntity p = context.player();
            if (!p.isAlive() || p.isSpectator()) return;
            switch (payload.type()) {
                case Net.CYCLE -> cycle(p);
                case Net.USE -> use(p);
                case Net.OPEN, Net.REFRESH -> sendState(p, payload.type() == Net.OPEN);
                default -> { }
            }
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) tick(server, p);
            if (server.getTicks() % 1200 == 0) save(server);
        });

        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, be) -> {
            if (player instanceof ServerPlayerEntity p) add(p, Ability.SERIOUS, 1);
        });

        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
            if (entity instanceof ServerPlayerEntity p && !blocked) add(p, Ability.INVULNERABLE, taken);
        });

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayerEntity dead) {
                WolfForm.revert(dead);
                FALL.remove(dead.getUuid());
            }
            if (source.getAttacker() instanceof ServerPlayerEntity p) {
                if (entity instanceof Monster) add(p, Ability.BREAK, 1);
                if (entity instanceof MobEntity && entity.getWorld().getRegistryKey() == World.NETHER) add(p, Ability.GAZE, 1);
                if (entity instanceof WitherEntity) add(p, Ability.BYE, 1);
            }
        });

        // Дракон не вызывает AFTER_DEATH, а взрыв TNT ловим по исчезновению сущности
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, world) -> {
            Entity.RemovalReason reason = entity.getRemovalReason();
            if (entity instanceof EnderDragonEntity && reason == Entity.RemovalReason.KILLED) {
                for (ServerPlayerEntity p : world.getPlayers()) add(p, Ability.BYE, 1);
            }
            if (entity instanceof TntEntity tnt && reason == Entity.RemovalReason.DISCARDED) {
                if (tnt.getOwner() instanceof ServerPlayerEntity p) {
                    add(p, Ability.TNT, 1);
                } else {
                    // редстоун, огонь: засчитываем игрокам рядом
                    for (ServerPlayerEntity p : world.getPlayers()) {
                        if (p.squaredDistanceTo(tnt) < 32 * 32) add(p, Ability.TNT, 1);
                    }
                }
            }
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            WolfForm.revert(handler.player);
            LAST_POS.remove(handler.player.getUuid());
            FALL.remove(handler.player.getUuid());
        });

        ServerLifecycleEvents.SERVER_STARTED.register(Powers::load);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            server.getPlayerManager().getPlayerList().forEach(WolfForm::revert);
            save(server);
        });
    }

    private static void tick(MinecraftServer server, ServerPlayerEntity p) {
        PlayerData d = data(p);
        if (!d.awake || !p.isAlive()) return;
        UUID id = p.getUuid();

        Vec3d pos = p.getPos();
        Vec3d last = LAST_POS.put(id, pos);
        if (last != null && p.getWorld().getRegistryKey() == World.NETHER
                && p.isOnGround() && !p.hasVehicle()) {
            double step = Math.hypot(pos.x - last.x, pos.z - last.z);
            if (step < 2) add(p, Ability.TELEPORT, (float) step);
        }

        float fall = Math.max(FALL.getOrDefault(id, 0f), p.fallDistance);
        if (p.isOnGround() || p.isTouchingWater()) {
            if (fall >= 15) add(p, Ability.FLIGHT, 1);
            fall = 0;
        }
        FALL.put(id, fall);

        if (server.getTicks() % 20 == 0 && !d.unlocked(Ability.WOLF)) {
            for (WolfEntity w : p.getWorld().getEntitiesByClass(WolfEntity.class,
                    p.getBoundingBox().expand(16), w -> w.isTamed() && w.isOwner(p))) {
                if (d.wolves.add(w.getUuidAsString())) add(p, Ability.WOLF, 1);
            }
        }

        WolfForm.tick(p);

        if (!p.isCreative() && !p.isSpectator() && d.unlocked(Ability.FLIGHT)) {
            boolean can = !WolfForm.active(p);
            if (p.getAbilities().allowFlying != can) {
                p.getAbilities().allowFlying = can;
                if (!can) p.getAbilities().flying = false;
                p.sendAbilitiesUpdate();
            }
        }
    }

    private static boolean available(ServerPlayerEntity p, Ability a) {
        if (!data(p).unlocked(a)) return false;
        return !WolfForm.active(p) || a == Ability.PUNCH || a == Ability.BREAK;
    }

    private static void cycle(ServerPlayerEntity p) {
        PlayerData d = data(p);
        if (!d.awake) return;
        Ability[] all = Ability.values();
        for (int i = 1; i <= all.length; i++) {
            Ability a = all[(d.selected + i) % all.length];
            if (available(p, a)) {
                d.selected = a.ordinal();
                p.sendMessage(Text.literal("Способность: " + a.title).formatted(Formatting.AQUA), true);
                return;
            }
        }
    }

    private static void use(ServerPlayerEntity p) {
        PlayerData d = data(p);
        if (!d.awake) return;
        // Shift+X в облике волка возвращает человеческий облик
        if (WolfForm.active(p) && p.isSneaking()) {
            WolfForm.revert(p);
            return;
        }
        Ability a = Ability.values()[d.selected];
        if (!available(p, a)) return;
        if (a == Ability.FLIGHT) {
            p.sendMessage(Text.literal("Пассивная: двойной прыжок для полета"), true);
            return;
        }
        int now = p.getServer().getTicks();
        int[] ready = READY.computeIfAbsent(p.getUuid(), k -> new int[Ability.values().length]);
        int left = ready[a.ordinal()] - now;
        if (left > 0) {
            p.sendMessage(Text.literal(a.title + ": перезарядка " + (left + 19) / 20 + " с").formatted(Formatting.RED), true);
            return;
        }
        if (Actions.run(p, a)) ready[a.ordinal()] = now + a.cooldown * 20;
    }

    private static void sendState(ServerPlayerEntity p, boolean open) {
        PlayerData d = data(p);
        int[] progress = new int[d.progress.length];
        for (int i = 0; i < progress.length; i++) progress[i] = (int) d.progress[i];
        ServerPlayNetworking.send(p, new Net.State(open, d.awake, d.selected, progress));
    }

    private static Path file(MinecraftServer server) {
        return server.getSavePath(WorldSavePath.ROOT).resolve("darger.json");
    }

    private static void load(MinecraftServer server) {
        DATA.clear();
        READY.clear();
        LAST_POS.clear();
        FALL.clear();
        try {
            if (Files.exists(file(server))) {
                Map<String, PlayerData> read = GSON.fromJson(Files.readString(file(server)),
                        new TypeToken<Map<String, PlayerData>>() { }.getType());
                if (read != null) DATA.putAll(read);
            }
        } catch (IOException e) {
            throw new RuntimeException("Darger: не удалось прочитать darger.json", e);
        }
    }

    private static void save(MinecraftServer server) {
        try {
            Files.writeString(file(server), GSON.toJson(DATA));
        } catch (IOException e) {
            System.err.println("Darger: не удалось сохранить данные: " + e);
        }
    }
}
