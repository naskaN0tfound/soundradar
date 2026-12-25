package io.github.naskan0tfound.soundradar.client;

import java.util.List;
import net.minecraft.client.gui.components.AbstractWidget;

/** Implemented on the game's options screens by a mixin, to append widgets to the option list. */
public interface OptionsBodyAccess {
    void soundradar$addToBody(List<AbstractWidget> widgets);
}
