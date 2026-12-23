package tess.mc.mixinFixer.api;

import com.bawnorton.mixinsquared.adjuster.tools.AdjustableOverwriteNode;
import com.bawnorton.mixinsquared.adjuster.tools.AdjustableWrapMethodNode;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.*;
import org.spongepowered.asm.mixin.transformer.ClassInfo;
import tess.mc.mixinFixer.api.util.MethodUtil;
import tess.mc.mixinFixer.util.Pair;
import tess.mc.mixinFixer.util.asmutil.InsnListBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class OverwriteHandler {
    public static int transformOverwriteIntoWrapMethod(FixerData data, String replacedMethodClass, String replacedMethodName, String replacedMethodDesc, boolean removeFirstArg) {
        if (!(data.annotationNode instanceof AdjustableOverwriteNode))
            return -1;

        List<MethodInsnNode> indexes = new ArrayList<>();
        for (int i = 0; i < data.handlerNode.instructions.size(); i++) {
            if (data.handlerNode.instructions.get(i) instanceof MethodInsnNode methodNode) {
                if (!methodNode.name.equals(replacedMethodName) || !methodNode.desc.equals(replacedMethodDesc))
                    continue;
                if (!methodNode.owner.equals(replacedMethodClass)) {
                    ClassInfo.Method m = data.classinfo.findMethod(methodNode.name, methodNode.desc, ClassInfo.INCLUDE_ALL);
                    if (m == null || !m.isInjected())
                        continue;
                    //calls to a shadowed function, searching for real owner
                    Optional<ClassInfo> cInfo = data.targetClassNames.stream().map(ClassInfo::fromCache).filter(
                            (c) -> c.findMethod(methodNode.name, methodNode.desc, ClassInfo.INCLUDE_ALL) != null).findAny();
                    if (cInfo.isEmpty())
                        continue;
                    String shadowClassName = cInfo.get().getName();
                    if (!methodNode.owner.equals(shadowClassName))
                        continue;
                }
                indexes.add(methodNode);
            }
        }
        if (indexes.isEmpty())
            return -1;

        Type handlerNodeType = Type.getMethodType(data.handlerNode.desc);

        String handlerNodeDescWithoutCapture = data.handlerNode.desc;
        Type handlerNodeDescWithoutCaptureType = Type.getMethodType(handlerNodeDescWithoutCapture);
        Type replaceMethodType = Type.getMethodType(replacedMethodDesc);

        Pair<boolean[], Integer> ret = MethodUtil.addOperationToMethod(handlerNodeDescWithoutCaptureType, data.handlerNode);
        boolean[] is64b = ret.getA();
        int originalVariableIndex = ret.getB();

        int length = replaceMethodType.getArgumentTypes().length - (removeFirstArg?1:0);
        // Inject instruction
        for (MethodInsnNode ins : indexes) {
            // generate instruction each time because you can't copy it easily
            InsnListBuilder ilb = new InsnListBuilder(new InsnList())
                    .iconst(length)
                    .newObjectArray();
            for (int i = 0; i < length; i++) {
                if (is64b[length - 1 - i])
                    ilb.dup_x2().dup_x2();
                else
                    ilb.dup_x1().dup_x1();
                ilb.pop();

                ilb.ConvertPrimitiveToObject(replaceMethodType.getArgumentTypes()[length - 1 - i]);

                ilb.iconst(length - 1 - i);
                ilb.dup_x1();
                ilb.pop();
                ilb.aastore();
            }
            if (removeFirstArg) {
                ilb.swapObject();
                ilb.pop();
            }
            ilb.loadObject(originalVariableIndex).dup_x1().pop();

            data.handlerNode.instructions.insertBefore(ins, ilb.build());

            InsnListBuilder afterCall = new InsnListBuilder(new InsnList());
            if (handlerNodeType.getReturnType().getSort() != 0) {
                afterCall.checkCast(handlerNodeType.getReturnType())
                        .ConvertObjectToPrimitive(replaceMethodType.getReturnType());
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
        data.annotationNode = AdjustableWrapMethodNode.defaultNode(List.of(data.handlerNode.name));
        data.remapDesc();
        return originalVariableIndex;
    }

    /*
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
    * */
}
