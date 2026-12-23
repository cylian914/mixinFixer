package tess.mc.mixinFixer.internal;

import com.bawnorton.mixinsquared.reflection.FieldReference;
import com.bawnorton.mixinsquared.reflection.MethodReference;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.logging.ILogger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.extensibility.IMixinConfig;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.mixin.transformer.ClassInfo;
import org.spongepowered.asm.mixin.transformer.ext.Extensions;
import org.spongepowered.asm.mixin.transformer.ext.ITargetClassContext;
import org.spongepowered.asm.service.IMixinService;
import org.spongepowered.asm.service.ISyntheticClassInfo;
import org.spongepowered.asm.service.ISyntheticClassRegistry;
import org.spongepowered.asm.service.MixinService;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Set;
import java.util.SortedSet;

public class MixinInternal {
    static Class<?> MixinInfoClass;
    static Class<?> MixinInfoStateClass;
    static Class<?> MixinConfigClass;
    static Class<?> PluginHandleClass;
    static Class<?> SyntheticClassRegistryClass;
    static Class<?> TargetClassContextClass;
    static {
        try {
            MixinInfoClass = MixinInternal.class.getClassLoader().loadClass("org.spongepowered.asm.mixin.transformer.MixinInfo");
            MixinInfoStateClass = MixinInternal.class.getClassLoader().loadClass("org.spongepowered.asm.mixin.transformer.MixinInfo$State");
            MixinConfigClass = MixinInternal.class.getClassLoader().loadClass("org.spongepowered.asm.mixin.transformer.MixinConfig");
            PluginHandleClass = MixinInternal.class.getClassLoader().loadClass("org.spongepowered.asm.mixin.transformer.PluginHandle");
            SyntheticClassRegistryClass = MixinInternal.class.getClassLoader().loadClass("org.spongepowered.asm.mixin.transformer.SyntheticClassRegistry");
            TargetClassContextClass = MixinInternal.class.getClassLoader().loadClass("org.spongepowered.asm.mixin.transformer.TargetClassContext");
        } catch (Throwable e) {
            throw new RuntimeException(e);
        }
    }
    public static class MixinInfoInternal {
        public static FieldReference<Integer> priority = new FieldReference<>(MixinInfoClass, "priority");
        public static FieldReference<IMixinService> service = new FieldReference<>(MixinInfoClass, "service");
        public static FieldReference<Extensions> extensions = new FieldReference<>(MixinInfoClass, "extensions");
        public static FieldReference<Object> plugin = new FieldReference<>(MixinInfoClass, "plugin");
        public static MethodReference<Object> getState = new MethodReference<>(MixinInfoClass, "getState");

        public static IMixinInfo createNew(IMixinService service, IMixinConfig parent, String name, Object plugin, boolean ignorePlugin, Extensions extensions) {
            try {
                Constructor<?> constructor = MixinInfoClass.getDeclaredConstructors()[0];
                constructor.setAccessible(true);
                return (IMixinInfo) constructor.newInstance(service, MixinConfigClass.cast(parent), name, PluginHandleClass.cast(plugin), ignorePlugin, extensions);
            } catch (Throwable e) {
                throw new RuntimeException(e);
            }
        }
        public static class StateInternal {
            public static FieldReference<ClassNode> classNode = new FieldReference<>(MixinInfoStateClass, "classNode");
        }
    }
    public static class ClassInfoInternal {
        public static MethodReference<ClassInfo> fromClassNode = new MethodReference<>(ClassInfo.class, "fromClassNode", ClassNode.class);
        public static MethodReference<Void> addMixin = new MethodReference<>(ClassInfo.class, "addMixin", MixinInfoClass);
        public static FieldReference<Set<IMixinInfo>> mixins = new FieldReference<>(ClassInfo.class, "mixins");
    }
    public static class SyntheticClassInfoInternal {
        public static MethodReference<ClassInfo> registerSyntheticClass = new MethodReference<>(SyntheticClassRegistryClass, "registerSyntheticClass", ISyntheticClassInfo.class);
    }
    public static class MixinConfigInternal {
        public static FieldReference<List<IMixinInfo>> pendingMixins = new FieldReference<>(MixinConfigClass, "pendingMixins");
        public static FieldReference<Boolean> required = new FieldReference<>(MixinConfigClass, "required");
        public static FieldReference<ILogger> logger = new FieldReference<>(MixinConfigClass, "logger");
        public static MethodReference<Void> prepareMixins = new MethodReference<>(MixinConfigClass, "prepareMixins", String.class, List.class, boolean.class, Extensions.class);
    }
    public static class TargetClassContextInternal {
        public static FieldReference<SortedSet<IMixinInfo>> mixins = new FieldReference<>(TargetClassContextClass, "mixins");
    }
}
