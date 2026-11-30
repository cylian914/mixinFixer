package tess.mc.mixinFixer.util.asmutil;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.*;

import javax.annotation.Nullable;
import java.util.function.BiFunction;

public class InsnListBuilder {
    private InsnList original;

    public InsnListBuilder() {
        this(new InsnList());
    }

    public InsnListBuilder(InsnList original) {
        this.original = original;
    }

    public InsnList build() {
        return original;
    }

    public InsnListBuilder iconst(final int intValue) {
        if (intValue >= -1 && intValue <= 5) {
            original.add(new InsnNode(Opcodes.ICONST_0 + intValue));
        } else if (intValue >= Byte.MIN_VALUE && intValue <= Byte.MAX_VALUE) {
            original.add(new IntInsnNode(Opcodes.BIPUSH, intValue));
        } else if (intValue >= Short.MIN_VALUE && intValue <= Short.MAX_VALUE) {
            original.add(new IntInsnNode(Opcodes.SIPUSH, intValue));
        } else {
            original.add(new LdcInsnNode(intValue));
        }
        return this;
    }

    public InsnListBuilder newString(String string) {
        original.add(new LdcInsnNode(string));
        return this;
    }

    public InsnListBuilder pushNull() {
        original.add(new InsnNode(Opcodes.ACONST_NULL));
        return this;
    }

    public InsnListBuilder pushClass(String type) {
        return this.pushClass(Type.getType("L" + type + ";"));
    }

    public InsnListBuilder pushClass(Type type) {
        original.add(new LdcInsnNode(type));
        return this;
    }

    public InsnListBuilder checkCast(Type type) {
        this.checkCast(Asmutil.primitiveToClass(type.toString()));
        return this;
    }

    public InsnListBuilder checkCast(String type) {
        original.add(new TypeInsnNode(Opcodes.CHECKCAST, type));
        return this;
    }

    public InsnListBuilder newObjectArray() {
        original.add(new TypeInsnNode(Opcodes.ANEWARRAY, Type.getInternalName(Object.class)));
        return this;
    }

    public InsnListBuilder dup() {
        original.add(new InsnNode(Opcodes.DUP));
        return this;
    }

    public InsnListBuilder dup_x1() {
        original.add(new InsnNode(Opcodes.DUP_X1));
        return this;
    }

    public InsnListBuilder dup_x2() {
        original.add(new InsnNode(Opcodes.DUP_X2));
        return this;
    }

    public InsnListBuilder dup2() {
        original.add(new InsnNode(Opcodes.DUP2));
        return this;
    }

    public InsnListBuilder dup2_x1() {
        original.add(new InsnNode(Opcodes.DUP2_X1));
        return this;
    }

    public InsnListBuilder dup2_x2() {
        original.add(new InsnNode(Opcodes.DUP2_X2));
        return this;
    }

    public InsnListBuilder pop() {
        original.add(new InsnNode(Opcodes.POP));
        return this;
    }

    public InsnListBuilder pop2() {
        original.add(new InsnNode(Opcodes.POP2));
        return this;
    }

    public InsnListBuilder pop(int count) {
        if (count % 2 > 0) {
            this.pop();
            count -= 1;
        }
        for (; count > 0; count -= 2) {
            this.pop2();
        }
        return this;
    }

    public InsnListBuilder aastore() {
        original.add(new InsnNode(Opcodes.AASTORE));
        return this;
    }

    public InsnListBuilder load(final int varIndex, final Type type) {
        original.add(new IntInsnNode(type.getOpcode(Opcodes.ILOAD), varIndex));
        return this;
    }

    public InsnListBuilder loadObject(final int varIndex) {
        original.add(new VarInsnNode(Opcodes.ALOAD, varIndex));
        return this;
    }

    public InsnListBuilder loadThis() {
        original.add(new VarInsnNode(Opcodes.ALOAD, 0));
        return this;
    }

    public InsnListBuilder store(final int varIndex, final Type type) {
        original.add(new IntInsnNode(type.getOpcode(Opcodes.ISTORE), varIndex));
        return this;
    }

    public InsnListBuilder storeObject(final int varIndex) {
        original.add(new VarInsnNode(Opcodes.ASTORE, varIndex));
        return this;
    }

    public InsnListBuilder invokeinterface(final String owner, final String name, final String descriptor) {
        original.add(new MethodInsnNode(Opcodes.INVOKEINTERFACE, owner, name, descriptor, true));
        return this;
    }

    public InsnListBuilder invokespecial(
            final String owner, final String name, final String descriptor, final boolean isInterface) {
        original.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, owner, name, descriptor, isInterface));
        return this;
    }

    public InsnListBuilder invokestatic(
            final String owner, final String name, final String descriptor, final boolean isInterface) {
        original.add(new MethodInsnNode(Opcodes.INVOKESTATIC, owner, name, descriptor, isInterface));
        return this;
    }

    public InsnListBuilder invokeVirtual(
            final String owner, final String name, final String descriptor, final boolean isInterface) {
        original.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, owner, name, descriptor, isInterface));
        return this;
    }

    public InsnListBuilder invokeVirtual(
            final String owner, MethodNode node, final boolean isInterface) {
        original.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, owner, node.name, node.desc, isInterface));
        return this;
    }

    public InsnListBuilder invokeinterface(final String owner, MethodNode node) {
        original.add(new MethodInsnNode(Opcodes.INVOKEINTERFACE, owner, node.name, node.desc, true));
        return this;
    }

    public InsnListBuilder invokespecial(
            final String owner, MethodNode node, final boolean isInterface) {
        original.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, owner, node.name, node.desc, isInterface));
        return this;
    }

    public InsnListBuilder invokestatic(
            final String owner, MethodNode node, final boolean isInterface) {
        original.add(new MethodInsnNode(Opcodes.INVOKESTATIC, owner, node.name, node.desc, isInterface));
        return this;
    }


    public InsnListBuilder ConvertPrimitiveToObject(Type primitive) {
        if (primitive.getSort() >= Type.ARRAY)
            return this; //already an object...
        switch (primitive.getSort()) {
            case Type.VOID:
                break;
            case Type.BOOLEAN:
                invokestatic("java/lang/Boolean", "valueOf", "(Z)Ljava/lang/Boolean;", false);
                break;
            case Type.CHAR:
                invokestatic("java/lang/Character", "valueOf", "(C)Ljava/lang/Character;", false);
                break;
            case Type.BYTE:
                invokestatic("java/lang/Byte", "valueOf", "(B)Ljava/lang/Byte;", false);
                break;
            case Type.SHORT:
                invokestatic("java/lang/Short", "valueOf", "(S)Ljava/lang/Short;", false);
                break;
            case Type.INT:
                invokestatic("java/lang/Integer", "valueOf", "(I)Ljava/lang/Integer;", false);
                break;
            case Type.FLOAT:
                invokestatic("java/lang/Float", "valueOf", "(F)Ljava/lang/Float;", false);
                break;
            case Type.LONG:
                invokestatic("java/lang/Long", "valueOf", "(J)Ljava/lang/Long;", false);
                break;
            case Type.DOUBLE:
                invokestatic("java/lang/Double", "valueOf", "(D)Ljava/lang/Double;", false);
                break;
        }
        return this;
    }

    public InsnListBuilder arrayload(Type primitive) {
        original.add(new InsnNode(primitive.getOpcode(Opcodes.IALOAD)));
        return this;
    }

    public InsnListBuilder ConvertPrimitiveArrayToObjectArray(Type primitive) {
        this.dup(); //PA PA
        this.arraylength(); //PA PAL
        this.dup(); //PA PAL PAL
        this.newObjectArray(); //PA PAL NA
        this.loop((start, end) -> {
            return new InsnListBuilder()
                    .swapObject_x1() //NA PA PAL
                    .swapObject() //NA PAL PA
                    .dup() //NA PAL PA PA
                    //PA PA NA PAL
                    .swapObject2_x1() //NA PA PA PAL
                    .subInt(1) //NA PA PA PAL
                    .dup_x2()  //NA PAL PA PA PAL
                    .arrayload(primitive) //NA PA PAL P
                    .ConvertPrimitiveToObject(primitive) //NA PA PAL OP
                    .dup_x2() //NA OP PA PAL
                    .build();
        });
        return this;
    }

    public InsnListBuilder subInt() { //todo move to a better place
        original.add(new InsnNode(Opcodes.ISUB));
        return this;
    }

    public InsnListBuilder subInt(int i) { //todo move to a better place
        this.iconst(i);
        this.subInt();
        return this;
    }

    public InsnListBuilder arraylength() {
        original.add(new InsnNode(Opcodes.ARRAYLENGTH));
        return this;
    }

    public InsnListBuilder ConvertObjectToPrimitive(Type primitive) {
        if (primitive.getSort() >= Type.ARRAY)
            return this;
        switch (primitive.getSort()) {
            case Type.VOID:
                break;
            case Type.BOOLEAN:
                invokeVirtual("java/lang/Boolean", "booleanValue", "()Z", false);
                break;
            case Type.CHAR:
                invokeVirtual("java/lang/Character", "charValue", "()C", false);
                break;
            case Type.BYTE:
                invokeVirtual("java/lang/Byte", "byteValue", "()B", false);
                break;
            case Type.SHORT:
                invokeVirtual("java/lang/Short", "shortValue", "()S", false);
                break;
            case Type.INT:
                invokeVirtual("java/lang/Integer", "intValue", "()I", false);
                break;
            case Type.FLOAT:
                invokeVirtual("java/lang/Float", "floatValue", "()F", false);
                break;
            case Type.LONG:
                invokeVirtual("java/lang/Long", "longValue", "()J", false);
                break;
            case Type.DOUBLE:
                invokeVirtual("java/lang/Double", "doubleValue", "()D", false);
                break;
        }
        return this;
    }

    public InsnListBuilder getField(String owner, String name, String descriptor, boolean Static) {
        original.add(new FieldInsnNode(Static?Opcodes.GETSTATIC:Opcodes.GETFIELD, owner, name, descriptor));
        return this;
    }
    public InsnListBuilder getField(String owner, FieldNode fn) {
        this.getField(owner, fn.name, fn.desc, (fn.access & Opcodes.ACC_STATIC) != 0);
        return this;
    }

    public InsnListBuilder putField(String owner, String name, String descriptor, boolean Static) {
        original.add(new FieldInsnNode(Static?Opcodes.PUTSTATIC:Opcodes.PUTFIELD, owner, name, descriptor));
        return this;
    }

    public InsnListBuilder putField(String owner, FieldNode fn) {
        this.putField(owner, fn.name, fn.desc, (fn.access & Opcodes.ACC_STATIC) != 0);
        return this;
    }

    public InsnListBuilder ret(Type returnType) {
        original.add(new InsnNode(returnType.getOpcode(Opcodes.IRETURN)));
        return this;
    }

    public InsnListBuilder aret() {
        original.add(new InsnNode(Opcodes.ARETURN));
        return this;
    }

    public InsnListBuilder ret() {
        original.add(new InsnNode(Opcodes.RETURN));
        return this;
    }

    public InsnListBuilder newObj(String type) {
        original.add(new TypeInsnNode(Opcodes.NEW, type));
        return this;
    }

    public InsnListBuilder newObj(String type, String initDescriptor) {
        this.newObj(type);
        this.dup();
        this.initObject(type, initDescriptor);
        return this;
    }

    public InsnListBuilder newObj(ClassNode type) {
        return this.newObj(type.name);
    }

    public InsnListBuilder newObj(ClassNode type, String initDescriptor) {
        return this.newObj(type.name, initDescriptor);
    }

    public InsnListBuilder initObject(String type, String initDescriptor) {
        this.invokespecial(type, "<init>", initDescriptor, false);
        return this;
    }

    public InsnListBuilder swapObject() {
        this.dup_x1();
        this.pop();
        return this;
    }

    public InsnListBuilder swapObject_x1() {
        this.dup_x2();
        this.pop();
        return this;
    }

    public InsnListBuilder swapObject_x2() {
        //a b c d
        this.swapObject(); //a b d c
        this.swapObject2_x1(); //d c a b
        this.swapObject2(); //d a b c
        return this;
    }

    public InsnListBuilder swapObject2() {
        this.dup2_x1();
        this.pop2();
        return this;
    }

    public InsnListBuilder swapObject2_x1() {
        this.dup2_x2();
        this.pop2();
        return this;
    }


    public InsnListBuilder loop(BiFunction<LabelNode, LabelNode, InsnList> insideLoop) {
        LabelNode startLabel = new LabelNode();
        LabelNode endLabel = new LabelNode();
        original.add(startLabel);
        original.add(endLabel);
        original.insertBefore(endLabel, insideLoop.apply(startLabel, endLabel));
        return this;
    }

    public InsnListBuilder ifbranch(int opCode, BiFunction<LabelNode, LabelNode, InsnList> ifbranch) {
        return this.ifbranch(opCode, ifbranch, null);
    }

    public InsnListBuilder ifbranch(int opCode, BiFunction<LabelNode, LabelNode, InsnList> ifbranch, @Nullable BiFunction<LabelNode, LabelNode, InsnList> elsebranch) {
        LabelNode startifLabel = new LabelNode();
        LabelNode endLabel = new LabelNode();
        original.add(startifLabel);
        original.add(endLabel);
        if (elsebranch != null) {
            original.insertBefore(startifLabel, new JumpInsnNode(opCode, startifLabel));
            LabelNode startElseLabel = new LabelNode();
            original.insertBefore(startifLabel, startElseLabel);
            original.insertBefore(startifLabel, elsebranch.apply(startElseLabel, endLabel));
        } else {
            original.insertBefore(startifLabel, new JumpInsnNode(opCode, endLabel));
        }
        original.insert(startifLabel, ifbranch.apply(startifLabel, endLabel));
        return this;
    }

    public InsnListBuilder goTo(LabelNode node) {
        original.add(new JumpInsnNode(Opcodes.GOTO, node));
        return this;
    }

    public LabelNode getOrCreateLabelFromInstruction(AbstractInsnNode ins) {
        if (ins instanceof LabelNode lins)
            return lins;
        if (!original.contains(ins))
            throw new RuntimeException("Trying to goto in a different instruction list!");
        LabelNode node = new LabelNode();
        original.insertBefore(ins, node);
        return node;
    }

    public InsnListBuilder newLabel() {
        original.add(new LabelNode());
        return this;
    }

    public InsnListBuilder goTo(AbstractInsnNode ins) {
        return this.goTo(getOrCreateLabelFromInstruction(ins));
    }

    public InsnListBuilder ifeq(LabelNode node) {
        original.add(new JumpInsnNode(Opcodes.IFEQ, node));
        return this;
    }

    public InsnListBuilder ifeq(AbstractInsnNode ins) {
        return this.ifeq(getOrCreateLabelFromInstruction(ins));
    }

    public InsnListBuilder getClass(Type type) {
        original.add(new LdcInsnNode(type));
        return this;
    }

    public InsnListBuilder getClass(String type) {
        return this.getClass(Type.getType(type));
    }
}
