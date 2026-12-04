package com.advera.avera.fluid;

import com.advera.avera.bridge.AveraBridgePlatform;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.AveraConstants.FluidProperties;
import java.util.function.Consumer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.common.SoundActions;
import net.minecraftforge.fluids.FluidType;

/** Forge 1.19.2 {@link FluidType} for Advera's four mana/hot-spring fluids. */
public final class AveraFluidType extends FluidType {

    private final ResourceLocation stillTexture;
    private final ResourceLocation flowingTexture;
    private final int tintColor;

    public AveraFluidType(FluidProperties props) {
        super(
                Properties.create()
                        .density(props.density())
                        .viscosity(props.viscosity())
                        .temperature(props.temperatureKelvin())
                        .lightLevel(props.lightLevel())
                        .canSwim(true)
                        .canExtinguish(AveraConstants.HEALING_HOT_SPRING_PATH.equals(props.path()))
                        .canConvertToSource(false)
                        .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
                        .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY));
        this.stillTexture = AveraBridgePlatform.rl("block/fluid/" + props.path() + "_still");
        this.flowingTexture = AveraBridgePlatform.rl("block/fluid/" + props.path() + "_flow");
        this.tintColor = props.argbColor();
    }

    @Override
    public boolean move(
            FluidState state, LivingEntity entity, Vec3 movementVector, double gravity) {
        double startY = entity.getY();
        boolean falling = entity.getDeltaMovement().y <= 0.0;
        float drag = entity.isSprinting() ? 0.9F : 0.8F;
        entity.moveRelative(0.02F, movementVector);
        entity.move(MoverType.SELF, entity.getDeltaMovement());
        Vec3 motion = entity.getDeltaMovement();
        if (entity.horizontalCollision && entity.onClimbable()) {
            motion = new Vec3(motion.x, 0.2, motion.z);
        }
        motion = motion.multiply(drag, 0.8, drag);
        Vec3 adjusted = entity.getFluidFallingAdjustedMovement(gravity, falling, motion);
        entity.setDeltaMovement(adjusted);
        if (entity.horizontalCollision
                && entity.level.noCollision(
                        entity,
                        entity.getBoundingBox()
                                .move(
                                        adjusted.x,
                                        adjusted.y + 0.6 - entity.getY() + startY,
                                        adjusted.z))) {
            entity.setDeltaMovement(adjusted.x, 0.3, adjusted.z);
        }
        return true;
    }

    @Override
    public void initializeClient(Consumer<IClientFluidTypeExtensions> consumer) {
        consumer.accept(
                new IClientFluidTypeExtensions() {
                    @Override
                    public ResourceLocation getStillTexture() {
                        return stillTexture;
                    }

                    @Override
                    public ResourceLocation getFlowingTexture() {
                        return flowingTexture;
                    }

                    @Override
                    public int getTintColor() {
                        return tintColor;
                    }
                });
    }
}
