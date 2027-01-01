package dev.escudo;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Esfera translúcida con rejilla luminosa, ondas de impacto y animación de aparición. */
@Mod.EventBusSubscriber(modid = EscudoMod.ID, value = Dist.CLIENT)
public final class ShieldRenderer {
    private static final int U = 40, V = 20;
    private static final float RED = 0.65f, GREEN = 0.30f, BLUE = 1.0f;
    private static final Map<UUID, Anim> ANIMS = new HashMap<>();

    private static final class Anim {
        float progress, previous;
        int radius = 3;
    }

    private ShieldRenderer() {}

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var level = Minecraft.getInstance().level;
        if (level == null) {
            ANIMS.clear();
            return;
        }
        for (Player player : level.players()) {
            ItemStack stack = EscudoItem.held(player);
            Anim a = ANIMS.computeIfAbsent(player.getUUID(), k -> new Anim());
            a.previous = a.progress;
            a.progress = Math.max(0, Math.min(1, a.progress + (stack.isEmpty() ? -0.1f : 0.1f)));
            if (!stack.isEmpty()) a.radius = EscudoItem.size(stack);
        }
    }

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent event) {
        var level = Minecraft.getInstance().level;
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || level == null) return;
        float partial = event.getPartialTick();
        Vec3 camera = event.getCamera().getPosition();
        Matrix4f matrix = event.getPoseStack().last().pose();

        RenderSystem.enableBlend();
        RenderSystem.enableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        for (Player player : level.players()) {
            Anim a = ANIMS.get(player.getUUID());
            if (a == null) continue;
            float progress = a.previous + (a.progress - a.previous) * partial;
            if (progress <= 0) continue;
            float eased = 1 - (1 - progress) * (1 - progress);
            double radius = a.radius * (0.25 + 0.75 * eased);
            Vec3 center = ShieldEvents.center(player.getPosition(partial));

            ItemStack stack = EscudoItem.held(player);
            CompoundTag tag = stack.getTag();
            Vec3 hit = null;
            float age = 0;
            if (tag != null && tag.contains("HitTime")) {
                age = level.getGameTime() - tag.getLong("HitTime") + partial;
                if (age >= 0 && age < 15) hit = new Vec3(tag.getDouble("HitX"), tag.getDouble("HitY"), tag.getDouble("HitZ"));
            }

            BufferBuilder buf = Tesselator.getInstance().getBuilder();
            RenderSystem.defaultBlendFunc();
            buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            for (int i = 0; i < U; i++) {
                for (int j = 0; j < V; j++) {
                    vertex(buf, matrix, center, camera, radius, i, j, 0.30f * eased, hit, age);
                    vertex(buf, matrix, center, camera, radius, i + 1, j, 0.30f * eased, hit, age);
                    vertex(buf, matrix, center, camera, radius, i + 1, j + 1, 0.30f * eased, hit, age);
                    vertex(buf, matrix, center, camera, radius, i, j + 1, 0.30f * eased, hit, age);
                }
            }
            Tesselator.getInstance().end();

            RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            buf.begin(VertexFormat.Mode.DEBUG_LINES, DefaultVertexFormat.POSITION_COLOR);
            for (int i = 0; i < U; i += 4) {
                for (int j = 0; j < V; j++) {
                    vertex(buf, matrix, center, camera, radius, i, j, 0.7f * eased, hit, age);
                    vertex(buf, matrix, center, camera, radius, i, j + 1, 0.7f * eased, hit, age);
                }
            }
            for (int j = 4; j < V; j += 4) {
                for (int i = 0; i < U; i++) {
                    vertex(buf, matrix, center, camera, radius, i, j, 0.7f * eased, hit, age);
                    vertex(buf, matrix, center, camera, radius, i + 1, j, 0.7f * eased, hit, age);
                }
            }
            Tesselator.getInstance().end();
        }

        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    private static void vertex(BufferBuilder buf, Matrix4f matrix, Vec3 center, Vec3 camera, double radius,
                               int i, int j, float alpha, Vec3 hit, float age) {
        double theta = Math.PI * 2 * i / U, phi = Math.PI * j / V - Math.PI / 2;
        Vec3 world = center.add(Math.cos(phi) * Math.cos(theta) * radius, Math.sin(phi) * radius,
                Math.cos(phi) * Math.sin(theta) * radius);
        float boost = 0;
        if (hit != null) {
            double ring = Math.abs(world.distanceTo(hit) - age * 0.35);
            boost = (float) (Math.max(0, 1 - ring) * (1 - age / 15));
        }
        Vec3 p = world.subtract(camera);
        buf.vertex(matrix, (float) p.x, (float) p.y, (float) p.z)
                .color(RED + (1 - RED) * boost, GREEN + (1 - GREEN) * boost, BLUE, Math.min(1, alpha + boost * 0.7f))
                .endVertex();
    }
}
