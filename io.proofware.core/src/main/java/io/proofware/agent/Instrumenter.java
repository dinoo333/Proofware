package io.proofware.agent;

import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassHierarchyResolver;
import java.lang.classfile.ClassModel;
import java.lang.classfile.CodeBuilder;
import java.lang.classfile.CodeElement;
import java.lang.classfile.CodeTransform;
import java.lang.classfile.MethodModel;
import java.lang.classfile.MethodTransform;
import java.lang.classfile.TypeKind;
import java.lang.classfile.instruction.ReturnInstruction;
import java.lang.constant.ClassDesc;
import java.lang.constant.ConstantDescs;
import java.lang.constant.MethodTypeDesc;
import java.lang.reflect.AccessFlag;
import java.util.Map;
import java.util.Set;

/**
 * Adds a call to {@link Recorder} at the entry and at each normal return of the bound methods of
 * one class. It changes method bodies only: no field and no method is added.
 */
final class Instrumenter {
  private static final ClassDesc RECORDER = ClassDesc.of(Recorder.class.getName());
  private static final ClassDesc OBJECT = ConstantDescs.CD_Object;
  private static final MethodTypeDesc ENTER = MethodTypeDesc.of(ConstantDescs.CD_void,
      ConstantDescs.CD_String, OBJECT, OBJECT.arrayType());
  private static final MethodTypeDesc EXIT = MethodTypeDesc.of(ConstantDescs.CD_void,
      OBJECT, ConstantDescs.CD_String, OBJECT, OBJECT.arrayType());
  private static final Map<String, ClassDesc> WRAPPERS = Map.of(
      "Z", ConstantDescs.CD_Boolean, "B", ConstantDescs.CD_Byte, "C", ConstantDescs.CD_Character,
      "S", ConstantDescs.CD_Short, "I", ConstantDescs.CD_Integer, "J", ConstantDescs.CD_Long,
      "F", ConstantDescs.CD_Float, "D", ConstantDescs.CD_Double);

  private Instrumenter() {}

  /**
   * Returns the class file of {@code className} with its {@code methods} probed.
   *
   * @param loader the loader that defines the class; it resolves the types of the class
   */
  static byte[] instrument(byte[] bytes, String className, Set<String> methods,
      ClassLoader loader) {
    ClassHierarchyResolver resolver = loader == null
        ? ClassHierarchyResolver.defaultResolver()
        : ClassHierarchyResolver.ofResourceParsing(loader)
            .orElse(ClassHierarchyResolver.defaultResolver());
    ClassFile classFile = ClassFile.of(ClassFile.ClassHierarchyResolverOption.of(resolver));
    ClassModel model = classFile.parse(bytes);
    return classFile.transformClass(model, (builder, element) -> {
      if (element instanceof MethodModel method
          && methods.contains(method.methodName().stringValue())
          && method.code().isPresent()
          && !method.flags().has(AccessFlag.BRIDGE)) {
        builder.transformMethod(method,
            MethodTransform.transformingCode(new ProbeCalls(className, method)));
      } else {
        builder.with(element);
      }
    });
  }

  /** The calls added to one method. */
  private static final class ProbeCalls implements CodeTransform {
    private final String key;
    private final MethodTypeDesc type;
    private final boolean isStatic;
    private final boolean isConstructor;

    ProbeCalls(String className, MethodModel method) {
      String name = method.methodName().stringValue();
      this.key = className + " " + name;
      this.type = method.methodTypeSymbol();
      this.isStatic = method.flags().has(AccessFlag.STATIC);
      this.isConstructor = name.equals(ConstantDescs.INIT_NAME);
    }

    @Override
    public void atStart(CodeBuilder code) {
      code.loadConstant(key);
      receiver(code, isStatic || isConstructor);
      arguments(code);
      code.invokestatic(RECORDER, "enter", ENTER);
    }

    @Override
    public void accept(CodeBuilder code, CodeElement element) {
      if (element instanceof ReturnInstruction returning) {
        result(code, returning.typeKind());
        code.loadConstant(key);
        receiver(code, isStatic);
        arguments(code);
        code.invokestatic(RECORDER, "exit", EXIT);
      }
      code.with(element);
    }

    /** Pushes the receiver, or null when there is none yet. */
    private void receiver(CodeBuilder code, boolean absent) {
      if (absent) {
        code.aconst_null();
      } else {
        code.aload(0);
      }
    }

    /** Pushes a copy of the value about to be returned, boxed; null for a void method. */
    private void result(CodeBuilder code, TypeKind kind) {
      if (kind == TypeKind.VOID) {
        code.aconst_null();
        return;
      }
      if (kind.slotSize() == 2) {
        code.dup2();
      } else {
        code.dup();
      }
      box(code, type.returnType());
    }

    /** Pushes the arguments as an Object[], each primitive boxed. */
    private void arguments(CodeBuilder code) {
      int count = type.parameterCount();
      code.loadConstant(count);
      code.anewarray(OBJECT);
      int slot = isStatic ? 0 : 1;
      for (int i = 0; i < count; i++) {
        ClassDesc parameter = type.parameterType(i);
        TypeKind kind = TypeKind.from(parameter);
        code.dup();
        code.loadConstant(i);
        code.loadLocal(kind, slot);
        box(code, parameter);
        code.aastore();
        slot += kind.slotSize();
      }
    }

    private static void box(CodeBuilder code, ClassDesc type) {
      if (type.isPrimitive()) {
        ClassDesc wrapper = WRAPPERS.get(type.descriptorString());
        code.invokestatic(wrapper, "valueOf", MethodTypeDesc.of(wrapper, type));
      }
    }
  }
}
