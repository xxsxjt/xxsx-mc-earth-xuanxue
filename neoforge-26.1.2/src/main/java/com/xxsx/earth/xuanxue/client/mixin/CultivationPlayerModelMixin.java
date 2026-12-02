package com.xxsx.earth.xuanxue.client.mixin;

import com.xxsx.earth.xuanxue.client.CultivationPlayerAnimations;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
public abstract class CultivationPlayerModelMixin {
   @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("RETURN"))
   private void earth_xuanxue$applyCultivationPose(AvatarRenderState state, CallbackInfo ci) {
      CultivationPlayerAnimations.afterSetupAnim((PlayerModel)(Object)this, state);
   }
}
