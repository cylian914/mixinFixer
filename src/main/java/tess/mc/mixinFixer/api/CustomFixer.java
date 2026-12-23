package tess.mc.mixinFixer.api;

import tess.mc.mixinFixer.mixin.FixerEntryPoint;

@FunctionalInterface
public interface CustomFixer extends Comparable<CustomFixer> {
    void handle(FixerData data);

    default int getPriority() {
        return 1000;
    }

    @Override
    default int compareTo(CustomFixer customFixer) {
        return getPriority() - customFixer.getPriority();
    }

    static <T extends CustomFixer> T register(T fixer) {
        FixerEntryPoint.fixers.add(fixer);
        return fixer;
    }
}
