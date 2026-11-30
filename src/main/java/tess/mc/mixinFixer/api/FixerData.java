package tess.mc.mixinFixer.api;

import com.bawnorton.mixinsquared.adjuster.tools.AdjustableAnnotationNode;
import com.bawnorton.mixinsquared.adjuster.tools.AdjustableOverwriteNode;
import com.bawnorton.mixinsquared.adjuster.tools.AdjustableWrapOperationNode;
import com.bawnorton.mixinsquared.adjuster.tools.type.MethodListAnnotationNode;
import com.bawnorton.mixinsquared.reflection.FieldReference;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.*;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.mixin.transformer.ClassInfo;
import tess.mc.mixinFixer.util.asmutil.Asmutil;
import tess.mc.mixinFixer.util.asmutil.InsnListBuilder;

import java.lang.reflect.Field;
import java.util.*;
import java.util.stream.Collectors;

public class FixerData {
    public List<String> targetClassNames;
    public String mixinClassName;
    public MethodNode handlerNode;
    public AdjustableAnnotationNode annotationNode;
    public ClassInfo classinfo;
    public ClassInfo.Method classInfoMethod;
    public Map<String, ClassInfo.Method> targetMethods;

    public static FixerData create(List<String> targetClassNames, String mixinClassName, MethodNode handlerNode, AdjustableAnnotationNode annotationNode) {
        ClassInfo ci = ClassInfo.fromCache(mixinClassName);
        ClassInfo.Method method = ci.findMethod(handlerNode);
        Map<String, ClassInfo.Method> toInjectMethod = null;
        if (annotationNode instanceof MethodListAnnotationNode mad) {
            Map<String, List<String>> methodNameAndDescMap = new HashMap<>();
            for (String methodAndMaybeDesc : mad.getMethod()) {
                if (methodAndMaybeDesc.contains("(")) {
                    int index = methodAndMaybeDesc.indexOf("(");
                    methodNameAndDescMap.computeIfAbsent(methodAndMaybeDesc.substring(0, index), k -> new ArrayList<>())
                            .add(methodAndMaybeDesc.substring(index));
                } else {
                    methodNameAndDescMap.put(methodAndMaybeDesc, null);
                }
            }
            toInjectMethod = targetClassNames.stream().map(ClassInfo::fromCache).map((c) -> {
                Optional<ClassInfo.Method> m = c.getMethods().stream().filter((cl) -> {
                    if (methodNameAndDescMap.containsKey(cl.getName())) {
                        List<String> descs = methodNameAndDescMap.get(cl.getName());
                        if (descs == null)
                            return true;
                        for (String desc : descs) {
                            if (desc.equals(cl.getDesc()))
                                return true;
                        }
                    }
                    return false;
                }).findFirst();
                return m.map(value -> new AbstractMap.SimpleImmutableEntry<>(c.getName().replace("/", "."), value)).orElse(null);
            }).filter(Objects::nonNull).collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
        }

        return new FixerData(targetClassNames, mixinClassName, handlerNode, annotationNode, ci, method, toInjectMethod);
    }

    public FixerData(List<String> targetClassNames, String mixinClassName, MethodNode handlerNode,
                     AdjustableAnnotationNode annotationNode, ClassInfo classinfo, ClassInfo.Method classInfoMethod, Map<String, ClassInfo.Method> targetMethods) {
        this.targetClassNames = targetClassNames;
        this.mixinClassName = mixinClassName;
        this.handlerNode = handlerNode;
        this.annotationNode = annotationNode;
        this.classinfo = classinfo;
        this.classInfoMethod = classInfoMethod;
        this.targetMethods = targetMethods;
    }

    public void setPriority(IMixinInfo info, int priority) {
        try {
            Field getMixinPriorityField = info.getClass().getDeclaredField("priority");
            getMixinPriorityField.setAccessible(true);
            getMixinPriorityField.set(info, priority);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public void setPriority(int priority) {
        setPriority(getMixinInfo(), priority);
    }

    public void increasePriority(int priority) {
        IMixinInfo info = getMixinInfo();
        setPriority(info, info.getPriority() + priority);
    }

    private IMixinInfo mixinInfoCache = null;
    public IMixinInfo getMixinInfo() {
        if (mixinInfoCache != null)
            return mixinInfoCache;

        try {
            Field getMixinInfoField = this.classinfo.getClass().getDeclaredField("mixin");
            getMixinInfoField.setAccessible(true);
            return mixinInfoCache = (IMixinInfo)getMixinInfoField.get(this.classinfo);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
