package tess.mc.mixinFixer.util;

public class Pair<A, B> {
    A a;
    B b;
    public Pair(A a, B b) {
        this.a = a;
        this.b = b;
    }

    public A getA() {
        return a;
    }

    public B getB() {
        return b;
    }
}
