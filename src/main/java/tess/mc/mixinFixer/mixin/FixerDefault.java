package tess.mc.mixinFixer.mixin;

import com.bawnorton.mixinsquared.adjuster.tools.*;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.MethodInsnNode;
import org.spongepowered.asm.mixin.transformer.ClassInfo;
import tess.mc.mixinFixer.api.CustomFixer;
import tess.mc.mixinFixer.api.FixerData;
import tess.mc.mixinFixer.api.util.MethodUtil;
import tess.mc.mixinFixer.util.Pair;
import tess.mc.mixinFixer.util.asmutil.InsnListBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

public class FixerDefault implements CustomFixer {
    public static FixerDefault INSTANCE = new FixerDefault();

    public void handle(FixerData data) {
        if (!data.runDefault)
            return;
        if (data.annotationNode instanceof AdjustableModifyConstantNode n) {
            handleConstantNode(data, n);
            return;
        }
        if (data.annotationNode instanceof AdjustableRedirectNode n) {
            handleRedirectNode(data, n);
            return;
        }
        if (data.annotationNode instanceof AdjustableOverwriteNode n) {
            handleOverwrite(data, n);
            return;
        }
    }

    public static void handleConstantNode(FixerData data, AdjustableModifyConstantNode originalNode) {
        AdjustableModifyExpressionValueNode mde = AdjustableModifyExpressionValueNode.defaultNode(originalNode.getMethod(), List.of());
        mde.applyRefmap();
        AtomicBoolean returnOriginal = new AtomicBoolean(false);
        mde.withAt((at) -> {
            for (AdjustableConstantNode constant: originalNode.getConstant()) {
                int ordinal = constant.getOrdinal();
                at.add(AdjustableAtNode.defaultNode(AdjustableAtNode.InjectionPoint.CONSTANT).withArgs((args) -> {
                    boolean skipNext = false;
                    StringBuilder currentString = new StringBuilder();
                    for (Object obj : constant.values) {
                        if (skipNext) {
                            skipNext = false;
                            continue;
                        }
                        if ((currentString.isEmpty()) && obj instanceof String str) {
                            if (str.equals("ordinal"))
                                skipNext = true;
                            else
                                currentString.append(str);
                            continue;
                        }
                        if (!currentString.isEmpty()) {
                            currentString.append("=");
                            currentString.append(obj);
                            args.add(currentString.toString());
                            currentString = new StringBuilder();
                            continue;
                        }
                    }
                    if (args.isEmpty()) {
                        returnOriginal.set(true);
                    }
                    return args;
                }).withOrdinal((o) -> ordinal));
            }
            return at;
        });
        if (!returnOriginal.get())
            data.annotationNode = mde;
    }

    public static void handleRedirectNode(FixerData data, AdjustableRedirectNode originalNode) {
        List<MethodInsnNode> indexes = new ArrayList<>();
        String mixinClassNameAsPath = data.mixinClassName.replace(".", "/");
        for (int i = 0; i < data.handlerNode.instructions.size(); i++) {
            if (data.handlerNode.instructions.get(i) instanceof MethodInsnNode methodNode) {
                StringBuilder sb = new StringBuilder("L");
                if (methodNode.owner.equals(mixinClassNameAsPath)) {
                    ClassInfo.Method m = data.classinfo.findMethod(methodNode.name, methodNode.desc, ClassInfo.INCLUDE_ALL);
                    if (m != null && m.isInjected()) {
                        sb.append(originalNode.getAt().getTarget(),
                                1, originalNode.getAt().getTarget().indexOf(';')); //calls to a shadowed function, replacing owner by target's owner
                    } else
                        sb.append(methodNode.owner);
                } else
                    sb.append(methodNode.owner);
                sb.append(";");
                sb.append(methodNode.name);
                sb.append(methodNode.desc);
                if (sb.toString().equals(originalNode.getAt().getTarget())) {
                    indexes.add(methodNode);
                }
            }
        }

        if (!indexes.isEmpty()) {
            Type handlerNodeType = Type.getMethodType(data.handlerNode.desc);
            boolean isStatic = indexes.get(0).getOpcode() == Opcodes.INVOKESTATIC;

            String handlerNodeDescWithoutCapture = originalNode.getAt().getTarget().substring(originalNode.getAt().getTarget().indexOf('(') + 1);
            if (!isStatic)
                handlerNodeDescWithoutCapture = originalNode.getAt().getTarget().split(";")[0] + ";" + handlerNodeDescWithoutCapture;
            handlerNodeDescWithoutCapture = "(" + handlerNodeDescWithoutCapture;
            Type handlerNodeDescWithoutCaptureType = Type.getMethodType(handlerNodeDescWithoutCapture);

            String redirectedMethodDesc = originalNode.getAt().getTarget().substring(originalNode.getAt().getTarget().indexOf('('));
            Type redirectedMethodType = Type.getMethodType(redirectedMethodDesc);

            Pair<boolean[], Integer> ret = MethodUtil.addOperationToMethod(handlerNodeDescWithoutCaptureType, data.handlerNode);
            boolean[] is64b = ret.getA();
            int originalVariableIndex = ret.getB();

            // Inject instruction
            for (MethodInsnNode ins : indexes) {
                // generate instruction each time because you can't copy it easily
                InsnListBuilder ilb = new InsnListBuilder(new InsnList())
                        .iconst(handlerNodeDescWithoutCaptureType.getArgumentTypes().length)
                        .newObjectArray();
                for (int i = 0; i < handlerNodeDescWithoutCaptureType.getArgumentTypes().length; i++) {
                    if (is64b[is64b.length - 1 - i])
                        ilb.dup_x2().dup_x2();
                    else
                        ilb.dup_x1().dup_x1();
                    ilb.pop();

                    ilb.ConvertPrimitiveToObject(handlerNodeDescWithoutCaptureType.getArgumentTypes()[handlerNodeDescWithoutCaptureType.getArgumentTypes().length - 1 - i]);

                    ilb.iconst(handlerNodeDescWithoutCaptureType.getArgumentTypes().length - 1 - i);
                    ilb.dup_x1();
                    ilb.pop();
                    ilb.aastore();
                }
                ilb.loadObject(originalVariableIndex).dup_x1().pop();

                data.handlerNode.instructions.insertBefore(ins, ilb.build());

                InsnListBuilder afterCall = new InsnListBuilder(new InsnList());
                if (handlerNodeType.getReturnType().getSort() != 0) {
                    afterCall.checkCast(handlerNodeType.getReturnType())
                            .ConvertObjectToPrimitive(handlerNodeDescWithoutCaptureType.getReturnType());
                } else {
                    afterCall.pop();
                }
                data.handlerNode.instructions.insert(ins, afterCall.build());


                data.handlerNode.instructions.set(ins, new MethodInsnNode(Opcodes.INVOKEINTERFACE,
                        "com/llamalad7/mixinextras/injector/wrapoperation/Operation",
                        "call",
                        "([Ljava/lang/Object;)Ljava/lang/Object;",
                        true));
            }
            AdjustableWrapOperationNode won = AdjustableWrapOperationNode.defaultNode(originalNode.getMethod());
            won.setAt(List.of(originalNode.getAt()));
            won.setRequire(originalNode.getRequire());
            data.annotationNode = won;
            data.remapDesc();
        }
    }

    public static void handleOverwrite(FixerData data, AdjustableOverwriteNode originalNode) {
        data.isolate().increasePriority(-10);
    }
}
