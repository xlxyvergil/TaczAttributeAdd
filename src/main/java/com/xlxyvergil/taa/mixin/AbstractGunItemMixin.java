package com.xlxyvergil.taa.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tacz.guns.api.item.gun.AbstractGunItem;
import com.xlxyvergil.taa.context.ShooterContext;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;

/**
 * canReload / dropAllAmmo 自身携带射击者：用 try/finally 作用域让容量读取带上玩家属性，
 * 即使原方法被附属取消或抛异常，也一定弹出本次上下文。
 */
@Mixin(value = AbstractGunItem.class, remap = false)
public class AbstractGunItemMixin {

    @WrapMethod(method = "canReload")
    private boolean taa$canReload(LivingEntity shooter, ItemStack gunItem, Operation<Boolean> original) {
        try (ShooterContext.Scope ignored = ShooterContext.open(shooter)) {
            return original.call(shooter, gunItem);
        }
    }

    @WrapMethod(method = "dropAllAmmo")
    private void taa$dropAllAmmo(Player player, ItemStack gunItem, Operation<Void> original) {
        try (ShooterContext.Scope ignored = ShooterContext.open(player)) {
            original.call(player, gunItem);
        }
    }
}
