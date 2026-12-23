package tess.mc.mixinFixer.api;

import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.mixin.transformer.SyntheticClassInfo;
import org.spongepowered.asm.service.ISyntheticClassInfo;

public class FixerSynthClassInfo extends SyntheticClassInfo {
    private boolean loaded = false;

    protected FixerSynthClassInfo(IMixinInfo mixin, String name) {
        super(mixin, name);
    }

    public void setLoaded() {
        loaded = true;
    }

    @Override
    public boolean isLoaded() {
        return loaded;
    }
}
