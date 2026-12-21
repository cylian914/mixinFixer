package tess.mc.mixinFixer.internal;

import com.bawnorton.mixinsquared.reflection.FieldReference;
import com.bawnorton.mixinsquared.reflection.MethodReference;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfig;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.mixin.transformer.ClassInfo;
import org.spongepowered.asm.mixin.transformer.ext.Extensions;
import org.spongepowered.asm.service.IMixinService;

public class MixinInternal {
    static Class<?> MixinInfoClass;
    static Class<?> MixinConfigClass;
    static Class<?> PluginHandleClass;
    static {
        try {
            MixinInfoClass = MixinInternal.class.getClassLoader().loadClass("org.spongepowered.asm.mixin.transformer.MixinInfo");
            MixinConfigClass = MixinInternal.class.getClassLoader().loadClass("org.spongepowered.asm.mixin.transformer.MixinConfig");
            PluginHandleClass = MixinInternal.class.getClassLoader().loadClass("org.spongepowered.asm.mixin.transformer.PluginHandle");
        } catch (Throwable e) {
            throw new RuntimeException(e);
        }
    }

    public static class MixinInfoInternal {
        public static FieldReference<Integer> priority = new FieldReference<>(MixinInfoClass, "priority");
        public static FieldReference<IMixinService> service = new FieldReference<>(MixinInfoClass, "service");
        public static FieldReference<Extensions> extensions = new FieldReference<>(MixinInfoClass, "extensions");
        public static FieldReference<Object> plugin = new FieldReference<>(MixinInfoClass, "plugin");

        public static IMixinInfo createNew(IMixinService service, IMixinConfig parent, String name, Object plugin, boolean ignorePlugin, Extensions extensions) {
            try {
                return (IMixinInfo) MixinInfoClass.getDeclaredConstructors()[0].newInstance(service, MixinConfigClass.cast(parent), name, PluginHandleClass.cast(plugin), ignorePlugin, extensions);
            } catch (Throwable e) {
                throw new RuntimeException(e);
            }
        }
    }


    public static class ClassInfoInternal {
        public static MethodReference<ClassInfo> fromClassNode = new MethodReference<>(ClassInfo.class, "fromClassNode", ClassNode.class);

    }


}
