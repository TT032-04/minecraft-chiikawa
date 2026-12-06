package com.dwinovo.chiikawa.client.anim.render.layer;

import com.dwinovo.chiikawa.entity.AbstractPet;
import net.minecraft.client.renderer.item.ClampedItemPropertyFunction;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.renderer.item.ItemPropertyFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import com.dwinovo.chiikawa.Constants;

/**
 * Gives a fishing rod in a pet's hand the look a player's has while the line is out: the rod without the bobber tied
 * to its tip. The game does that with the rod's {@code cast} property, which its model picks the bobberless picture
 * by, and which it is only ever 1 for a player with a bobber out. Here the property is wrapped: it is 1 as well for a
 * pet whose bobber is out, see {@link AbstractPet#bobberState}, and whatever it was for everything else.
 *
 * <p>Registered once, by whatever draws the first line, so it needs nothing of the loaders.
 */
final class FishingRodCast {
    private static final ResourceLocation CAST = new ResourceLocation("cast");
    private static boolean registered;

    private FishingRodCast() {
    }

    /** Wraps the rod's {@code cast} property, the first time only. */
    static synchronized void register() {
        if (registered) {
            return;
        }
        registered = true;
        ItemPropertyFunction vanilla = ItemProperties.getProperty(Items.FISHING_ROD, CAST);
        ClampedItemPropertyFunction wrapped = (stack, level, holder, seed) -> {
            if (holder instanceof AbstractPet pet && pet.bobberState() != AbstractPet.BOBBER_NONE) {
                return 1.0F;
            }
            return vanilla == null ? 0.0F : vanilla.call(stack, level, holder, seed);
        };
        try {
            // The game's register method is private (a loader makes it public), and its name is not the same in the
            // game as in the source, so it is found by what it takes and not by what it is called.
            for (Method method : ItemProperties.class.getDeclaredMethods()) {
                if (Modifier.isStatic(method.getModifiers())
                    && Arrays.equals(method.getParameterTypes(), new Class<?>[] {Item.class, ResourceLocation.class, ClampedItemPropertyFunction.class})) {
                    method.setAccessible(true);
                    method.invoke(null, Items.FISHING_ROD, CAST, wrapped);
                    return;
                }
            }
            Constants.LOG.warn("No way found to give a pet's fishing rod its cast look");
        } catch (ReflectiveOperationException | RuntimeException e) {
            // The rod keeps the look it has: with its bobber on, which is only a look.
            Constants.LOG.warn("Could not give a pet's fishing rod its cast look", e);
        }
    }
}
