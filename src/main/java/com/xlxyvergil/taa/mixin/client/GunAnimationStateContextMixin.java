package com.xlxyvergil.taa.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.tacz.guns.client.animation.statemachine.GunAnimationStateContext;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import com.xlxyvergil.taa.context.ShooterContext;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 枪械动画状态机读取弹匣上限：用显式本地玩家作用域只调用原容量 getter 一次，
 * 原生取值点应用 TAA 属性，外部修饰也只生效一次；与 HUD/tooltip/Z 面板同源。
 */
@OnlyIn(Dist.CLIENT)
@Mixin(value = GunAnimationStateContext.class, remap = false)
public class GunAnimationStateContextMixin {

    @WrapOperation(
            method = "getMaxAmmoCount",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/tacz/guns/util/AttachmentDataUtils;getAmmoCountWithAttachment(Lnet/minecraft/world/item/ItemStack;Lcom/tacz/guns/resource/pojo/data/gun/GunData;)I"
            ),
            remap = false
    )
    private int taa$getMaxAmmoCount(ItemStack gunItem, GunData gunData, Operation<Integer> original) {
        try (ShooterContext.Scope ignored = ShooterContext.open(Minecraft.getInstance().player)) {
            return original.call(gunItem, gunData);
        }
    }
}
