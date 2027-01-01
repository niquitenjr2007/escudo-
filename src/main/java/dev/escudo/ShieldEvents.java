package dev.escudo;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Lógica del servidor: la esfera frena proyectiles, golpes y criaturas hostiles. */
@Mod.EventBusSubscriber(modid = EscudoMod.ID)
public final class ShieldEvents {
    private ShieldEvents() {}

    public static Vec3 center(Vec3 feet) { return feet.add(0, 1, 0); }

    /** Punto donde el segmento a-b ENTRA en la esfera, o null (salir nunca se bloquea). */
    static Vec3 entry(Vec3 a, Vec3 b, Vec3 center, double radius) {
        Vec3 d = b.subtract(a), m = a.subtract(center);
        double qa = d.lengthSqr();
        double qb = 2 * m.dot(d);
        double disc = qb * qb - 4 * qa * (m.lengthSqr() - radius * radius);
        if (qa < 1.0e-9 || disc < 0) return null;
        double t = (-qb - Math.sqrt(disc)) / (2 * qa);
        return t < 0 || t > 1 ? null : a.add(d.scale(t));
    }

    @SubscribeEvent
    public static void onTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.START || !(event.level instanceof ServerLevel level)) return;
        for (ServerPlayer player : level.players()) {
            ItemStack stack = EscudoItem.held(player);
            if (stack.isEmpty() || !player.isAlive() || player.isSpectator()) continue;
            int radius = EscudoItem.size(stack);
            Vec3 center = center(player.position());

            for (Projectile p : level.getEntitiesOfClass(Projectile.class,
                    player.getBoundingBox().inflate(radius + 8),
                    e -> e.isAlive() && e.getOwner() != player && !(e instanceof FishingHook))) {
                Vec3 velocity = p.getDeltaMovement();
                if (velocity.lengthSqr() < 0.01) continue;
                Vec3 hit = entry(p.position(), p.position().add(velocity), center, radius);
                if (hit == null) continue;
                impact(level, stack, hit);
                if (p instanceof ThrownTrident) { // no se destruye, cae fuera del escudo
                    Vec3 normal = hit.subtract(center).normalize();
                    p.setPos(hit.add(normal.scale(0.3)));
                    p.setDeltaMovement(normal.scale(0.15));
                    p.hurtMarked = true;
                } else {
                    p.discard();
                }
            }

            for (Mob mob : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(radius + 4),
                    m -> m.isAlive() && (m instanceof Enemy || m.getTarget() == player))) {
                Vec3 rel = mob.getBoundingBox().getCenter().subtract(center);
                if (rel.length() >= radius + mob.getBbWidth() / 2) continue;
                Vec3 push = rel.normalize().scale(0.45);
                mob.setDeltaMovement(push.x, Math.max(mob.getDeltaMovement().y, push.y * 0.5), push.z);
                mob.hurtMarked = true;
                mob.getNavigation().stop();
            }
        }
    }

    /** Golpes, explosiones y disparos que vengan desde fuera de la esfera. */
    @SubscribeEvent
    public static void onAttack(LivingAttackEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ItemStack stack = EscudoItem.held(player);
        Vec3 from = event.getSource().getSourcePosition();
        if (stack.isEmpty() || from == null) return;
        Entity attacker = event.getSource().getDirectEntity();
        if (attacker == player) return;
        if (attacker != null) from = attacker.getBoundingBox().getCenter();

        Vec3 hit = entry(from, player.getBoundingBox().getCenter(), center(player.position()), EscudoItem.size(stack));
        if (hit == null) return;
        event.setCanceled(true);
        CompoundTag tag = stack.getTag();
        if (player.level().getGameTime() - tag.getLong("HitTime") >= 10) impact(player.serverLevel(), stack, hit);
    }

    private static void impact(ServerLevel level, ItemStack stack, Vec3 point) {
        CompoundTag tag = stack.getOrCreateTag();
        tag.putLong("HitTime", level.getGameTime());
        tag.putDouble("HitX", point.x);
        tag.putDouble("HitY", point.y);
        tag.putDouble("HitZ", point.z);
        level.sendParticles(ParticleTypes.END_ROD, point.x, point.y, point.z, 12, 0.1, 0.1, 0.1, 0.08);
        level.playSound(null, point.x, point.y, point.z, SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.8f, 1.5f);
    }
}
