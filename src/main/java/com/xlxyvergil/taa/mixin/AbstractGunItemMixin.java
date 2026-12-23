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
 * canReload / dropAllAmmo 自身携带射击者，用 try/finally 作用域提供上下文，
 * 使其中读取的弹匣容量自动带上玩家属性；即使原方法返回、提前退出或抛异常也一定清理。
 */
@Mixin(value = AbstractGunItem.class, remap = false)
public class AbstractGunItemMixin {

    @WrapMethod(method = "canReload")
    private boolean taa$wrapCanReload(LivingEntity shooter, ItemStack gunItem, Operation<Boolean> original) {
        ShooterContext.pushShooter(shooter);
        try {
            return original.call(shooter, gunItem);
        } finally {
            ShooterContext.popShooter();
        }
    }

    @WrapMethod(method = "dropAllAmmo")
    private void taa$wrapDropAllAmmo(Player player, ItemStack gunItem, Operation<Void> original) {
        ShooterContext.pushShooter(player);
        try {
            original.call(player, gunItem);
        } finally {
            ShooterContext.popShooter();
        }
    }
}
