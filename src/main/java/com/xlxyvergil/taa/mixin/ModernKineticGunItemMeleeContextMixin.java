package com.xlxyvergil.taa.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tacz.guns.entity.shooter.ShooterDataHolder;
import com.tacz.guns.item.ModernKineticGunItem;
import com.xlxyvergil.taa.context.ShooterContext;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;

/**
 * melee 自身携带使用者：用 try/finally 作用域让近战距离与伤害 getter 自动带上玩家属性。
 */
@Mixin(value = ModernKineticGunItem.class, remap = false)
public class ModernKineticGunItemMeleeContextMixin {

    @WrapMethod(method = "melee")
    private void taa$melee(ShooterDataHolder dataHolder, LivingEntity user, ItemStack gunItem,
                           Operation<Void> original) {
        try (ShooterContext.Scope ignored = ShooterContext.open(user)) {
            original.call(dataHolder, user, gunItem);
        }
    }
}
