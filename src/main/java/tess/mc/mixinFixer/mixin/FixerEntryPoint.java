package tess.mc.mixinFixer.mixin;

import com.bawnorton.mixinsquared.adjuster.tools.*;
import com.bawnorton.mixinsquared.api.MixinAnnotationAdjuster;
import com.mojang.logging.LogUtils;
import org.objectweb.asm.tree.*;
import tess.mc.mixinFixer.api.CustomFixer;
import tess.mc.mixinFixer.api.FixerData;
import java.util.*;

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
