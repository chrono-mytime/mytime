package com.mytime.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.mytime.block.WindTurbineBlock;
import com.mytime.block.WindTurbineBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/**
 * Renders the four-blade rotor of the wind turbine (Mekanism-style wind generator
 * silhouette). The tower and nacelle come from the regular block model; this renderer
 * draws a spinning hub with four blades in front of the nacelle. The rotor keeps
 * spinning while the turbine is generating ({@code LIT}) and slows to a stop when the
 * sky is blocked.
 */
public class WindTurbineRenderer implements BlockEntityRenderer<WindTurbineBlockEntity> {
    private static final ResourceLocation[] ROTOR_TEXTURES = {
            ResourceLocation.fromNamespaceAndPath("mytime", "textures/block/wind_turbine_rotor_tier1.png"),
            ResourceLocation.fromNamespaceAndPath("mytime", "textures/block/wind_turbine_rotor_tier2.png"),
            ResourceLocation.fromNamespaceAndPath("mytime", "textures/block/wind_turbine_rotor_tier3.png"),
            ResourceLocation.fromNamespaceAndPath("mytime", "textures/block/wind_turbine_rotor_tier4.png"),
            ResourceLocation.fromNamespaceAndPath("mytime", "textures/block/wind_turbine_rotor_tier5.png")
    };

    /** Hub center in pixels (model space, 16 px = 1 block), in front of the nacelle. */
    private static final float HUB_X = 8.0F;
    private static final float HUB_Y = 12.0F;
    private static final float HUB_Z = 12.0F;

    public WindTurbineRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(WindTurbineBlockEntity turbine, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource,
                       int packedLight, int packedOverlay) {
        int tier = Math.max(1, Math.min(5, turbine.getTier()));
        boolean spinning = turbine.getBlockState().getValue(WindTurbineBlock.LIT);

        float now = turbine.getLevel() == null ? 0.0F : turbine.getLevel().getGameTime() + partialTick;
        if (Float.isNaN(turbine.clientRotorLastTime)) {
            turbine.clientRotorLastTime = now;
        }
        float delta = Math.max(0.0F, Math.min(2.0F, now - turbine.clientRotorLastTime));
        turbine.clientRotorLastTime = now;
        if (spinning) {
            float degreesPerTick = 5.0F + tier * 2.5F;
            turbine.clientRotorAngle = (turbine.clientRotorAngle + delta * degreesPerTick) % 360.0F;
        }

        ResourceLocation texture = ROTOR_TEXTURES[tier - 1];
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.entityCutoutNoCull(texture));

        poseStack.pushPose();
        poseStack.translate(HUB_X / 16.0F, HUB_Y / 16.0F, HUB_Z / 16.0F);
        poseStack.mulPose(Axis.ZP.rotationDegrees(turbine.clientRotorAngle));
        PoseStack.Pose pose = poseStack.last();

        // Hub
        box(pose, consumer, -1.6F, -1.6F, -1.1F, 1.6F, 1.6F, 1.1F, packedLight, packedOverlay);
        // Four blades: each is two tapered segments pointing along +Y, rotated 0/90/180/270 degrees.
        for (int i = 0; i < 4; i++) {
            poseStack.pushPose();
            poseStack.mulPose(Axis.ZP.rotationDegrees(90.0F * i));
            PoseStack.Pose bladePose = poseStack.last();
            box(bladePose, consumer, -1.5F, 1.4F, -0.55F, 1.5F, 6.4F, 0.55F, packedLight, packedOverlay);
            box(bladePose, consumer, -1.1F, 6.4F, -0.45F, 1.1F, 11.8F, 0.45F, packedLight, packedOverlay);
            poseStack.popPose();
        }
        poseStack.popPose();
    }

    private static void box(PoseStack.Pose pose, VertexConsumer consumer,
                            float x0, float y0, float z0, float x1, float y1, float z1,
                            int packedLight, int packedOverlay) {
        // Down (-Y)
        quad(pose, consumer, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, 0.0F, -1.0F, 0.0F, packedLight, packedOverlay);
        // Up (+Y)
        quad(pose, consumer, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, 0.0F, 1.0F, 0.0F, packedLight, packedOverlay);
        // North (-Z)
        quad(pose, consumer, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0.0F, 0.0F, -1.0F, packedLight, packedOverlay);
        // South (+Z)
        quad(pose, consumer, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0.0F, 0.0F, 1.0F, packedLight, packedOverlay);
        // West (-X)
        quad(pose, consumer, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, -1.0F, 0.0F, 0.0F, packedLight, packedOverlay);
        // East (+X)
        quad(pose, consumer, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 1.0F, 0.0F, 0.0F, packedLight, packedOverlay);
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer consumer,
                             float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz,
                             float nx, float ny, float nz, int packedLight, int packedOverlay) {
        vertex(pose, consumer, ax, ay, az, 0.0F, 16.0F, nx, ny, nz, packedLight, packedOverlay);
        vertex(pose, consumer, bx, by, bz, 16.0F, 16.0F, nx, ny, nz, packedLight, packedOverlay);
        vertex(pose, consumer, cx, cy, cz, 16.0F, 0.0F, nx, ny, nz, packedLight, packedOverlay);
        vertex(pose, consumer, dx, dy, dz, 0.0F, 0.0F, nx, ny, nz, packedLight, packedOverlay);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer consumer, float x, float y, float z, float u, float v,
                               float nx, float ny, float nz, int packedLight, int packedOverlay) {
        consumer.addVertex(pose, x / 16.0F, y / 16.0F, z / 16.0F)
                .setColor(255, 255, 255, 255)
                .setUv(u / 16.0F, v / 16.0F)
                .setOverlay(packedOverlay)
                .setLight(packedLight)
                .setNormal(pose, nx, ny, nz);
    }
}