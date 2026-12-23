package tess.mc.mixinFixer.mixin;

import com.bawnorton.mixinsquared.adjuster.tools.*;
import com.bawnorton.mixinsquared.api.MixinAnnotationAdjuster;
import com.mojang.logging.LogUtils;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.*;
import org.spongepowered.asm.mixin.transformer.ClassInfo;
import tess.mc.mixinFixer.api.CustomFixer;
import tess.mc.mixinFixer.api.FixerData;
import tess.mc.mixinFixer.api.util.MethodUtil;
import tess.mc.mixinFixer.util.Pair;
import tess.mc.mixinFixer.util.asmutil.InsnListBuilder;

import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

public class FixerEntryPoint implements MixinAnnotationAdjuster {
    public static SortedSet<CustomFixer> fixers = new TreeSet<>();

    @Override
    public AdjustableAnnotationNode adjust(List<String> targetClassNames, String mixinClassName, MethodNode handlerNode, AdjustableAnnotationNode annotationNode) {
        if (mixinClassName.contains("_mixinFixer_generated"))
            return annotationNode;
        FixerData data = FixerData.create(targetClassNames, mixinClassName, handlerNode, annotationNode);

        try {
            for (CustomFixer fixer : fixers) {
                fixer.handle(data);
            }
        } catch (Exception e) {
            try {
                data.export();
            } catch (Exception e2) {
                LogUtils.getLogger().error("Failed to export class", e2);
            }
            throw new RuntimeException("Failed to modify " + mixinClassName + "#" + data.originalName + data.originalDesc, e);
        }
        return data.annotationNode;
    }
}
