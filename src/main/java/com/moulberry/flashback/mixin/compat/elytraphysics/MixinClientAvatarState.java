package com.moulberry.flashback.mixin.compat.elytraphysics;

import com.moulberry.flashback.compat.ElytraCloakReset;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.entity.ClientAvatarState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@IfModLoaded("elytra_physics")
@Mixin(ClientAvatarState.class)
public abstract class MixinClientAvatarState implements ElytraCloakReset {
    @Shadow private double xCloak;
    @Shadow private double yCloak;
    @Shadow private double zCloak;
    @Shadow private double xCloakO;
    @Shadow private double yCloakO;
    @Shadow private double zCloakO;

    @Override
    public void flashback$resetCloak(Vec3 position) {
        xCloak = xCloakO = position.x;
        yCloak = yCloakO = position.y;
        zCloak = zCloakO = position.z;
    }
}
