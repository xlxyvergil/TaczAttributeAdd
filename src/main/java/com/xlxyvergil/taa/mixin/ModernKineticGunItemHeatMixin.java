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
 * tickHeat / inventoryTick 自身携带或可推导持有实体：用 try/finally 作用域让内部热量读取
 * 带上正确的玩家属性，异常时也不会遗留射击者上下文。
 */
@Mixin(value = ModernKineticGunItem.class, remap = false)
public class ModernKineticGunItemHeatMixin {

    @WrapMethod(method = "tickHeat")
    private void taa$tickHeat(ShooterDataHolder dataHolder, ItemStack gunItem, LivingEntity shooter,
                              Operation<Void> original) {
        try (ShooterContext.Scope ignored = ShooterContext.open(shooter)) {
            original.call(dataHolder, gunItem, shooter);
        }
    }

    /**
     * TACZ 1.2.0 的 inventoryTick 实现枪收起后的背包逐 tick 散热，内部读取
     * {@code GunHeatData.getInventoryCoolingPerTick()} 但不带 shooter。这里显式传入物品所在实体；
     * 非生物容器传 null（散热倍率回落 1.0）。旧版本无该覆写时 require = 0 让整个包装跳过。
     */
    @WrapMethod(method = "inventoryTick", require = 0)
    private void taa$inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected,
                                   Operation<Void> original) {
        LivingEntity holder = entity instanceof LivingEntity livingEntity ? livingEntity : null;
        try (ShooterContext.Scope ignored = ShooterContext.open(holder)) {
            original.call(stack, level, entity, slot, selected);
        }
    }
}
