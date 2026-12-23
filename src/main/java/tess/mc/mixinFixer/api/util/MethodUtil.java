package tess.mc.mixinFixer.api.util;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.*;
import tess.mc.mixinFixer.util.Pair;
import tess.mc.mixinFixer.util.asmutil.Asmutil;

import java.util.List;

public class MethodUtil {

    public static Pair<boolean[], Integer> addOperationToMethod(Type handlerNodeDescWithoutCaptureType, MethodNode handlerNode) {
        Type handlerNodeType = Type.getMethodType(handlerNode.desc);
        String handlerNodeDescWithoutCapture = handlerNodeDescWithoutCaptureType.getDescriptor();

        boolean[] is64b = new boolean[handlerNodeDescWithoutCaptureType.getArgumentTypes().length];
        for (int i = 0; i < is64b.length; i++) {
            String desc = handlerNodeDescWithoutCaptureType.getArgumentTypes()[i].getDescriptor();
            is64b[i] = Asmutil.is64b(desc.charAt(0));
        }

        //  Modify desc & signature
        String originalTypeDesc = "Lcom/llamalad7/mixinextras/injector/wrapoperation/Operation;";
        String originalTypeSignature = "Lcom/llamalad7/mixinextras/injector/wrapoperation/Operation<" +
                (handlerNode.signature == null?
                        "L" + Asmutil.primitiveToClass(handlerNodeType.getReturnType().toString()) + ";":
                        handlerNode.signature.substring(handlerNode.signature.indexOf(')') + 1)
                ) + ">;";

        String methodParameterDesc = handlerNodeDescWithoutCapture.split("\\(")[1].split("\\)")[0];
        handlerNode.desc = handlerNode.desc.substring(0, methodParameterDesc.length() + 1) +
                originalTypeDesc +
                handlerNode.desc.substring(methodParameterDesc.length() + 1);

        int addedSignatureLength = 1;
        if (handlerNode.signature == null)
            handlerNode.signature = handlerNode.desc;
        else {
            String signatureCopy = handlerNode.signature;
            while (signatureCopy.indexOf('<') != -1 && signatureCopy.indexOf('<') < methodParameterDesc.length()) {
                int index1 = signatureCopy.indexOf('<');
                int index2 = signatureCopy.indexOf('>');
                String temp = signatureCopy.substring(index1, index2);
                addedSignatureLength += temp.length() + 1;
                signatureCopy = signatureCopy.substring(0, index1) + signatureCopy.substring(index2 + 1);
            }
        }
        handlerNode.signature = handlerNode.signature.substring(0, methodParameterDesc.length() + addedSignatureLength) +
                originalTypeSignature +
                handlerNode.signature.substring(methodParameterDesc.length() + addedSignatureLength);

        //Add optional parameter info
        int originalParameterIndex = handlerNodeDescWithoutCaptureType.getArgumentTypes().length;
        if (handlerNode.parameters != null)
            handlerNode.parameters.add(originalParameterIndex, new ParameterNode("original", 0));


        int originalVariableIndex = Asmutil.getVariableIndexOffsetFromDesc(handlerNodeDescWithoutCaptureType.getDescriptor()) + (((handlerNode.access & Opcodes.ACC_STATIC) > 0)?0:1);

        //  Add optional localVariable
        if (handlerNode.localVariables != null) {
            for (LocalVariableNode n : handlerNode.localVariables) {
                if (n.index >= originalVariableIndex)
                    n.index++;
            }
            LocalVariableNode originalVariable = new LocalVariableNode("original",
                    "Lcom/llamalad7/mixinextras/injector/wrapoperation/Operation;",
                    originalTypeSignature, (LabelNode) handlerNode.instructions.getFirst(),
                    (LabelNode) handlerNode.instructions.getLast(),
                    originalVariableIndex);
            handlerNode.localVariables.add(originalVariable);
        }


        if (handlerNode.visibleParameterAnnotations != null) {
            List<AnnotationNode>[] visibleParameterAnnotations = handlerNode.visibleParameterAnnotations;
            handlerNode.visibleParameterAnnotations = new List[handlerNodeType.getArgumentTypes().length + 1];
            handlerNode.visibleParameterAnnotations[originalParameterIndex] = null;
            System.arraycopy(visibleParameterAnnotations, 0, handlerNode.visibleParameterAnnotations, 0, originalParameterIndex);
            System.arraycopy(visibleParameterAnnotations, originalParameterIndex, handlerNode.visibleParameterAnnotations, originalParameterIndex + 1, visibleParameterAnnotations.length - originalParameterIndex);
        }

        if (handlerNode.invisibleParameterAnnotations != null) {
            List<AnnotationNode>[] invisibleParameterAnnotations = handlerNode.invisibleParameterAnnotations;
            handlerNode.invisibleParameterAnnotations = new List[handlerNodeType.getArgumentTypes().length + 1];
            handlerNode.invisibleParameterAnnotations[originalParameterIndex] = null;
            System.arraycopy(invisibleParameterAnnotations, 0, handlerNode.invisibleParameterAnnotations, 0, originalParameterIndex);
            System.arraycopy(invisibleParameterAnnotations, originalParameterIndex, handlerNode.invisibleParameterAnnotations, originalParameterIndex + 1, invisibleParameterAnnotations.length - originalParameterIndex);
        }

        for (int i = 0; i < handlerNode.instructions.size(); i++) {
            if (handlerNode.instructions.get(i) instanceof VarInsnNode varNode && varNode.var >= originalVariableIndex)
                varNode.var++;
            else if (handlerNode.instructions.get(i) instanceof IincInsnNode iincNode && iincNode.var >= originalParameterIndex)
                iincNode.var++;
        }

        return new Pair<>(is64b, originalVariableIndex);
    }
}
