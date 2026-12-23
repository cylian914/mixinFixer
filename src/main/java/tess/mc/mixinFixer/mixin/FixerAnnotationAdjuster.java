package tess.mc.mixinFixer.mixin;

import com.bawnorton.mixinsquared.adjuster.tools.*;
import com.bawnorton.mixinsquared.api.MixinAnnotationAdjuster;
import com.mojang.logging.LogUtils;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.*;
import org.spongepowered.asm.mixin.transformer.ClassInfo;
import tess.mc.mixinFixer.api.FixerData;
import tess.mc.mixinFixer.util.asmutil.Asmutil;
import tess.mc.mixinFixer.util.asmutil.InsnListBuilder;

import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

public class FixerAnnotationAdjuster implements MixinAnnotationAdjuster {
    @Override
    public AdjustableAnnotationNode adjust(List<String> targetClassNames, String mixinClassName, MethodNode handlerNode, AdjustableAnnotationNode annotationNode) {
        if (mixinClassName.contains("_mixinFixer_generated"))
            return annotationNode;
        FixerData data = FixerData.create(targetClassNames, mixinClassName, handlerNode, annotationNode);
        try {
            handle(data);
        } catch (Exception e) {
            try {
                data.export();
            } catch (Exception e2) {
                LogUtils.getLogger().error("Failed to export class", e2);
            }
            throw new RuntimeException("Failed to modify " + mixinClassName + "#" + data.originalName + data.originalDesc, e);
        }
        try {
            data.exportIfDebug();
        } catch (Exception e) {
            LogUtils.getLogger().error("Failed to export class", e);
        }
        return data.annotationNode;
    }

    public void handle(FixerData data) {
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

    public void handleConstantNode(FixerData data, AdjustableModifyConstantNode originalNode) {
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

    public void handleRedirectNode(FixerData data, AdjustableRedirectNode originalNode) {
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

            boolean[] is64b = new boolean[handlerNodeDescWithoutCaptureType.getArgumentTypes().length];
            for (int i = 0; i < is64b.length; i++) {
                String desc = handlerNodeDescWithoutCaptureType.getArgumentTypes()[i].getDescriptor();
                is64b[i] = Asmutil.is64b(desc.charAt(0));
            }

            //  Modify desc & signature
            String originalTypeDesc = "Lcom/llamalad7/mixinextras/injector/wrapoperation/Operation;";
            String originalTypeSignature = "Lcom/llamalad7/mixinextras/injector/wrapoperation/Operation<" +
                    (data.handlerNode.signature == null?
                        "L" + Asmutil.primitiveToClass(handlerNodeType.getReturnType().toString()) + ";":
                        data.handlerNode.signature.substring(data.handlerNode.signature.indexOf(')') + 1)
                    ) + ">;";

            String methodParameterDesc = handlerNodeDescWithoutCapture.split("\\(")[1].split("\\)")[0];
            data.handlerNode.desc = data.handlerNode.desc.substring(0, methodParameterDesc.length() + 1) +
                    originalTypeDesc +
                    data.handlerNode.desc.substring(methodParameterDesc.length() + 1);

            int addedSignatureLength = 1;
            if (data.handlerNode.signature == null)
                data.handlerNode.signature = data.handlerNode.desc;
            else {
                String signatureCopy = data.handlerNode.signature;
                while (signatureCopy.indexOf('<') != -1 && signatureCopy.indexOf('<') < methodParameterDesc.length()) {
                    int index1 = signatureCopy.indexOf('<');
                    int index2 = signatureCopy.indexOf('>');
                    String temp = signatureCopy.substring(index1, index2);
                    addedSignatureLength += temp.length() + 1;
                    signatureCopy = signatureCopy.substring(0, index1) + signatureCopy.substring(index2 + 1);
                }
            }
            data.handlerNode.signature = data.handlerNode.signature.substring(0, methodParameterDesc.length() + addedSignatureLength) +
                    originalTypeSignature +
                    data.handlerNode.signature.substring(methodParameterDesc.length() + addedSignatureLength);

            //Add optional parameter info
            int originalParameterIndex = handlerNodeDescWithoutCaptureType.getArgumentTypes().length;
            if (data.handlerNode.parameters != null)
                data.handlerNode.parameters.add(originalParameterIndex, new ParameterNode("original", 0));


            int originalVariableIndex = Asmutil.getVariableIndexOffsetFromDesc(handlerNodeDescWithoutCaptureType.getDescriptor()) + (((data.handlerNode.access & Opcodes.ACC_STATIC) > 0)?0:1);

            //  Add optional localVariable
            if (data.handlerNode.localVariables != null) {
                for (LocalVariableNode n : data.handlerNode.localVariables) {
                    if (n.index >= originalVariableIndex)
                        n.index++;
                }
                LocalVariableNode originalVariable = new LocalVariableNode("original",
                        "Lcom/llamalad7/mixinextras/injector/wrapoperation/Operation;",
                        originalTypeSignature, (LabelNode) data.handlerNode.instructions.getFirst(),
                        (LabelNode) data.handlerNode.instructions.getLast(),
                        originalVariableIndex);
                data.handlerNode.localVariables.add(originalVariable);
            }


            if (data.handlerNode.visibleParameterAnnotations != null) {
                List<AnnotationNode>[] visibleParameterAnnotations = data.handlerNode.visibleParameterAnnotations;
                data.handlerNode.visibleParameterAnnotations = new List[handlerNodeType.getArgumentTypes().length + 1];
                data.handlerNode.visibleParameterAnnotations[originalParameterIndex] = null;
                System.arraycopy(visibleParameterAnnotations, 0, data.handlerNode.visibleParameterAnnotations, 0, originalParameterIndex);
                System.arraycopy(visibleParameterAnnotations, originalParameterIndex, data.handlerNode.visibleParameterAnnotations, originalParameterIndex + 1, visibleParameterAnnotations.length - originalParameterIndex);
            }

            if (data.handlerNode.invisibleParameterAnnotations != null) {
                List<AnnotationNode>[] invisibleParameterAnnotations = data.handlerNode.invisibleParameterAnnotations;
                data.handlerNode.invisibleParameterAnnotations = new List[handlerNodeType.getArgumentTypes().length + 1];
                data.handlerNode.invisibleParameterAnnotations[originalParameterIndex] = null;
                System.arraycopy(invisibleParameterAnnotations, 0, data.handlerNode.invisibleParameterAnnotations, 0, originalParameterIndex);
                System.arraycopy(invisibleParameterAnnotations, originalParameterIndex, data.handlerNode.invisibleParameterAnnotations, originalParameterIndex + 1, invisibleParameterAnnotations.length - originalParameterIndex);
            }

            for (int i = 0; i < data.handlerNode.instructions.size(); i++) {
                if (data.handlerNode.instructions.get(i) instanceof VarInsnNode varNode && varNode.var >= originalVariableIndex)
                    varNode.var++;
                else if (data.handlerNode.instructions.get(i) instanceof IincInsnNode iincNode && iincNode.var >= originalParameterIndex)
                    iincNode.var++;
            }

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

    public void handleOverwrite(FixerData data, AdjustableOverwriteNode originalNode) {
        data.isolate().increasePriority(-10);
    }
}
