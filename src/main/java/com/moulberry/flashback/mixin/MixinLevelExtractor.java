package com.moulberry.flashback.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.moulberry.flashback.visuals.RecordedCameraRenderState;
import net.minecraft.client.renderer.LevelRenderer;
import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.ext.RemotePlayerExt;
import com.moulberry.flashback.IrisShaderCompatibility;
import com.moulberry.flashback.state.EditorState;
import com.moulberry.flashback.state.EditorStateManager;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.Lightmap;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.renderer.state.level.ParticlesRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.ARGB;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelExtractor.class)
public abstract class MixinLevelExtractor {

    @Shadow
    private @Nullable ClientLevel level;

    @Shadow
    @Final
    private Minecraft minecraft;

    @Inject(method = "extractBlockDestroyAnimation", at = @At("HEAD"), cancellable = true, require = 0)
    public void renderBlockDestroyAnimation(CallbackInfo ci) {
        if (!IrisShaderCompatibility.shouldAllowVisualOverrides("block destroy animation filter")) {
            return;
        }
        EditorState editorState = EditorStateManager.getCurrent();
        if (editorState != null) {
            if (!editorState.replayVisuals.renderBlocks) {
                ci.cancel();
            }
        }
    }

    @WrapOperation(method = "isEntityVisible", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/LevelRenderer;isSectionCompiledAndVisible(Lnet/minecraft/core/BlockPos;J)Z"))
    private boolean flashback$checkRecordedAvatarSection(LevelRenderer renderer, BlockPos pos, long fade, Operation<Boolean> original,
                                           @Local(argsOnly = true) Entity entity) {
        if (original.call(renderer, pos, fade)) return true;
        // The avatar is already tracked and passed the usual entity and frustum tests.
        // Let the depth buffer occlude it while the loaded section's mesh catches up.
        return RecordedCameraRenderState.isRecordedAvatar(entity) && this.level != null
            && this.level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4);
    }

    @WrapOperation(method = "extractVisibleEntities", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/extract/LevelExtractor;extractEntity(Lnet/minecraft/world/entity/Entity;F)Lnet/minecraft/client/renderer/entity/state/EntityRenderState;"))
    private EntityRenderState flashback$extractVisibleReplayAvatar(LevelExtractor extractor, Entity entity, float partialTick,
                                                                    Operation<EntityRenderState> original) {
        EntityRenderState state = original.call(extractor, entity, partialTick);
        if (state != null && state.isInvisible && RecordedCameraRenderState.isRecordedAvatar(entity)
                && (state.entityType == net.minecraft.world.entity.EntityTypes.INTERACTION
                    || state instanceof AvatarRenderState avatar && avatar.id != entity.getId())) {
            // EntityCulling's async result can describe the old camera after a
            // seek. Vanilla depth still handles occlusion of the replay avatar.
            return this.minecraft.getEntityRenderDispatcher().extractEntity(entity, partialTick);
        }
        return state;
    }

    @Inject(method = "extractPlayerState", at = @At("HEAD"), cancellable = true)
    public void extractPlayerState(Camera camera, DeltaTracker deltaTracker, float worldPartialTicks, PlayerRenderState state, CallbackInfo ci) {
        AbstractClientPlayer player = Flashback.getSpectatingPlayer();
        if (!(player instanceof RemotePlayerExt hands) || this.level == null || player.level() != this.level
                || player.isRemoved() || camera.isDetached()) {
            return;
        }

        float playerPartialTick = deltaTracker.getGameTimeDeltaPartialTick(!this.level.tickRateManager().isEntityFrozen(player));
        // Scene culling may replace a remote entity with a nametag-only state
        // after a seek. The first-person view needs the avatar renderer directly.
        EntityRenderState entityRenderState = this.minecraft.getEntityRenderDispatcher().extractEntity(player, playerPartialTick);
        if (entityRenderState instanceof AvatarRenderState) {
            ci.cancel();
            state.reset();
            state.hasPlayer = true;
            AvatarRenderState avatarRenderState = (AvatarRenderState)entityRenderState;
            state.avatarRenderState = avatarRenderState;
            hands.flashback$extractFirstPersonHandsAndItems(playerPartialTick, state.firstPersonHandsAndItems);
            state.portalEffectIntensity = 0.0f; // Mth.lerp(worldPartialTicks, player.oPortalEffectIntensity, player.portalEffectIntensity);
            state.nauseaEffectIntensity = player.getEffectBlendFactor(MobEffects.NAUSEA, worldPartialTicks);
            state.spinningEffectAngle = 0.0f; //player.getSpinningEffectAngle(worldPartialTicks);
            state.isUnderWater = player.isUnderWater();
            state.eyePositionY = player.getEyePosition(worldPartialTicks).y;

//            if (player.itemActivation().isActive()) {
//                ItemActivation activation = player.itemActivation();
//                PlayerRenderState.ItemActivationRenderState activationState = new PlayerRenderState.ItemActivationRenderState(activation.item().copy(), activation.ticks(), activation.offX(), activation.offY());
//                this.minecraft.getItemModelResolver().updateForTopItem(activationState.itemState, activationState.item, ItemDisplayContext.FIXED, this.level, (ItemOwner)null, 0);
//                state.itemActivation = activationState;
//            }

            if (camera.entity() instanceof LivingEntity livingEntity && livingEntity.isSleeping()) {
                return;
            }

            BlockState viewBlockingState = flashbackGetViewBlockingState(player, camera.getCullFrustum());
            if (viewBlockingState != null) {
                TextureAtlasSprite sprite = this.minecraft.getModelManager().getBlockStateModelSet().getParticleMaterial(viewBlockingState).sprite();
                state.blockOverlay = new PlayerRenderState.BlockOverlay(sprite.atlasLocation(), sprite.getU0(), sprite.getV0(), sprite.getU1(), sprite.getV1());
            }

            if (this.minecraft.options.getCameraType().isFirstPerson()) {
                state.isEyeInWater = player.isEyeInFluid(FluidTags.WATER);
                state.isOnFire = player.isOnFire();
                if (state.isEyeInWater) {
                    BlockPos eyePos = BlockPos.containing(player.getEyePosition());
                    float brightness = Lightmap.getBrightness(player.level().dimensionType(), player.level().getMaxLocalRawBrightness(eyePos));
                    state.waterOverlay = new PlayerRenderState.WaterOverlay(ARGB.colorFromFloat(0.1F, brightness, brightness, brightness), -player.getYRot() / 64.0F, player.getXRot() / 64.0F);
                }

            }
        }
    }

    @Unique
    private static @Nullable BlockState flashbackGetViewBlockingState(final AbstractClientPlayer player, final Frustum frustum) {
        if (player.noPhysics) {
            return null;
        } else {
            AABB nearPlaneBB = frustum.getNearPlaneBounds().move(player.getEyePosition());
            BlockPos.MutableBlockPos testPos = new BlockPos.MutableBlockPos();

            for(int i = 0; i < 8; ++i) {
                testPos.set(player.getX() + (double)(((float)((i >> 0) % 2) - 0.5F) * player.getBbWidth() * 0.8F), player.getEyeY() + (double)(((float)((i >> 1) % 2) - 0.5F) * 0.1F * player.getScale()), player.getZ() + (double)(((float)((i >> 2) % 2) - 0.5F) * player.getBbWidth() * 0.8F));
                BlockState blockState = player.level().getBlockState(testPos);
                if (blockState.getRenderShape() != RenderShape.INVISIBLE && blockState.isViewBlocking(player.level(), testPos, nearPlaneBB)) {
                    return blockState;
                }
            }

            return null;
        }
    }

    @WrapWithCondition(method = "extract", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/particle/ParticleEngine;extract(Lnet/minecraft/client/renderer/state/level/ParticlesRenderState;Lnet/minecraft/client/renderer/culling/Frustum;Lnet/minecraft/client/Camera;F)V"))
    public boolean extractLevel_particleEngine_extract(ParticleEngine instance, ParticlesRenderState renderState, Frustum frustum, Camera camera, float partialTickTime) {
        if (!IrisShaderCompatibility.shouldAllowVisualOverrides("level particle extraction filter")) {
            return true;
        }
        EditorState editorState = EditorStateManager.getCurrent();
        if (editorState != null && !editorState.replayVisuals.renderParticles) {
            renderState.reset();
            return false;
        }
        return true;
    }

}
