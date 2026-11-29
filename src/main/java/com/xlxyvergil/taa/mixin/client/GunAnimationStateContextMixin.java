package com.xlxyvergil.taa.mixin.client;

import com.tacz.guns.client.animation.statemachine.GunAnimationStateContext;
import com.xlxyvergil.taa.context.ShooterContext;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 枪械动画状态机读取弹匣上限时压入本地玩家。
 * <p>
 * {@code GunAnimationStateContext#getMaxAmmoCount()} 在客户端动画里读取容量，没有射击者上下文，
 * 这里在方法首尾压入/弹出本地玩家，让动画使用的容量与服务端换弹逻辑保持一致。
 */
@OnlyIn(Dist.CLIENT)
@Mixin(value = GunAnimationStateContext.class, remap = false)
public class GunAnimationStateContextMixin {

    @Inject(method = "getMaxAmmoCount", at = @At("HEAD"))
    private void taa$pushAnimationShooter(CallbackInfoReturnable<Integer> cir) {
        ShooterContext.pushShooter(Minecraft.getInstance().player);
    }

    @Inject(method = "getMaxAmmoCount", at = @At("RETURN"))
    private void taa$popAnimationShooter(CallbackInfoReturnable<Integer> cir) {
        ShooterContext.popShooter();
    }
}
