package io.github.naskan0tfound.soundradar.mixin;

import io.github.naskan0tfound.soundradar.client.OptionsBodyAccess;
import java.util.List;
import net.minecraft.client.gui.screen.option.GameOptionsScreen;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.OptionListWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Lets the mod add its button to the accessibility screen's scrolling list. */
@Mixin(GameOptionsScreen.class)
abstract class GameOptionsScreenMixin implements OptionsBodyAccess {
    @Shadow
    protected OptionListWidget body;

    @Override
    public void soundradar$addToBody(List<ClickableWidget> widgets) {
        if (body != null) {
            body.addAll(widgets);
        }
    }
}
