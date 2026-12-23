package tess.mc.mixinFixer.mixin;

import com.mojang.logging.LogUtils;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.logging.ILogger;
import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.mixin.extensibility.IMixinConfig;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.mixin.transformer.IMixinTransformer;
import org.spongepowered.asm.mixin.transformer.ext.IClassGenerator;
import org.spongepowered.asm.mixin.transformer.ext.IExtension;
import org.spongepowered.asm.mixin.transformer.ext.ITargetClassContext;
import tess.mc.mixinFixer.internal.MixinInternal;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.*;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class FixerExtension implements IExtension, IClassGenerator {
    public static Map<IMixinInfo, List<Consumer<IMixinInfo>>> needFix = new HashMap<>();
    public static FixerExtension INSTANCE = new FixerExtension();

    @Override
    public boolean checkActive(MixinEnvironment mixinEnvironment) {
        return true;
    }

    @Override
    public void preApply(ITargetClassContext iTargetClassContext) {
        SortedSet<IMixinInfo> mixins = MixinInternal.TargetClassContextInternal.mixins.get(iTargetClassContext);
        Set<IMixinConfig> configs = MixinInternal.ClassInfoInternal.mixins.get(iTargetClassContext.getClassInfo()).stream().map((c) -> c.getConfig()).collect(Collectors.toSet());
        configs.forEach((c) -> {
            if (!MixinInternal.MixinConfigInternal.pendingMixins.get(c).isEmpty()) {
                mixins.addAll(MixinInternal.MixinConfigInternal.pendingMixins.get(c));
                boolean req = MixinInternal.MixinConfigInternal.required.get(c);
                MixinInternal.MixinConfigInternal.required.set(c, false);
                ILogger originalLogger = MixinInternal.MixinConfigInternal.logger.get(c);
                MixinInternal.MixinConfigInternal.logger.set(c, (ILogger) Proxy.newProxyInstance(FixerExtension.class.getClassLoader(), new Class[]{ILogger.class}, (proxy, method, args) -> {
                    if (method.getName().equals("error") && ((String)args[0]).endsWith(" was not found") && ((String)args[0]).startsWith("The specified mixin ")) {
                        return null;
                    }
                    Method oMethod = ILogger.class.getMethod(method.getName(), method.getParameterTypes());
                    oMethod.setAccessible(true);
                    return oMethod.invoke(originalLogger, args);
                }));
                MixinInternal.MixinConfigInternal.prepareMixins.invoke(c, "MixinFixer isolation", List.of("notARealClassIHopePlsDontNameAClassWithThisExactNameImNotSureWhatIsGoingToHappen"), true, ((IMixinTransformer) MixinEnvironment.getDefaultEnvironment().getActiveTransformer()).getExtensions());

                MixinInternal.MixinConfigInternal.logger.set(c, originalLogger);
                MixinInternal.MixinConfigInternal.required.set(c, req);

            }
        });
        needFix.forEach((i, cs) -> {
            for (Consumer<IMixinInfo> c : cs) {
                c.accept(i);
            }
        });
        needFix.clear();
        mixins.forEach((i) -> {
            try {
                MixinInternal.MixinInfoInternal.extensions.get(i).export(i.getConfig().getEnvironment(), "mixin." + i.getClassName(), false, i.getClassNode(0));
            } catch (Exception e) {
                LogUtils.getLogger().error("Failed to export mixin class", e);
            }
        });
    }

    @Override
    public void postApply(ITargetClassContext iTargetClassContext) {

    }

    @Override
    public void export(MixinEnvironment mixinEnvironment, String s, boolean b, ClassNode classNode) {

    }

    @Override
    public String getName() {
        return "Fixer";
    }

    @Override
    public boolean generate(String s, ClassNode classNode) {
        return false;
    }
}
