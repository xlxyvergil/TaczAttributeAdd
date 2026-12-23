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
 * startReload / tickReload 自身携带射击者：用 try/finally 作用域为换弹流程提供玩家属性上下文，
 * 即使换弹脚本或附属注入中途取消/抛异常也不会把射击者留在栈上。
 */
@Mixin(value = ModernKineticGunItem.class, remap = false)
public class ModernKineticGunItemMixin {

    @WrapMethod(method = "startReload")
    private boolean taa$startReload(ShooterDataHolder dataHolder, ItemStack gunItem, LivingEntity shooter,
                                    Operation<Boolean> original) {
        try (ShooterContext.Scope ignored = ShooterContext.open(shooter)) {
            return original.call(dataHolder, gunItem, shooter);
        }
    }

    @WrapMethod(method = "tickReload")
    private ReloadState taa$tickReload(ShooterDataHolder dataHolder, ItemStack gunItem, LivingEntity shooter,
                                       Operation<ReloadState> original) {
        try (ShooterContext.Scope ignored = ShooterContext.open(shooter)) {
            return original.call(dataHolder, gunItem, shooter);
        }
    }
}
