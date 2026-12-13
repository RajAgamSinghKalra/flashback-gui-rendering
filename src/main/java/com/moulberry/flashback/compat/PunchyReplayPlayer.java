package com.moulberry.flashback.compat;

import com.mojang.authlib.GameProfile;
import com.moulberry.flashback.visuals.RecordedPlayerAnimation;
import com.moulberry.flashback.visuals.RecordedPlayerAnimation.Track;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import java.util.UUID;

/** Render-only local-player view for Punchy APIs that are typed to LocalPlayer. */
public final class PunchyReplayPlayer extends LocalPlayer {
    private final AbstractClientPlayer actor;
    private int useTicks;
    private InteractionHand useHand;

    public PunchyReplayPlayer(Minecraft minecraft, LocalPlayer viewer, AbstractClientPlayer actor) {
        super(minecraft, minecraft.level, viewer.connection, viewer.getStats(), viewer.getRecipeBook(),
            Input.EMPTY, false, viewer.chatAbilities(), viewer.itemActivation());
        this.actor = actor;
    }

    public void update() {
        var use = RecordedPlayerAnimation.itemUse(actor);
        this.useTicks = use == null ? actor.getUseItemRemainingTicks() : use.remaining();
        this.useHand = use == null ? actor.getUsedItemHand() : use.hand();
        setId(actor.getId());
        setPos(actor.position());
        setYRot(actor.getYRot());
        setXRot(actor.getXRot());
        setOldPosAndRot(actor.oldPosition(), actor.yRotO, actor.xRotO);
        setOnGround(actor.onGround());
        setSprinting(actor.isSprinting());
        setSwimming(actor.isSwimming());
        setPose(actor.getPose());
        tickCount = actor.tickCount;
    }

    public AbstractClientPlayer actor() {
        return actor;
    }

    public boolean usesRecordedPunchyHand(HumanoidArm side) {
        var arm = side == HumanoidArm.LEFT ? Track.LEFT_ARM : Track.RIGHT_ARM;
        var item = side == HumanoidArm.LEFT ? Track.LEFT_ITEM : Track.RIGHT_ITEM;
        return RecordedPlayerAnimation.hasPose(actor, arm) || RecordedPlayerAnimation.hasPose(actor, item);
    }

    @Override public GameProfile getGameProfile() { return actor == null ? super.getGameProfile() : actor.getGameProfile(); }
    @Override public UUID getUUID() { return actor == null ? super.getUUID() : actor.getUUID(); }
    @Override public PlayerSkin getSkin() { return actor.getSkin(); }
    @Override public GameType gameMode() { return actor == null ? super.gameMode() : actor.gameMode(); }
    @Override public boolean isSpectator() { return actor == null ? super.isSpectator() : actor.isSpectator(); }
    @Override public boolean isCreative() { return actor == null ? super.isCreative() : actor.isCreative(); }
    @Override public boolean isFallFlying() { return actor == null ? super.isFallFlying() : actor.isFallFlying(); }
    @Override public boolean isUsingItem() { return actor == null ? super.isUsingItem() : useHand != null && useTicks > 0; }
    @Override public InteractionHand getUsedItemHand() { return useHand == null ? InteractionHand.MAIN_HAND : useHand; }
    @Override public ItemStack getUseItem() { return isUsingItem() ? actor.getItemInHand(useHand) : ItemStack.EMPTY; }
    @Override public int getUseItemRemainingTicks() { return useTicks; }
    @Override public int getTicksUsingItem() { return isUsingItem() ? Math.max(0, getUseItem().getUseDuration(actor) - useTicks) : 0; }
    @Override public ItemStack getMainHandItem() { return actor.getMainHandItem(); }
    @Override public ItemStack getOffhandItem() { return actor.getOffhandItem(); }
    @Override public ItemStack getItemBySlot(EquipmentSlot slot) { return actor == null ? super.getItemBySlot(slot) : actor.getItemBySlot(slot); }
    @Override public HumanoidArm getMainArm() { return actor == null ? super.getMainArm() : actor.getMainArm(); }
    @Override public boolean isShiftKeyDown() { return actor == null ? super.isShiftKeyDown() : actor.isShiftKeyDown(); }
    @Override public boolean isInWater() { return actor == null ? super.isInWater() : actor.isInWater(); }
    @Override public boolean isUnderWater() { return actor == null ? super.isUnderWater() : actor.isUnderWater(); }
    @Override public Vec3 getDeltaMovement() { return actor == null ? super.getDeltaMovement() : actor.getDeltaMovement(); }
    @Override public Entity getVehicle() { return actor == null ? super.getVehicle() : actor.getVehicle(); }
}
