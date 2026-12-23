package com.xlxyvergil.taa.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tacz.guns.entity.shooter.ShooterDataHolder;
import com.tacz.guns.item.ModernKineticGunItem;
import com.xlxyvergil.taa.context.ShooterContext;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;

/**
 * tickHeat / inventoryTick 自带实体上下文，用 try/finally 建立作用域，
 * 使内部热量读取自动带上玩家属性，且附属模组在内部取消或抛异常时也不会泄漏实体引用。
 */
@Mixin(value = ModernKineticGunItem.class, remap = false)
public class ModernKineticGunItemHeatMixin {

    @WrapMethod(method = "tickHeat")
    private void taa$wrapTickHeat(ShooterDataHolder dataHolder, ItemStack gunItem, LivingEntity shooter,
                                  Operation<Void> original) {
        ShooterContext.pushShooter(shooter);
        try {
            original.call(dataHolder, gunItem, shooter);
        } finally {
            ShooterContext.popShooter();
        }
    }

    /**
     * TaCZ 1.2.0 的背包降温入口（{@code inventoryTick} → {@code GunHeatData#getInventoryCoolingPerTick}）
     * 不经过 tickHeat，单独建立作用域。非生物容器压 null（倍率回落 1.0）。
     * require = 0 仅用于旧版本缺少该方法时不被阻断；已在依赖字节码中确认存在。
     */
    @WrapMethod(method = "inventoryTick", require = 0)
    private void taa$wrapInventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected,
                                      Operation<Void> original) {
        ShooterContext.pushShooter(entity instanceof LivingEntity livingEntity ? livingEntity : null);
        try {
            original.call(stack, level, entity, slot, selected);
        } finally {
            ShooterContext.popShooter();
        }
    }
}
