package com.xlxyvergil.taa.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tacz.guns.item.ModernKineticGunScriptAPI;
import com.xlxyvergil.taa.context.ShooterContext;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/**
 * ScriptAPI 的入口方法自带 shooter。每个入口用 try/finally 作用域包住原调用，
 * 使其内部容量/热量读取自动带上玩家属性；即使附属取消调用（返回提前）或抛异常也会弹栈。
 */
@Mixin(value = ModernKineticGunScriptAPI.class, remap = false)
public class ModernKineticGunScriptAPIContextMixin {

    @Shadow
    private LivingEntity shooter;

    // ========== 射击与蓄热 ==========

    @WrapMethod(method = "shootOnce")
    private void taa$shootOnce(boolean consumeAmmo, Operation<Void> original) {
        try (ShooterContext.Scope ignored = ShooterContext.open(this.shooter)) {
            original.call(consumeAmmo);
        }
    }

    @WrapMethod(method = "handleShootHeat")
    private void taa$handleShootHeat(Operation<Void> original) {
        try (ShooterContext.Scope ignored = ShooterContext.open(this.shooter)) {
            original.call();
        }
    }

    // ========== 供 Lua 读取的热量相关 getter ==========

    @WrapMethod(method = "getHeatMax")
    private float taa$getHeatMax(Operation<Float> original) {
        try (ShooterContext.Scope ignored = ShooterContext.open(this.shooter)) {
            return original.call();
        }
    }

    @WrapMethod(method = "getOverheatTime")
    private long taa$getOverheatTime(Operation<Long> original) {
        try (ShooterContext.Scope ignored = ShooterContext.open(this.shooter)) {
            return original.call();
        }
    }

    @WrapMethod(method = "getCoolingDelay")
    private long taa$getCoolingDelay(Operation<Long> original) {
        try (ShooterContext.Scope ignored = ShooterContext.open(this.shooter)) {
            return original.call();
        }
    }

    @WrapMethod(method = "calcHeatReduction")
    private float taa$calcHeatReduction(long heatTimestamp, Operation<Float> original) {
        try (ShooterContext.Scope ignored = ShooterContext.open(this.shooter)) {
            return original.call(heatTimestamp);
        }
    }

    // ========== 弹匣容量相关入口 ==========

    @WrapMethod(method = "getNeededAmmoAmount")
    private int taa$getNeededAmmoAmount(Operation<Integer> original) {
        try (ShooterContext.Scope ignored = ShooterContext.open(this.shooter)) {
            return original.call();
        }
    }

    @WrapMethod(method = "getMaxAmmoCount")
    private int taa$getMaxAmmoCount(Operation<Integer> original) {
        try (ShooterContext.Scope ignored = ShooterContext.open(this.shooter)) {
            return original.call();
        }
    }

    @WrapMethod(method = "putAmmoInMagazine")
    private int taa$putAmmoInMagazine(int amount, Operation<Integer> original) {
        try (ShooterContext.Scope ignored = ShooterContext.open(this.shooter)) {
            return original.call(amount);
        }
    }
}
