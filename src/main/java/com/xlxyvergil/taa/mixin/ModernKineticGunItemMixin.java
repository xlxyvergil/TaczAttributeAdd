package com.xlxyvergil.taa.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tacz.guns.api.entity.ReloadState;
import com.tacz.guns.entity.shooter.ShooterDataHolder;
import com.tacz.guns.item.ModernKineticGunItem;
import com.xlxyvergil.taa.context.ShooterContext;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;

/**
 * startReload / tickReload 自身携带射击者，用 MixinExtras {@code @WrapMethod + try/finally}
 * 提供上下文，使换弹流程中读取的换弹时间与弹匣容量自动带上玩家属性，
 * 副作用是其它模组的取消/提前返回/异常也无法使上下文泄漏。
 */
@Mixin(value = ModernKineticGunItem.class, remap = false)
public class ModernKineticGunItemMixin {

    @WrapMethod(method = "startReload")
    private boolean taa$wrapStartReload(ShooterDataHolder dataHolder, ItemStack gunItem, LivingEntity shooter,
                                        Operation<Boolean> original) {
        ShooterContext.pushShooter(shooter);
        try {
            return original.call(dataHolder, gunItem, shooter);
        } finally {
            ShooterContext.popShooter();
        }
    }

    @WrapMethod(method = "tickReload")
    private ReloadState taa$wrapTickReload(ShooterDataHolder dataHolder, ItemStack gunItem, LivingEntity shooter,
                                           Operation<ReloadState> original) {
        ShooterContext.pushShooter(shooter);
        try {
            return original.call(dataHolder, gunItem, shooter);
        } finally {
            ShooterContext.popShooter();
        }
    }
}
