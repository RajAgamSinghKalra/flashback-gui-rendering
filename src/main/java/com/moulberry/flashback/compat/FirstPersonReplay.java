package com.moulberry.flashback.compat;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.packet.CameraPresentation.FirstPerson;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;
import java.util.List;

public final class FirstPersonReplay {
    private static boolean available = FabricLoader.getInstance().isModLoaded("firstperson");
    private static @Nullable Adapter adapter;

    private record Adapter(Object core, Object logic, Method enabled, Method offset,
                           Method hands, Method dynamicHands, Method hideArms) {}

    private static Adapter getAdapter() throws ReflectiveOperationException {
        if (adapter != null) return adapter;
        var type = Class.forName("dev.tr7zw.firstperson.FirstPersonModelCore");
        Object core = type.getField("instance").get(null);
        Object logic = type.getMethod("getLogicHandler").invoke(core);
        var handler = logic.getClass();
        adapter = new Adapter(core, logic, type.getMethod("isEnabled"), handler.getMethod("getOffset"),
            handler.getMethod("showVanillaHands", LivingEntity.class), handler.getMethod("dynamicHandsEnabled", LivingEntity.class),
            handler.getMethod("hideArmsAndItems", LivingEntity.class));
        return adapter;
    }

    public static @Nullable FirstPerson capture(LivingEntity player, List<EntityRenderState> entities, boolean firstPerson) {
        if (!available || !firstPerson) return null;
        try {
            var a = getAdapter();
            if (!(boolean) a.enabled.invoke(a.core)) return new FirstPerson(FirstPerson.VANILLA_HANDS, 0, 0, 0);
            boolean body = false;
            for (var state : entities) {
                if (state instanceof AvatarRenderState avatar && avatar.id == player.getId()
                    && CameraModCompatibility.isFirstPersonModelCameraRenderState(avatar)) {
                    body = true;
                    break;
                }
            }
            Vec3 offset = body ? (Vec3) a.offset.invoke(a.logic) : Vec3.ZERO;
            int flags = (body ? FirstPerson.BODY : 0)
                | ((boolean) a.hands.invoke(a.logic, player) ? FirstPerson.VANILLA_HANDS : 0)
                | ((boolean) a.dynamicHands.invoke(a.logic, player) ? FirstPerson.DYNAMIC_HANDS : 0)
                | ((boolean) a.hideArms.invoke(a.logic, player) ? FirstPerson.HIDE_ARMS : 0);
            return new FirstPerson(flags, (float)offset.x, (float)offset.y, (float)offset.z);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            available = false;
            Flashback.LOGGER.warn("FirstPerson capture unavailable", e);
            return null;
        }
    }
}
