package joshxviii.plantz.mixin;

import joshxviii.plantz.PlantHeadAttachment;
import joshxviii.plantz.UtilsKt;
import joshxviii.plantz.entity.plant.Plant;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin {
    // Sprout Squad: a wearer riding something (a boat, a minecart, a chicken) is moved by its vehicle after its own tick,
    // so its plant follows here; PlantHeadAttachment.tickWearer put it where the wearer was a tick ago
    @Inject(method = "tickPassenger", at = @At(value = "TAIL"))
    private void plantz$tickSyncRidingPlant(Entity vehicle, Entity entity, CallbackInfo ci) {
        if (!(entity instanceof LivingEntity wearer)) return;
        Plant plant = PlantHeadAttachment.wornPlant(wearer);
        if (plant != null) UtilsKt.positionPlant(wearer, plant);
    }
}
