package com.dwinovo.chiikawa.client.anim.render.layer;

import com.dwinovo.chiikawa.client.anim.render.PetData;
import com.dwinovo.chiikawa.entity.AbstractPet;
import com.dwinovo.chiikawa.init.InitTag;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * {@link RenderLayer} that draws what a fishing pet has out: the bobber on the water, and the line from the tip of the
 * rod in its hand to the bobber. It is drawn from the few values the pet syncs, see {@link AbstractPet#bobberState}, so
 * there is no bobber entity that a client could be left with.
 *
 * <p>The bobber is the game's own, the picture a player's is drawn from, facing the camera. For a moment after the cast
 * it flies in an arc from the rod to the water; it bobs a little as it floats and goes under when there is a bite. The
 * line is the game's own too, a string that sags between the rod and the bobber as a player's does.
 *
 * <p>Drawn in the space the renderer's pose stack starts in, the camera's, which is why the rod's tip is read from the
 * stack the layer is given, at the hand, and everything else is put there by the pet's offset from itself.
 */
public final class FishingLineLayer implements RenderLayer {
    private static final ResourceLocation BOBBER_TEXTURE = new ResourceLocation("textures/entity/fishing_hook.png");
    private static final RenderType BOBBER_TYPE = RenderType.entityCutout(BOBBER_TEXTURE);

    /** How many ticks the bobber takes to fly from the rod to the water. */
    private static final float FLIGHT_TICKS = 8.0F;
    /** How high the arc of the cast goes over the straight line, in blocks. */
    private static final float ARC_HEIGHT = 0.9F;
    /** How big the bobber is drawn, in blocks. */
    private static final float BOBBER_SIZE = 0.25F;
    /** How far a bite pulls the bobber under, in blocks. */
    private static final float DIP = 0.12F;
    /** How many segments the line has. */
    private static final int SEGMENTS = 16;
    /** Where the tip of a held fishing rod is in the item's own model space, where the sprite's tip is drawn. */
    private static final float TIP_X = 0.9F;
    private static final float TIP_Y = 0.9F;
    private static final float TIP_Z = 0.53F;

    private final BoneTransformWalker walker = new BoneTransformWalker();

    public FishingLineLayer() {
        // A rod whose line is out is drawn without its bobber, see FishingRodCast.
        FishingRodCast.register();
    }

    /**
     * What the layer draws a frame: where the bobber is from the pet, in blocks, how far into its flight it is and whether it
     * is under.
     *
     * @param offset where the bobber floats, from where the pet is drawn
     * @param flight how far the cast has flown: 0 as it leaves the rod, 1 once it is on the water
     * @param biting whether a bite has pulled it under
     * @param age the ticks the pet has been alive, with the part of a tick, which the bobber bobs by
     */
    public record View(Vec3 offset, float flight, boolean biting, float age) {
    }

    /**
     * @param pet the pet being drawn
     * @param partialTick how far into the tick the frame is
     * @return what is out, or {@code null} for no line
     */
    public static View viewOf(AbstractPet pet, float partialTick) {
        if (pet.bobberState() == AbstractPet.BOBBER_NONE) {
            return null;
        }
        Vec3 here = new Vec3(Mth.lerp(partialTick, pet.xOld, pet.getX()), Mth.lerp(partialTick, pet.yOld, pet.getY()),
            Mth.lerp(partialTick, pet.zOld, pet.getZ()));
        float sinceCast = pet.level().getGameTime() + partialTick - pet.bobberCastAt();
        return new View(pet.bobberPoint().subtract(here), Mth.clamp(sinceCast / FLIGHT_TICKS, 0.0F, 1.0F),
            pet.bobberState() == AbstractPet.BOBBER_BITING, pet.tickCount + partialTick);
    }

    @Override
    public void submit(RenderLayerContext ctx) {
        View view = ctx.state().get(PetData.BOBBER);
        if (view == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        PoseStack stack = ctx.poseStack();
        // The stack is the camera's frame, view turn included, then the pet's turn and the 1/16 scale. A place in the
        // world, as an offset from the pet, goes into that frame by undoing the pet's turn and the scale first, and
        // then by the stack itself: an offset added to the stack's origin would be turned by the camera's view.
        Matrix4f frame = stack.last().pose();
        float turn = (float) Math.toRadians(180.0F - ctx.state().bodyRot);
        Vector3f water = frame.transformPosition(new Vector3f((float) view.offset().x, (float) view.offset().y,
            (float) view.offset().z).rotateY(-turn).mul(16.0F));
        Vector3f tip = tipOfRod(ctx, mc);
        if (tip == null) {
            // No rod to be seen, hidden or put away: the line is drawn from the pet itself.
            tip = frame.transformPosition(new Vector3f(0.0F, 0.6F * 16.0F, 0.0F));
        }
        Vector3f bobber = flying(tip, water, view.flight());
        if (view.flight() >= 1.0F) {
            float bob = (float) Math.sin(view.age() * 0.35F) * 0.015F;
            bobber.y += bob - (view.biting() ? DIP : 0.0F);
        }
        drawBobber(ctx, mc, bobber);
        if (view.flight() > 0.0F) {
            drawLine(ctx, tip, bobber);
        }
    }

    /** @return where the bobber is on its way from the rod to the water, flying in an arc until it lands */
    private static Vector3f flying(Vector3f tip, Vector3f water, float flight) {
        Vector3f at = new Vector3f(tip).lerp(water, flight);
        at.y += (float) Math.sin(flight * Math.PI) * ARC_HEIGHT;
        return at;
    }

    /** @return the tip of the rod in the pet's hand, in the camera's space; none when the hand holds no rod, or it is not seen */
    private Vector3f tipOfRod(RenderLayerContext ctx, Minecraft mc) {
        ItemStack rod = ctx.state().get(PetData.HELD_ITEM_STACK);
        if (rod == null || rod.isEmpty() || !rod.is(InitTag.ENTITY_FISHER_TOOLS)) {
            return null;
        }
        Integer hand = ctx.model().boneIndex.get(HeldItemLayer.DEFAULT_BONE);
        if (hand == null || ctx.isHidden(hand)) {
            return null;
        }
        PoseStack stack = ctx.poseStack();
        stack.pushPose();
        try {
            walker.transformToBone(ctx.model(), ctx.poseBuf(), hand, stack);
            stack.scale(16.0F, 16.0F, 16.0F);
            HeldItemLayer.intoFist(stack);
            // What the item renderer does before it draws the model, so that the tip is where the sprite's tip is drawn.
            net.minecraft.client.resources.model.BakedModel model = mc.getItemRenderer().getModel(rod, mc.level, null, 0);
            model.getTransforms().getTransform(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND).apply(false, stack);
            stack.translate(-0.5F, -0.5F, -0.5F);
            return stack.last().pose().transformPosition(new Vector3f(TIP_X, TIP_Y, TIP_Z));
        } finally {
            stack.popPose();
        }
    }

    /**
     * Draws the bobber at the point, a square of the game's bobber picture facing the camera, as the game's own bobber is.
     * The point is already in the frame the camera looks along: it was put there through the stack, which carries the
     * view's turn. The game turns its bobber by the camera's orientation to undo that turn, since it draws in the stack's
     * frame; here the turn is already done, so turning by the camera's orientation as well would turn the picture away
     * from the camera, edge on and crooked. The picture is only flipped, as the game's is, to stand the right way up.
     */
    private static void drawBobber(RenderLayerContext ctx, Minecraft mc, Vector3f at) {
        Matrix4f pose = new Matrix4f().translation(at)
            .rotateY((float) Math.PI)
            .scale(BOBBER_SIZE * 2.0F);
        Matrix3f normal = new Matrix3f();
        VertexConsumer consumer = ctx.bufferSource().getBuffer(BOBBER_TYPE);
        bobberVertex(consumer, pose, normal, ctx.packedLight(), 0.0F, 0, 0, 1);
        bobberVertex(consumer, pose, normal, ctx.packedLight(), 1.0F, 0, 1, 1);
        bobberVertex(consumer, pose, normal, ctx.packedLight(), 1.0F, 1, 1, 0);
        bobberVertex(consumer, pose, normal, ctx.packedLight(), 0.0F, 1, 0, 0);
    }

    private static void bobberVertex(VertexConsumer consumer, Matrix4f pose, Matrix3f normal, int light, float x, int y, int u, int v) {
        consumer.vertex(pose, x - 0.5F, y - 0.5F, 0.0F).color(255, 255, 255, 255).uv(u, v)
            .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(normal, 0.0F, 1.0F, 0.0F).endVertex();
    }

    /** Draws the line from the rod to the bobber as a string that sags between them. */
    private static void drawLine(RenderLayerContext ctx, Vector3f from, Vector3f to) {
        VertexConsumer consumer = ctx.bufferSource().getBuffer(RenderType.lineStrip());
        Matrix4f pose = new Matrix4f();
        Matrix3f normal = new Matrix3f();
        float dx = to.x - from.x;
        float dy = to.y - from.y;
        float dz = to.z - from.z;
        float sag = Math.min(0.35F, Mth.sqrt(dx * dx + dz * dz) * 0.12F);
        for (int i = 0; i <= SEGMENTS; i++) {
            float t = i / (float) SEGMENTS;
            float t2 = (i + 1) / (float) SEGMENTS;
            float x = from.x + dx * t;
            float y = from.y + dy * t - sag * 4.0F * t * (1.0F - t);
            float z = from.z + dz * t;
            float nx = from.x + dx * t2 - x;
            float ny = from.y + dy * t2 - sag * 4.0F * t2 * (1.0F - t2) - y;
            float nz = from.z + dz * t2 - z;
            float len = Mth.sqrt(nx * nx + ny * ny + nz * nz);
            len = len < 1.0E-6F ? 1.0F : len;
            consumer.vertex(pose, x, y, z).color(0, 0, 0, 255).normal(normal, nx / len, ny / len, nz / len).endVertex();
        }
    }
}
