package tess.mc.mixinFixer.api;

import com.bawnorton.mixinsquared.adjuster.tools.AdjustableAnnotationNode;
import com.bawnorton.mixinsquared.adjuster.tools.type.MethodListAnnotationNode;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.*;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.mixin.transformer.ClassInfo;
import org.spongepowered.asm.service.IClassBytecodeProvider;
import org.spongepowered.asm.service.IClassTracker;
import org.spongepowered.asm.service.IMixinService;
import org.spongepowered.asm.service.MixinService;
import tess.mc.mixinFixer.internal.MixinInternal;
import tess.mc.mixinFixer.mixin.FixerExtension;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class FixerData {
    public List<String> targetClassNames;
    public String mixinClassName;
    public MethodNode handlerNode;
    public AdjustableAnnotationNode annotationNode;
    public ClassInfo classinfo;
    public ClassInfo.Method classInfoMethod;
    public Map<String, ClassInfo.Method> targetMethods;
    public String originalName;
    public String originalDesc;
    public boolean exportLater = false;
    public boolean runDefault = true;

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
        this.originalDesc = handlerNode.desc;
        this.originalName = handlerNode.name;
    }

    public void setPriority(IMixinInfo info, int priority) {
        try {
            MixinInternal.MixinInfoInternal.priority.set(info, priority);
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

    public void remapDesc() {
        classInfoMethod.remapTo(handlerNode.desc);
    }


    private static Type SHADOW_TYPE = Type.getType(Shadow.class);
    public FixerData isolate() {
        this.exportLater = true;
        IMixinInfo oldInfo = getMixinInfo();
        ClassNode oldClass = oldInfo.getClassNode(0);
        ClassNode newMixin = new ClassNode();
        oldClass.accept(newMixin);
        FixerExtension.needFix.computeIfAbsent(oldInfo, (l) -> new ArrayList<>()).add((i) -> {
            ClassNode inState = MixinInternal.MixinInfoInternal.StateInternal.classNode.get(MixinInternal.MixinInfoInternal.getState.invoke(i));
            inState.methods.remove(handlerNode);
        });
        String appendName = classInfoMethod.getName() + classInfoMethod.getDesc().replace("/", "_").replace("(", "").replace(")", "").replace(";", "") + "_mixinFixer_generated";
        newMixin.name = oldClass.name + "/" + appendName;
        newMixin.methods.removeIf((m) ->
                !((m.name.equals(handlerNode.name) && m.desc.equals(handlerNode.desc))
                || Stream.concat(m.visibleAnnotations!=null?m.visibleAnnotations.stream():Stream.empty(), m.invisibleAnnotations!=null?m.invisibleAnnotations.stream():Stream.empty()).anyMatch((a) -> a.desc.equals(SHADOW_TYPE.getDescriptor()))));
        MethodNode isolatedNode = newMixin.methods.stream().filter(m -> m.name.equals(handlerNode.name) && m.desc.equals(handlerNode.desc)).findAny().get();
        for (AbstractInsnNode isn : isolatedNode.instructions) {
            if (isn instanceof MethodInsnNode misn && misn.owner.equals(oldClass.name))
                misn.owner = newMixin.name;
            else if (isn instanceof FieldInsnNode fisn && fisn.owner.equals(oldClass.name)) {
                fisn.owner = newMixin.name;
            } else if (isn instanceof InvokeDynamicInsnNode disn) {
                for (int i = 0; i < disn.bsmArgs.length; i++) {
                    if (disn.bsmArgs[i] instanceof Handle h && h.getOwner().equals(oldClass.name))
                        disn.bsmArgs[i] = new Handle(h.getTag(), newMixin.name, h.getName(), h.getDesc(), h.isInterface());
                }
            }
        }

        IClassBytecodeProvider bytecodeProxy = (IClassBytecodeProvider)Proxy.newProxyInstance(FixerData.class.getClassLoader(), new Class[]{IClassBytecodeProvider.class}, (proxy, method, args) -> {
            if (args.length > 0 && args[0] instanceof String className && className.endsWith("_mixinFixer_generated")) {
                return newMixin;
            }
            Method original = MixinService.getService().getBytecodeProvider().getClass().getMethod(method.getName(), method.getParameterTypes());
            original.setAccessible(true);
            return original.invoke(MixinService.getService().getBytecodeProvider(), args);
        });
        IClassTracker trackerProxy = (IClassTracker)Proxy.newProxyInstance(FixerData.class.getClassLoader(), new Class[]{IClassTracker.class}, (proxy, method, args) -> {
            if (method.getName().equals("isClassLoaded") && args[0] instanceof String s && oldInfo.getTargetClasses().stream().anyMatch((it) -> it.equals(s.replace(".", "/")))) {
                return false;
            }
            Method original = MixinService.getService().getClassTracker().getClass().getMethod(method.getName(), method.getParameterTypes());
            original.setAccessible(true);
            return original.invoke(MixinService.getService().getClassTracker(), args);
        });
        IMixinService serviceProxy = (IMixinService)Proxy.newProxyInstance(FixerData.class.getClassLoader(), new Class[]{IMixinService.class}, (proxy, method, args) -> {
            if (method.getName().equals("getBytecodeProvider")) {
                return bytecodeProxy;
            } else if (method.getName().equals("getClassTracker")) {
                return trackerProxy;
            }
            Method original = MixinService.getService().getClass().getMethod(method.getName(), method.getParameterTypes());
            original.setAccessible(true);
            return original.invoke(MixinService.getService(), args);
        });
        FixerSynthClassInfo synth = new FixerSynthClassInfo(oldInfo, oldClass.name + "/" + appendName);
        MixinInternal.SyntheticClassInfoInternal.registerSyntheticClass.invoke(MixinInternal.MixinInfoInternal.extensions.get(oldInfo).getSyntheticClassRegistry(), synth);
        IMixinInfo newMixinInfo = MixinInternal.MixinInfoInternal.createNew(
                serviceProxy,
                oldInfo.getConfig(),
                oldInfo.getName() + "." + appendName,
                MixinInternal.MixinInfoInternal.plugin.get(oldInfo),
                true, //TODO make it false
                MixinInternal.MixinInfoInternal.extensions.get(oldInfo));
        MixinInternal.MixinInfoInternal.service.set(newMixinInfo, MixinService.getService());
        MixinInternal.ClassInfoInternal.fromClassNode.invoke(null, newMixinInfo.getClassNode(0));
        List<IMixinInfo> pending = MixinInternal.MixinConfigInternal.pendingMixins.get(oldInfo.getConfig());
        pending.add(newMixinInfo);
        FixerData newData = create(this.targetClassNames, newMixinInfo.getClassName(), handlerNode, annotationNode);
        this.annotationNode = null;
        newData.export();
        return newData;
    }

    public void exportIfDebug() {
        export(false);
    }

    public void export() {
        export(true);
    }

    public void export(boolean force) {
        MixinInternal.MixinInfoInternal.extensions.get(this.getMixinInfo()).export(this.getMixinInfo().getConfig().getEnvironment(), this.mixinClassName, force, this.getMixinInfo().getClassNode(0));
    }
}
