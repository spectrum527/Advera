package com.advera.avera.fluid;

import com.advera.avera.bridge.AveraBridgePlatform;
import com.advera.avera.common.AveraConstants.FluidProperties;
import java.util.function.Consumer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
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
                        .canConvertToSource(false)
                        .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
                        .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY));
        this.stillTexture = AveraBridgePlatform.rl("block/fluid/" + props.path() + "_still");
        this.flowingTexture = AveraBridgePlatform.rl("block/fluid/" + props.path() + "_flow");
        this.tintColor = props.argbColor();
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
