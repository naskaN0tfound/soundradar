package io.github.naskan0tfound.soundradar.mixin;

import io.github.naskan0tfound.soundradar.client.OptionsBodyAccess;
import java.util.List;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.OptionsList;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Lets the mod add its button to the accessibility screen's scrolling list. */
@Mixin(OptionsSubScreen.class)
abstract class GameOptionsScreenMixin implements OptionsBodyAccess {
    @Shadow
    protected OptionsList list;

    @Override
    public void soundradar$addToBody(List<AbstractWidget> widgets) {
        if (list != null) {
            list.addSmall(widgets);
        }
    }
}
