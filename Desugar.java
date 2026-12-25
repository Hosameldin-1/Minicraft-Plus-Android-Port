import org.objectweb.asm.*;
import org.objectweb.asm.commons.GeneratorAdapter;
import org.objectweb.asm.commons.Method;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Rewrites Java 8 lambdas / method references (invokedynamic + LambdaMetafactory) into plain generated classes, because
 * Android's runtime does not implement LambdaMetafactory. Same idea as d8's desugaring / Retrolambda.
 * Usage: java Desugar <classes dir>
 */
public class Desugar implements Opcodes {
	static final String LMF = "java/lang/invoke/LambdaMetafactory";
	static final Set<String> relax = new HashSet<>();         // "owner.name+desc" of private impl methods to make package-private
	static final Map<String, Integer> counters = new HashMap<>();
	static final Map<String, byte[]> generated = new LinkedHashMap<>();
	static final Set<String> interfaces = new HashSet<>();
	static int rewritten = 0;

	public static void main(String[] a) throws IOException {
		Path dir = Paths.get(a[0]);
		List<Path> files;
		try (java.util.stream.Stream<Path> s = Files.walk(dir)) { files = s.filter(p -> p.toString().endsWith(".class")).collect(Collectors.toList()); }
		// pass 1: collect lambda implementation methods + which classes are interfaces
		for (Path p : files) {
			ClassReader cr = new ClassReader(Files.readAllBytes(p));
			if ((cr.getAccess() & ACC_INTERFACE) != 0) interfaces.add(cr.getClassName());
			cr.accept(new ClassVisitor(ASM9) {
				public MethodVisitor visitMethod(int acc, String n, String d, String sig, String[] ex) {
					return new MethodVisitor(ASM9) {
						public void visitInvokeDynamicInsn(String name, String desc, Handle bsm, Object... args) {
							if (bsm.getOwner().equals(LMF)) { Handle impl = (Handle) args[1]; relax.add(impl.getOwner() + "." + impl.getName() + impl.getDesc()); }
							else throw new IllegalStateException("Unsupported invokedynamic bootstrap: " + bsm + " in " + cr.getClassName());
						}
					};
				}
			}, ClassReader.SKIP_FRAMES);
		}
		// pass 2: rewrite
		for (Path p : files) {
			byte[] in = Files.readAllBytes(p);
			ClassReader cr = new ClassReader(in);
			ClassWriter cw = new ClassWriter(0);
			final String outer = cr.getClassName();
			final boolean outerIsItf = (cr.getAccess() & ACC_INTERFACE) != 0;
			// private methods of this class that get relaxed: direct calls to them must stop using invokespecial
			final Set<String> relaxedHere = new HashSet<>();
			cr.accept(new ClassVisitor(ASM9) {
				public MethodVisitor visitMethod(int acc, String n, String d, String sig, String[] ex) {
					if ((acc & ACC_PRIVATE) != 0 && relax.contains(outer + "." + n + d)) relaxedHere.add(n + d);
					return null;
				}
			}, ClassReader.SKIP_CODE);
			cr.accept(new ClassVisitor(ASM9, cw) {
				public MethodVisitor visitMethod(int acc, String n, String d, String sig, String[] ex) {
					if ((acc & ACC_PRIVATE) != 0 && relax.contains(outer + "." + n + d)) acc = (acc & ~ACC_PRIVATE) | (outerIsItf ? ACC_PUBLIC : 0);
					return new MethodVisitor(ASM9, super.visitMethod(acc, n, d, sig, ex)) {
						public void visitMethodInsn(int op, String owner, String name, String desc, boolean itf) {
							if (op == INVOKESPECIAL && owner.equals(outer) && !name.equals("<init>") && relaxedHere.contains(name + desc))
								op = outerIsItf ? INVOKEINTERFACE : INVOKEVIRTUAL;
							super.visitMethodInsn(op, owner, name, desc, itf);
						}
						public void visitInvokeDynamicInsn(String name, String desc, Handle bsm, Object... args) {
							String gen = lambdaClass(outer, name, desc, args);
							super.visitMethodInsn(INVOKESTATIC, gen, "create", desc, false);
							rewritten++;
						}
					};
				}
			}, 0);
			Files.write(p, cw.toByteArray());
		}
		for (Map.Entry<String, byte[]> e : generated.entrySet()) {
			Path out = dir.resolve(e.getKey() + ".class");
			Files.createDirectories(out.getParent());
			Files.write(out, e.getValue());
		}
		verifyDirectCalls(dir);
		System.out.println("desugared " + rewritten + " lambda/method-reference sites into " + generated.size() + " classes");
	}

	/** Android's runtime (unlike the desktop JVM) rejects invokespecial on a non-private method of the same class. */
	static void verifyDirectCalls(Path dir) throws IOException {
		List<Path> files;
		try (java.util.stream.Stream<Path> st = Files.walk(dir)) { files = st.filter(p -> p.toString().endsWith(".class")).collect(Collectors.toList()); }
		int bad = 0;
		for (Path p : files) {
			ClassReader cr = new ClassReader(Files.readAllBytes(p));
			final String me = cr.getClassName();
			final Map<String, Integer> access = new HashMap<>();
			cr.accept(new ClassVisitor(ASM9) {
				public MethodVisitor visitMethod(int acc, String n, String d, String sig, String[] ex) { access.put(n + d, acc); return null; }
			}, ClassReader.SKIP_CODE);
			final int[] badHere = {0};
			cr.accept(new ClassVisitor(ASM9) {
				public MethodVisitor visitMethod(int acc, String n, String d, String sig, String[] ex) {
					return new MethodVisitor(ASM9) {
						public void visitMethodInsn(int op, String owner, String name, String desc, boolean itf) {
							if (op == INVOKESPECIAL && owner.equals(me) && !name.equals("<init>")) {
								Integer a = access.get(name + desc);
								if (a != null && (a & ACC_PRIVATE) == 0) { System.err.println("BAD invokespecial of non-private " + me + "." + name + desc + " in " + n); badHere[0]++; }
							}
						}
					};
				}
			}, ClassReader.SKIP_FRAMES);
			bad += badHere[0];
		}
		if (bad > 0) throw new IllegalStateException(bad + " invalid direct calls");
		System.out.println("verified: no invokespecial on non-private methods of the same class");
	}

	static String lambdaClass(String outer, String samName, String indyDesc, Object[] args) {
		int n = counters.merge(outer, 1, Integer::sum);
		String gen = outer + "$$Lambda$" + n;
		Type samMT = (Type) args[0];
		Handle impl = (Handle) args[1];
		List<String> itfs = new ArrayList<>();
		itfs.add(Type.getReturnType(indyDesc).getInternalName());
		List<Type> bridges = new ArrayList<>();
		if (args.length > 3) {
			int flags = (Integer) args[3], i = 4;
			if ((flags & 1) != 0) itfs.add("java/io/Serializable");
			if ((flags & 2) != 0) { int c = (Integer) args[i++]; for (int k = 0; k < c; k++) itfs.add(((Type) args[i++]).getInternalName()); }
			if ((flags & 4) != 0) { int c = (Integer) args[i++]; for (int k = 0; k < c; k++) bridges.add((Type) args[i++]); }
		}
		Type[] cap = Type.getArgumentTypes(indyDesc);
		ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
		cw.visit(V1_8, ACC_PUBLIC | ACC_FINAL | ACC_SUPER | ACC_SYNTHETIC, gen, null, "java/lang/Object", itfs.toArray(new String[0]));
		for (int i = 0; i < cap.length; i++) cw.visitField(ACC_PRIVATE | ACC_FINAL, "f" + i, cap[i].getDescriptor(), null, null).visitEnd();
		String ctorDesc = Type.getMethodDescriptor(Type.VOID_TYPE, cap);
		GeneratorAdapter c = new GeneratorAdapter(ACC_PRIVATE, new Method("<init>", ctorDesc), null, null, cw);
		c.loadThis(); c.invokeConstructor(Type.getObjectType("java/lang/Object"), new Method("<init>", "()V"));
		for (int i = 0; i < cap.length; i++) { c.loadThis(); c.loadArg(i); c.putField(Type.getObjectType(gen), "f" + i, cap[i]); }
		c.returnValue(); c.endMethod();
		GeneratorAdapter f = new GeneratorAdapter(ACC_PUBLIC | ACC_STATIC, new Method("create", indyDesc), null, null, cw);
		f.newInstance(Type.getObjectType(gen)); f.dup(); f.loadArgs(); f.invokeConstructor(Type.getObjectType(gen), new Method("<init>", ctorDesc));
		f.returnValue(); f.endMethod();
		genSam(cw, gen, cap, samName, samMT, impl);
		for (Type b : bridges) if (!b.equals(samMT)) genSam(cw, gen, cap, samName, b, impl);
		cw.visitEnd();
		generated.put(gen, cw.toByteArray());
		return gen;
	}

	static void genSam(ClassWriter cw, String gen, Type[] cap, String name, Type samMT, Handle impl) {
		GeneratorAdapter g = new GeneratorAdapter(ACC_PUBLIC, new Method(name, samMT.getDescriptor()), null, null, cw);
		Type owner = Type.getObjectType(impl.getOwner());
		Type[] implArgs = Type.getArgumentTypes(impl.getDesc());
		Type implRet = Type.getReturnType(impl.getDesc());
		int tag = impl.getTag();
		boolean isStatic = tag == H_INVOKESTATIC, isNew = tag == H_NEWINVOKESPECIAL;
		List<Type> targets = new ArrayList<>();
		if (!isStatic && !isNew) targets.add(owner);
		targets.addAll(Arrays.asList(implArgs));
		if (isNew) { g.newInstance(owner); g.dup(); implRet = owner; }
		List<Type> srcTypes = new ArrayList<>();
		for (int i = 0; i < cap.length; i++) { g.loadThis(); g.getField(Type.getObjectType(gen), "f" + i, cap[i]); srcTypes.add(cap[i]); convert(g, cap[i], targets.get(i)); }
		Type[] samArgs = samMT.getArgumentTypes();
		for (int j = 0; j < samArgs.length; j++) { g.loadArg(j); convert(g, samArgs[j], targets.get(cap.length + j)); }
		boolean itf = impl.isInterface();
		boolean wasPrivate = relax.contains(impl.getOwner() + "." + impl.getName() + impl.getDesc());
		switch (tag) {
			case H_INVOKESTATIC: g.visitMethodInsn(INVOKESTATIC, impl.getOwner(), impl.getName(), impl.getDesc(), itf); break;
			case H_INVOKEVIRTUAL: g.visitMethodInsn(INVOKEVIRTUAL, impl.getOwner(), impl.getName(), impl.getDesc(), false); break;
			case H_INVOKEINTERFACE: g.visitMethodInsn(INVOKEINTERFACE, impl.getOwner(), impl.getName(), impl.getDesc(), true); break;
			case H_NEWINVOKESPECIAL: g.visitMethodInsn(INVOKESPECIAL, impl.getOwner(), "<init>", impl.getDesc(), false); break;
			case H_INVOKESPECIAL:
				if (!wasPrivate) throw new IllegalStateException("invokespecial method handle to non-lambda method " + impl);
				g.visitMethodInsn(itf ? INVOKEINTERFACE : INVOKEVIRTUAL, impl.getOwner(), impl.getName(), impl.getDesc(), itf); break;
			default: throw new IllegalStateException("Unsupported method handle kind " + tag + " for " + impl);
		}
		Type samRet = samMT.getReturnType();
		if (samRet.getSort() == Type.VOID) {
			if (implRet.getSort() != Type.VOID) { if (implRet.getSize() == 2) g.pop2(); else g.pop(); }
		} else convert(g, implRet, samRet);
		g.returnValue();
		g.endMethod();
	}

	static boolean isPrim(Type t) { return t.getSort() != Type.OBJECT && t.getSort() != Type.ARRAY; }

	static void convert(GeneratorAdapter g, Type from, Type to) {
		if (from.equals(to)) return;
		boolean fp = isPrim(from), tp = isPrim(to);
		if (!tp) {
			if (fp) g.box(from);
			if (!to.getInternalName().equals("java/lang/Object")) g.checkCast(to);
		} else if (!fp) {
			g.unbox(to);
		} else {
			g.cast(from, to);
		}
	}
}
