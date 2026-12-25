package tess.mc.mixinFixer.util.asmutil;

import org.objectweb.asm.Opcodes;

import java.util.ArrayList;
import java.util.List;

public class Asmutil {
    public static boolean opCodeLoad(int opCode) {
        return switch (opCode) {
            case Opcodes.ACONST_NULL, Opcodes.ICONST_M1, Opcodes.ICONST_0, Opcodes.ICONST_1, Opcodes.ICONST_2,
                 Opcodes.ICONST_3, Opcodes.ICONST_4, Opcodes.ICONST_5, Opcodes.LCONST_0, Opcodes.LCONST_1,
                 Opcodes.FCONST_0, Opcodes.FCONST_1, Opcodes.FCONST_2, Opcodes.DCONST_0, Opcodes.DCONST_1,
                 Opcodes.BIPUSH, Opcodes.SIPUSH, Opcodes.LDC, Opcodes.ILOAD, Opcodes.LLOAD, Opcodes.FLOAD,
                 Opcodes.DLOAD, Opcodes.ALOAD -> true;
            default -> false;
        };
    }

    public static String primitiveToClass(String desc) {
        char firstChar = desc.charAt(0);
        return switch (firstChar) {
            case 'B' -> "java/lang/Byte";
            case 'C' -> "java/lang/Character";
            case 'D' -> "java/lang/Double";
            case 'F' -> "java/lang/Float";
            case 'I' -> "java/lang/Integer";
            case 'J' -> "java/lang/Long";
            case 'L' -> desc.substring(1).substring(0, desc.length() - 2);
            case 'S' -> "java/lang/Short";
            case 'Z' -> "java/lang/Boolean";
            case 'V' -> "java/lang/Void";
            default -> desc;
        };
    }

    public static boolean is64b(char desc) {
        return switch (desc) {
            case 'J', 'D' -> true;
            default -> false;
        };
    }

    public static int getVariableIndexOffsetFromDesc(String desc) {
        return getVariableIndexOffset(desc.substring(desc.indexOf('(') + 1, desc.indexOf(')')));
    }

    public static int getVariableIndexOffset(String parameter) {
        int ret = 0;
        for (String desc : splitType(parameter)) {
            ret += is64b(desc.charAt(0))?2:1;
        }
        return ret;
    }

    public static List<String> splitType(String desc) {
        int offset = 0;
        List<String> ret = new ArrayList<>();
        while (desc.length() > offset) {
            StringBuilder curr = new StringBuilder();
            boolean loop;
            do {
                char firstChar = desc.charAt(offset);
                loop = false;
                switch (firstChar) {
                    case 'T':
                    case 'L':
                        int semicolon = -1;
                        int index = 0;
                        int openSignatureCount = 0;
                        while (semicolon == -1) {
                            char c = desc.charAt(offset + index++);
                            if (c == '<') {
                                openSignatureCount++;
                                continue;
                            } else if (c == '>') {
                                openSignatureCount--;
                                continue;
                            }
                            if (openSignatureCount == 0 && c == ';') {
                                semicolon = index;
                            }
                        }
                        String object = desc.substring(offset, offset + semicolon);
                        curr.append(object);
                        offset += object.length();
                        break;
                    case '[':
                        loop = true; //fall through
                    default:
                        curr.append(firstChar);
                        offset += 1;
                        break;
                }
            } while (loop);
            ret.add(curr.toString());
        };
        return ret;
    }
    
    public static List<String> splitTypeIgnoreOtherChar(String desc) {
        int offset = 0;
        List<String> ret = new ArrayList<>();
        do {
            char firstChar = desc.charAt(offset);
            switch (firstChar) {
                case 'B':
                case 'C':
                case 'D':
                case 'F':
                case 'I':
                case 'J':
                case 'S':
                case 'Z':
                case 'V':
                    ret.add(String.valueOf(firstChar));
                default:
                    offset += 1;
                    break;
                case 'L':
                    String object = desc.substring(offset, desc.indexOf(';', offset) + 1);
                    ret.add(object);
                    offset += object.length();
            }
        } while (desc.length() > offset);
        return ret;
    }
}
