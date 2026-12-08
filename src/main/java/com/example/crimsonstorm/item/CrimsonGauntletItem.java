package com.example.crimsonstorm.item;

import com.example.crimsonstorm.CrimsonStormMod;
import com.example.crimsonstorm.network.LightningBurstPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;

public class CrimsonGauntletItem extends Item {

    private static class DelayedStrike {
        final ServerWorld world;
        final ServerPlayerEntity attacker;
        final Vec3d pos;
        int ticksLeft;
        final float radius;
        final float damage;

        DelayedStrike(ServerWorld world, ServerPlayerEntity attacker, Vec3d pos, int ticksLeft, float radius, float damage) {
            this.world = world;
            this.attacker = attacker;
            this.pos = pos;
            this.ticksLeft = ticksLeft;
            this.radius = radius;
            this.damage = damage;
        }
    }

    private static final List<DelayedStrike> DELAYED_STRIKES = new ArrayList<>();

    public CrimsonGauntletItem(Settings settings) {
        super(settings);
    }

    @Override
    public boolean hasGlint(ItemStack stack) {
        return true;
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        tooltip.add(Text.translatable("tooltip.crimsonstorm.crimson_gauntlet.line1").formatted(Formatting.DARK_RED, Formatting.BOLD));
        tooltip.add(Text.translatable("tooltip.crimsonstorm.crimson_gauntlet.line2").formatted(Formatting.RED));
        tooltip.add(Text.translatable("tooltip.crimsonstorm.crimson_gauntlet.line3").formatted(Formatting.RED));
        tooltip.add(Text.translatable("tooltip.crimsonstorm.crimson_gauntlet.line4").formatted(Formatting.GOLD));
        tooltip.add(Text.translatable("tooltip.crimsonstorm.crimson_gauntlet.line5").formatted(Formatting.DARK_PURPLE));
    }

    @Override
    public boolean postHit(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (!attacker.getWorld().isClient && attacker.getWorld() instanceof ServerWorld serverWorld) {
            Vec3d handPos = getHandOrigin(attacker);
            Vec3d targetCenter = target.getPos().add(0, target.getHeight() * 0.55, 0);

            broadcastBurst(serverWorld, handPos, targetCenter, 0, 0.95f);
            playLayeredLightningSound(serverWorld, target.getPos(), 0.8f, 1.55f);
        }
        return super.postHit(stack, target, attacker);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);

        if (!world.isClient && world instanceof ServerWorld serverWorld) {
            Vec3d handPos = getHandOrigin(user);
            Vec3d eyePos = user.getEyePos();
            Vec3d lookVec = user.getRotationVec(1.0f).normalize();

            if (user.isSneaking()) {
                // Shift + ПКМ: Чёрно-Багровая Молния Суда (как финальный удар на видео)
                double reach = 8.5;
                Vec3d endPos = eyePos.add(lookVec.multiply(reach));

                Box area = new Box(eyePos, endPos).expand(2.8);
                List<LivingEntity> targets = serverWorld.getEntitiesByClass(
                        LivingEntity.class,
                        area,
                        entity -> entity != user && entity.isAlive()
                );

                for (LivingEntity target : targets) {
                    target.damage(world.getDamageSources().playerAttack(user), 18.0f);
                    Vec3d knock = lookVec.multiply(2.45).add(0, 0.75, 0);
                    target.addVelocity(knock.x, knock.y, knock.z);
                    target.velocityModified = true;
                    target.setOnFireFor(4);
                    target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, 2));

                    Vec3d tCenter = target.getPos().add(0, target.getHeight() * 0.5, 0);
                    broadcastBurst(serverWorld, handPos, tCenter, 1, 1.85f);
                }

                if (targets.isEmpty()) {
                    broadcastBurst(serverWorld, handPos, endPos, 1, 1.7f);
                }

                playHeavyJudgmentSound(serverWorld, user.getPos());
                user.getItemCooldownManager().set(this, 26);
            } else {
                // ПКМ: Алый Рывок + цепной разряд
                Vec3d dash = lookVec.multiply(1.65).add(0, 0.25, 0);
                user.addVelocity(dash.x, dash.y, dash.z);
                user.velocityModified = true;
                user.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 18, 3, false, false));
                user.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 35, 1, false, false));

                Vec3d endPos = eyePos.add(lookVec.multiply(10.0));
                Box lineBox = new Box(eyePos, endPos).expand(1.75);
                List<LivingEntity> targets = serverWorld.getEntitiesByClass(
                        LivingEntity.class,
                        lineBox,
                        entity -> entity != user && entity.isAlive()
                );

                for (LivingEntity target : targets) {
                    target.damage(world.getDamageSources().playerAttack(user), 10.0f);
                    Vec3d push = lookVec.multiply(1.15).add(0, 0.32, 0);
                    target.addVelocity(push.x, push.y, push.z);
                    target.velocityModified = true;
                    broadcastBurst(serverWorld, handPos, target.getPos().add(0, target.getHeight() * 0.5, 0), 0, 1.3f);
                }

                broadcastBurst(serverWorld, handPos, endPos, 0, 1.25f);
                playLayeredLightningSound(serverWorld, user.getPos(), 1.1f, 1.35f);
                user.getItemCooldownManager().set(this, 12);
            }
        }

        return TypedActionResult.success(stack, world.isClient());
    }

    public static void triggerCrimsonNova(ServerWorld world, ServerPlayerEntity player) {
        if (player.getItemCooldownManager().isCoolingDown(CrimsonStormMod.CRIMSON_GAUNTLET)) {
            return;
        }

        Vec3d center = player.getPos().add(0, 1.0, 0);
        double radius = 8.5;

        Box box = new Box(center.subtract(radius), center.add(radius));
        List<Entity> targets = world.getOtherEntities(player, box, e -> e instanceof LivingEntity le && le.isAlive());

        for (Entity e : targets) {
            LivingEntity living = (LivingEntity) e;
            living.damage(world.getDamageSources().playerAttack(player), 14.0f);
            Vec3d away = living.getPos().subtract(player.getPos()).normalize().multiply(1.9).add(0, 0.65, 0);
            living.addVelocity(away.x, away.y, away.z);
            living.velocityModified = true;

            broadcastBurst(world, center, living.getPos().add(0, living.getHeight() * 0.5, 0), 1, 1.5f);
        }

        playHeavyJudgmentSound(world, center);
        world.playSound(null, player.getBlockPos(), SoundEvents.ENTITY_WARDEN_SONIC_BOOM,
                SoundCategory.PLAYERS, 0.85f, 1.35f);

        broadcastBurst(world, center, center.add(0, 0.25, 0), 2, 1.85f);
        player.getItemCooldownManager().set(CrimsonStormMod.CRIMSON_GAUNTLET, 40);
    }

    public static void triggerCrimsonFlashStep(ServerWorld world, ServerPlayerEntity player) {
        if (player.getItemCooldownManager().isCoolingDown(CrimsonStormMod.CRIMSON_GAUNTLET)) {
            return;
        }

        Vec3d startPos = player.getPos().add(0, 1.0, 0);
        Vec3d eyePos = player.getEyePos();
        Vec3d lookVec = player.getRotationVec(1.0f).normalize();
        double maxDist = 16.0;

        Box searchBox = new Box(eyePos, eyePos.add(lookVec.multiply(maxDist))).expand(3.5);
        LivingEntity target = world.getEntitiesByClass(
                LivingEntity.class,
                searchBox,
                e -> e != player && e.isAlive()
        ).stream().min(Comparator.comparingDouble(e -> e.squaredDistanceTo(player))).orElse(null);

        Vec3d destPos;
        if (target != null) {
            Vec3d behind = target.getPos().subtract(lookVec.multiply(1.6));
            destPos = behind;
            target.damage(world.getDamageSources().playerAttack(player), 16.0f);
            target.addVelocity(0, 0.55, 0);
            target.velocityModified = true;
            broadcastBurst(world, target.getPos().add(0, 8.5, 0), target.getPos().add(0, 0.3, 0), 1, 1.9f);
        } else {
            HitResult hit = world.raycast(new RaycastContext(
                    eyePos,
                    eyePos.add(lookVec.multiply(maxDist)),
                    RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE,
                    player
            ));
            destPos = hit.getPos().subtract(lookVec.multiply(0.8));
        }

        player.teleport(world, destPos.x, destPos.y, destPos.z, player.getYaw(), player.getPitch());
        player.fallDistance = 0;

        world.playSound(null, player.getBlockPos(), SoundEvents.ENTITY_ENDERMAN_TELEPORT,
                SoundCategory.PLAYERS, 1.2f, 0.75f);
        playLayeredLightningSound(world, destPos, 1.2f, 1.6f);

        broadcastBurst(world, startPos, destPos.add(0, 1.0, 0), 3, 1.6f);
        player.getItemCooldownManager().set(CrimsonStormMod.CRIMSON_GAUNTLET, 30);
    }

    public static void triggerCrimsonCataclysm(ServerWorld world, ServerPlayerEntity player) {
        if (player.getItemCooldownManager().isCoolingDown(CrimsonStormMod.CRIMSON_GAUNTLET)) {
            return;
        }

        Vec3d eyePos = player.getEyePos();
        Vec3d lookVec = player.getRotationVec(1.0f).normalize();
        HitResult hit = world.raycast(new RaycastContext(
                eyePos,
                eyePos.add(lookVec.multiply(22.0)),
                RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE,
                player
        ));
        Vec3d center = hit.getPos();

        for (int i = 0; i < 5; i++) {
            double angle = (Math.PI * 2 * i) / 4.0;
            Vec3d offset = (i == 4)
                    ? Vec3d.ZERO
                    : new Vec3d(Math.cos(angle) * 3.5, 0, Math.sin(angle) * 3.5);
            Vec3d strikePos = center.add(offset);
            DELAYED_STRIKES.add(new DelayedStrike(
                    world,
                    player,
                    strikePos,
                    i * 4,
                    i == 4 ? 6.5f : 3.5f,
                    i == 4 ? 22.0f : 11.0f
            ));
        }

        world.playSound(null, player.getBlockPos(), SoundEvents.ENTITY_WITHER_SPAWN,
                SoundCategory.PLAYERS, 0.75f, 1.45f);
        player.getItemCooldownManager().set(CrimsonStormMod.CRIMSON_GAUNTLET, 65);
    }

    public static void tickDelayedEffects(MinecraftServer server) {
        Iterator<DelayedStrike> it = DELAYED_STRIKES.iterator();
        while (it.hasNext()) {
            DelayedStrike strike = it.next();
            if (strike.ticksLeft > 0) {
                strike.ticksLeft--;
                continue;
            }

            Vec3d skyStart = strike.pos.add((Math.random() - 0.5) * 3.0, 15.0, (Math.random() - 0.5) * 3.0);
            broadcastBurst(strike.world, skyStart, strike.pos, 4, strike.radius > 5.0f ? 2.15f : 1.45f);

            Box box = new Box(
                    strike.pos.subtract(strike.radius, 2.0, strike.radius),
                    strike.pos.add(strike.radius, 4.0, strike.radius)
            );
            List<LivingEntity> targets = strike.world.getEntitiesByClass(
                    LivingEntity.class,
                    box,
                    e -> e != strike.attacker && e.isAlive()
            );

            for (LivingEntity target : targets) {
                if (strike.attacker != null && strike.attacker.isAlive()) {
                    target.damage(strike.world.getDamageSources().playerAttack(strike.attacker), strike.damage);
                } else {
                    target.damage(strike.world.getDamageSources().lightningBolt(), strike.damage);
                }
                Vec3d away = target.getPos().subtract(strike.pos);
                if (away.lengthSquared() < 0.01) away = new Vec3d(0, 1, 0);
                away = away.normalize().multiply(1.4).add(0, 0.75, 0);
                target.addVelocity(away.x, away.y, away.z);
                target.velocityModified = true;
                target.setOnFireFor(4);
            }

            playHeavyJudgmentSound(strike.world, strike.pos);
            it.remove();
        }
    }

    private static Vec3d getHandOrigin(LivingEntity entity) {
        Vec3d look = entity.getRotationVec(1.0f).normalize();
        Vec3d right = look.crossProduct(new Vec3d(0, 1, 0));
        if (right.lengthSquared() < 1e-4) {
            right = new Vec3d(1, 0, 0);
        } else {
            right = right.normalize();
        }
        return entity.getEyePos().add(look.multiply(0.55)).add(right.multiply(0.32)).subtract(0, 0.25, 0);
    }

    private static void playLayeredLightningSound(ServerWorld world, Vec3d pos, float volume, float pitch) {
        world.playSound(null, pos.x, pos.y, pos.z, SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER,
                SoundCategory.PLAYERS, volume, pitch);
        world.playSound(null, pos.x, pos.y, pos.z, SoundEvents.BLOCK_RESPAWN_ANCHOR_DEPLETE.value(),
                SoundCategory.PLAYERS, volume * 0.85f, pitch * 1.15f);
        world.playSound(null, pos.x, pos.y, pos.z, SoundEvents.ITEM_TRIDENT_THUNDER.value(),
                SoundCategory.PLAYERS, volume * 0.9f, pitch * 0.95f);
    }

    private static void playHeavyJudgmentSound(ServerWorld world, Vec3d pos) {
        world.playSound(null, pos.x, pos.y, pos.z, SoundEvents.ENTITY_LIGHTNING_BOLT_IMPACT,
                SoundCategory.PLAYERS, 1.5f, 0.65f);
        world.playSound(null, pos.x, pos.y, pos.z, SoundEvents.ENTITY_GENERIC_EXPLODE.value(),
                SoundCategory.PLAYERS, 0.95f, 1.25f);
        world.playSound(null, pos.x, pos.y, pos.z, SoundEvents.ITEM_TRIDENT_THUNDER.value(),
                SoundCategory.PLAYERS, 1.3f, 0.7f);
        world.playSound(null, pos.x, pos.y, pos.z, SoundEvents.BLOCK_BEACON_DEACTIVATE,
                SoundCategory.PLAYERS, 1.1f, 0.55f);
    }

    private static void broadcastBurst(ServerWorld world, Vec3d start, Vec3d end, int mode, float intensity) {
        LightningBurstPayload payload = new LightningBurstPayload(start, end, mode, intensity);
        for (ServerPlayerEntity p : world.getPlayers()) {
            if (p.squaredDistanceTo(start) <= 140 * 140) {
                ServerPlayNetworking.send(p, payload);
            }
        }
    }
}
