package com.xlxyvergil.taa.mixin.client;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tacz.guns.client.animation.statemachine.GunAnimationStateContext;
import com.xlxyvergil.taa.context.ShooterContext;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.spongepowered.asm.mixin.Mixin;

/**
 * 枪械动画状态机读取弹匣上限：用显式本地玩家作用域包住整个 {@code getMaxAmmoCount}，
 * 让方法内部（含 lambda）对容量 getter 的原生调用都带上本地玩家；与 HUD/tooltip/Z 面板同源。
 */
@OnlyIn(Dist.CLIENT)
@Mixin(value = GunAnimationStateContext.class, remap = false)
public class GunAnimationStateContextMixin {

    @WrapMethod(method = "getMaxAmmoCount")
    private int taa$getMaxAmmoCount(Operation<Integer> original) {
        try (ShooterContext.Scope ignored = ShooterContext.open(Minecraft.getInstance().player)) {
            return original.call();
        }
    }
}
