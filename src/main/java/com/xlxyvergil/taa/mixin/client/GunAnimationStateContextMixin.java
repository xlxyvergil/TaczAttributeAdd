package com.xlxyvergil.taa.mixin.client;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tacz.guns.client.animation.statemachine.GunAnimationStateContext;
import com.xlxyvergil.taa.context.ShooterContext;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.spongepowered.asm.mixin.Mixin;

/**
 * 枪械动画状态机读取弹匣上限时提供本地玩家上下文，使其与服务端使用同一个有效容量链。
 * try/finally 保证动画计算异常时上下文不会泄漏。
 */
@OnlyIn(Dist.CLIENT)
@Mixin(value = GunAnimationStateContext.class, remap = false)
public class GunAnimationStateContextMixin {

    @WrapMethod(method = "getMaxAmmoCount")
    private int taa$wrapGetMaxAmmoCount(Operation<Integer> original) {
        ShooterContext.pushShooter(Minecraft.getInstance().player);
        try {
            return original.call();
        } finally {
            ShooterContext.popShooter();
        }
    }
}
