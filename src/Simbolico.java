import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

// Álgebra simbólica pequena, só o necessário para a derivada de uma função (como a NumWorks faz):
// f(x) = -0.5x^2+2.5x+3  ->  f'(x) = -x+2.5
// A expressão é guardada numa árvore própria (somas, produtos, potências e funções),
// simplificada à medida que é construída, e no fim escrita como texto que a calculadora volta a ler.
public final class Simbolico {

    private Simbolico() {}

    // ===================== NÓS =====================
    public abstract static class E {
        abstract boolean temX();
        abstract String texto();
        // ordem para escrever: x^2 antes de x antes de números; funções depois
        abstract int peso();
        @Override public String toString() { return texto(); }
    }

    // número exato (fração)
    static final class Num extends E {
        final Calculadora.Fracao v;
        Num(Calculadora.Fracao v) { this.v = v; }
        boolean temX() { return false; }
        boolean zero() { return v.num.signum() == 0; }
        boolean um() { return v.num.equals(BigInteger.ONE) && v.den.equals(BigInteger.ONE); }
        boolean negativo() { return v.num.signum() < 0; }
        String texto() { return numTexto(v); }
        int peso() { return 0; }
    }

    // π e e
    static final class Const extends E {
        final String nome;
        Const(String nome) { this.nome = nome; }
        boolean temX() { return false; }
        String texto() { return nome; }
        int peso() { return 1; }
    }

    // x (ou outra letra, que conta como constante na derivada em ordem a x)
    static final class Var extends E {
        final char nome;
        Var(char nome) { this.nome = nome; }
        boolean temX() { return nome == 'x'; }
        String texto() { return String.valueOf(nome); }
        int peso() { return nome == 'x' ? 10 : 2; }
    }

    static final class Soma extends E {
        final List<E> termos;
        Soma(List<E> termos) { this.termos = termos; }
        boolean temX() { for (E t : termos) if (t.temX()) return true; return false; }
        int peso() { return 5; }
        String texto() {
            StringBuilder s = new StringBuilder();
            for (E t : termos) {
                String p = t.texto();
                if (s.length() > 0 && !p.startsWith("-")) s.append('+');
                s.append(p);
            }
            return s.toString();
        }
    }

    static final class Produto extends E {
        final List<E> fatores;        // o primeiro pode ser um número (coeficiente)
        Produto(List<E> fatores) { this.fatores = fatores; }
        boolean temX() { for (E f : fatores) if (f.temX()) return true; return false; }
        int peso() {
            int p = 0;
            for (E f : fatores) p = Math.max(p, f.peso());
            return p;
        }
        String texto() { return textoProduto(this); }
    }

    static final class Pot extends E {
        final E base, exp;
        Pot(E base, E exp) { this.base = base; this.exp = exp; }
        boolean temX() { return base.temX() || exp.temX(); }
        int peso() {
            if (base instanceof Var && ((Var) base).nome == 'x' && exp instanceof Num) {
                // x^3 escreve-se antes de x^2: peso cresce com o expoente
                double e = ((Num) exp).v.num.doubleValue() / ((Num) exp).v.den.doubleValue();
                return 10 + (int) Math.max(0, Math.min(80, Math.round(e * 10)));
            }
            return base.peso() + 1;
        }
        String texto() {
            if (exp instanceof Num && ((Num) exp).negativo()) {
                E inv = potencia(base, simetrico(exp));
                String t = inv.texto();
                return "1/" + (inv instanceof Soma || inv instanceof Produto || inv instanceof Num ? "(" + t + ")" : t);
            }
            if (exp instanceof Num) {
                Calculadora.Fracao f = ((Num) exp).v;
                if (f.num.equals(BigInteger.ONE) && f.den.equals(BigInteger.TWO)) return "√(" + base.texto() + ")";
            }
            String b = base.texto();
            if (!(base instanceof Var || base instanceof Const || base instanceof Fn
                    || (base instanceof Num && !((Num) base).negativo() && ((Num) base).v.ehInteiro()))) b = "(" + b + ")";
            String e = exp.texto();
            if (!(exp instanceof Var || exp instanceof Const
                    || (exp instanceof Num && ((Num) exp).v.ehInteiro() && !((Num) exp).negativo()))) e = "(" + e + ")";
            return b + "^" + e;
        }
    }

    static final class Fn extends E {
        final String nome;
        final E arg;
        Fn(String nome, E arg) { this.nome = nome; this.arg = arg; }
        boolean temX() { return arg.temX(); }
        int peso() { return 6; }
        String texto() {
            String n = nome.equals("sqrt") ? "√" : nome.equals("abs") ? "abs" : nome;
            return n + "(" + arg.texto() + ")";
        }
    }

    // ===================== CONSTRUÇÃO COM SIMPLIFICAÇÃO =====================
    static Num num(long n) { return new Num(Calculadora.Fracao.de(n)); }
    static Num num(Calculadora.Fracao f) { return new Num(f); }
    static final Num ZERO = num(0), UM = num(1);

    static boolean ehNum(E e, long n) {
        return e instanceof Num && ((Num) e).v.ehInteiro() && ((Num) e).v.num.equals(BigInteger.valueOf(n));
    }

    public static E soma(E a, E b) {
        List<E> l = new ArrayList<>();
        l.add(a); l.add(b);
        return soma(l);
    }

    static E soma(List<E> lista) {
        // achata, junta os números e os termos iguais (2x + 3x = 5x)
        List<E> planos = new ArrayList<>();
        for (E t : lista) {
            if (t instanceof Soma) planos.addAll(((Soma) t).termos);
            else planos.add(t);
        }
        Calculadora.Fracao constante = Calculadora.Fracao.ZERO;
        Map<String, Calculadora.Fracao> coef = new TreeMap<>();
        Map<String, E> resto = new java.util.LinkedHashMap<>();
        List<String> ordem = new ArrayList<>();
        for (E t : planos) {
            if (t instanceof Num) { constante = constante.mais(((Num) t).v); continue; }
            Calculadora.Fracao c = coeficiente(t);
            E r = semCoeficiente(t);
            String k = r.texto();
            if (!coef.containsKey(k)) { coef.put(k, Calculadora.Fracao.ZERO); resto.put(k, r); ordem.add(k); }
            coef.put(k, coef.get(k).mais(c));
        }
        List<E> termos = new ArrayList<>();
        for (String k : ordem) {
            Calculadora.Fracao c = coef.get(k);
            if (c.num.signum() == 0) continue;
            termos.add(produto(num(c), resto.get(k)));
        }
        // ordem bonita: maior grau primeiro, números no fim (como na NumWorks)
        termos.sort((p, q) -> Integer.compare(q.peso(), p.peso()));
        if (constante.num.signum() != 0) termos.add(num(constante));
        if (termos.isEmpty()) return ZERO;
        if (termos.size() == 1) return termos.get(0);
        return new Soma(termos);
    }

    static Calculadora.Fracao coeficiente(E t) {
        if (t instanceof Num) return ((Num) t).v;
        if (t instanceof Produto && ((Produto) t).fatores.get(0) instanceof Num) return ((Num) ((Produto) t).fatores.get(0)).v;
        return Calculadora.Fracao.de(1);
    }

    static E semCoeficiente(E t) {
        if (t instanceof Produto && ((Produto) t).fatores.get(0) instanceof Num) {
            List<E> f = new ArrayList<>(((Produto) t).fatores.subList(1, ((Produto) t).fatores.size()));
            return f.size() == 1 ? f.get(0) : new Produto(f);
        }
        return t;
    }

    public static E produto(E a, E b) {
        List<E> l = new ArrayList<>();
        l.add(a); l.add(b);
        return produto(l);
    }

    static E produto(List<E> lista) {
        // achata, multiplica os números e junta as potências da mesma base (x·x^2 = x^3)
        List<E> planos = new ArrayList<>();
        for (E f : lista) {
            if (f instanceof Produto) planos.addAll(((Produto) f).fatores);
            else planos.add(f);
        }
        Calculadora.Fracao c = Calculadora.Fracao.de(1);
        Map<String, E> bases = new java.util.LinkedHashMap<>();
        Map<String, E> expoentes = new java.util.LinkedHashMap<>();
        for (E f : planos) {
            if (f instanceof Num) {
                c = c.vezes(((Num) f).v);
                continue;
            }
            E b = f instanceof Pot ? ((Pot) f).base : f;
            E e = f instanceof Pot ? ((Pot) f).exp : UM;
            String k = b.texto();
            if (bases.containsKey(k)) expoentes.put(k, soma(expoentes.get(k), e));
            else { bases.put(k, b); expoentes.put(k, e); }
        }
        if (c.num.signum() == 0) return ZERO;
        List<E> fatores = new ArrayList<>();
        for (String k : bases.keySet()) {
            E p = potencia(bases.get(k), expoentes.get(k));
            if (p instanceof Num) c = c.vezes(((Num) p).v);
            else if (p instanceof Produto) {
                for (E q : ((Produto) p).fatores) {
                    if (q instanceof Num) c = c.vezes(((Num) q).v); else fatores.add(q);
                }
            } else fatores.add(p);
        }
        if (c.num.signum() == 0) return ZERO;
        fatores.sort((p, q) -> p.temX() != q.temX() ? (p.temX() ? 1 : -1) : Integer.compare(q.peso(), p.peso()));
        boolean umCoef = c.num.equals(BigInteger.ONE) && c.den.equals(BigInteger.ONE);
        if (fatores.isEmpty()) return num(c);
        if (umCoef && fatores.size() == 1) return fatores.get(0);
        List<E> r = new ArrayList<>();
        if (!umCoef) r.add(num(c));
        r.addAll(fatores);
        return new Produto(r);
    }

    public static E potencia(E b, E e) {
        if (ehNum(e, 0)) return UM;
        if (ehNum(e, 1)) return b;
        if (ehNum(b, 1)) return UM;
        if (b instanceof Num && e instanceof Num && ((Num) e).v.ehInteiro()) {
            Calculadora.Fracao bv = ((Num) b).v;
            int n = ((Num) e).v.num.intValue();
            if (bv.num.signum() == 0 && n < 0) throw new ArithmeticException("divisão por zero");
            if (Math.abs(n) <= 64) return num(bv.elevar(n));
        }
        // (a^m)^n = a^(m·n) quando n é inteiro
        if (b instanceof Pot && e instanceof Num && ((Num) e).v.ehInteiro()) {
            return potencia(((Pot) b).base, produto(((Pot) b).exp, e));
        }
        // (2x)^n = 2^n · x^n quando n é inteiro
        if (b instanceof Produto && e instanceof Num && ((Num) e).v.ehInteiro()) {
            List<E> l = new ArrayList<>();
            for (E f : ((Produto) b).fatores) l.add(potencia(f, e));
            return produto(l);
        }
        return new Pot(b, e);
    }

    public static E simetrico(E a) { return produto(num(-1), a); }
    public static E diferenca(E a, E b) { return soma(a, simetrico(b)); }
    public static E divisao(E a, E b) { return produto(a, potencia(b, num(-1))); }
    static E fn(String nome, E a) { return new Fn(nome, a); }

    // ===================== DERIVADA EM ORDEM A x =====================
    // graus = true: sin, cos e tan recebem ângulos em graus, por isso aparece o fator π/180
    public static E derivar(E f, boolean graus) {
        if (!f.temX()) return ZERO;
        if (f instanceof Var) return UM;
        if (f instanceof Soma) {
            List<E> l = new ArrayList<>();
            for (E t : ((Soma) f).termos) l.add(derivar(t, graus));
            return soma(l);
        }
        if (f instanceof Produto) {
            // regra do produto: (uv)' = u'v + uv'
            List<E> fs = ((Produto) f).fatores;
            List<E> termos = new ArrayList<>();
            for (int i = 0; i < fs.size(); i++) {
                if (!fs.get(i).temX()) continue;
                List<E> p = new ArrayList<>(fs);
                p.set(i, derivar(fs.get(i), graus));
                termos.add(produto(p));
            }
            return soma(termos);
        }
        if (f instanceof Pot) {
            E u = ((Pot) f).base, v = ((Pot) f).exp;
            if (!v.temX()) {
                // (u^n)' = n·u^(n-1)·u'
                return produto(List.of(v, potencia(u, diferenca(v, UM)), derivar(u, graus)));
            }
            if (!u.temX()) {
                // (a^v)' = a^v·ln(a)·v'      (e^v)' = e^v·v'
                E lnA = (u instanceof Const && ((Const) u).nome.equals("e")) ? UM : fn("ln", u);
                return produto(List.of(f, lnA, derivar(v, graus)));
            }
            // u^v geral: u^v·(v'·ln(u) + v·u'/u)
            E dentro = soma(produto(derivar(v, graus), fn("ln", u)), produto(v, divisao(derivar(u, graus), u)));
            return produto(f, dentro);
        }
        if (f instanceof Fn) {
            String n = ((Fn) f).nome;
            E u = ((Fn) f).arg, du = derivar(u, graus);
            E k = graus ? divisao(new Const("π"), num(180)) : UM;          // dentro de sin/cos/tan
            E kInv = graus ? divisao(num(180), new Const("π")) : UM;       // à saída de asin/acos/atan
            switch (n) {
                case "sin": return produto(List.of(k, fn("cos", u), du));
                case "cos": return produto(List.of(num(-1), k, fn("sin", u), du));
                case "tan": return produto(List.of(k, du, potencia(fn("cos", u), num(-2))));
                case "sqrt": return produto(List.of(du, potencia(produto(num(2), fn("sqrt", u)), num(-1))));
                case "ln": return divisao(du, u);
                case "log": return divisao(du, produto(u, fn("ln", num(10))));
                case "exp": return produto(f, du);
                case "asin": return produto(List.of(kInv, du, potencia(diferenca(UM, potencia(u, num(2))), num(-1, 2))));
                case "acos": return produto(List.of(num(-1), kInv, du, potencia(diferenca(UM, potencia(u, num(2))), num(-1, 2))));
                case "atan": return produto(List.of(kInv, du, potencia(soma(UM, potencia(u, num(2))), num(-1))));
                case "abs": return produto(List.of(divisao(u, fn("abs", u)), du));
                case "sinh": return produto(fn("cosh", u), du);
                case "cosh": return produto(fn("sinh", u), du);
                case "tanh": return produto(du, potencia(fn("cosh", u), num(-2)));
                case "asinh": return produto(du, potencia(soma(potencia(u, num(2)), UM), num(-1, 2)));
                case "acosh": return produto(du, potencia(diferenca(potencia(u, num(2)), UM), num(-1, 2)));
                case "atanh": return produto(du, potencia(diferenca(UM, potencia(u, num(2))), num(-1)));
                default: throw new UnsupportedOperationException(n);
            }
        }
        throw new UnsupportedOperationException("sem derivada");
    }

    static Num num(long n, long d) { return new Num(new Calculadora.Fracao(BigInteger.valueOf(n), BigInteger.valueOf(d))); }

    // ===================== ESCRITA =====================
    // números: decimal quando é exato (2.5, 0.000299817692), fração quando não é (1/3)
    static String numTexto(Calculadora.Fracao f) {
        if (f.ehInteiro()) return f.num.toString();
        BigInteger d = f.den;
        for (BigInteger p : new BigInteger[]{BigInteger.TWO, BigInteger.valueOf(5)}) while (d.mod(p).signum() == 0) d = d.divide(p);
        if (d.equals(BigInteger.ONE)) {
            String s = new java.math.BigDecimal(f.num).divide(new java.math.BigDecimal(f.den)).stripTrailingZeros().toPlainString();
            if (s.length() <= 20) return s;      // até 20 caracteres o decimal lê-se melhor do que a fração
        }
        return f.num + "/" + f.den;
    }

    // produto escrito como fração quando há expoentes negativos: 3x^(-2) -> 3/x^2
    static String textoProduto(Produto p) {
        Calculadora.Fracao c = Calculadora.Fracao.de(1);
        List<E> cima = new ArrayList<>(), baixo = new ArrayList<>();
        for (E f : p.fatores) {
            if (f instanceof Num) { c = c.vezes(((Num) f).v); continue; }
            if (f instanceof Pot && ((Pot) f).exp instanceof Num && ((Num) ((Pot) f).exp).negativo()) {
                baixo.add(potencia(((Pot) f).base, simetrico(((Pot) f).exp)));
            } else cima.add(f);
        }
        boolean neg = c.num.signum() < 0;
        Calculadora.Fracao ca = neg ? c.simetrico() : c;
        // com denominador, a fração do coeficiente divide-se: (1/2)·u/v -> u/(2v)
        String numCoef, denCoef;
        if (!baixo.isEmpty() || !ca.ehInteiro() && !cima.isEmpty() && numTexto(ca).contains("/")) {
            numCoef = ca.num.equals(BigInteger.ONE) ? "" : ca.num.toString();
            denCoef = ca.den.equals(BigInteger.ONE) ? "" : ca.den.toString();
        } else {
            numCoef = (ca.num.equals(BigInteger.ONE) && ca.den.equals(BigInteger.ONE)) ? "" : numTexto(ca);
            denCoef = "";
        }
        String cimaTxt = juntar(numCoef, cima);
        if (cimaTxt.isEmpty()) cimaTxt = "1";
        StringBuilder s = new StringBuilder(neg ? "-" : "");
        if (baixo.isEmpty() && denCoef.isEmpty()) return s.append(cimaTxt).toString();
        String baixoTxt = juntar(denCoef, baixo);
        // o numerador lê-se da esquerda para a direita, não precisa de parênteses;
        // o denominador precisa quando tem mais de um fator (2√(x), x·ln(10))
        boolean baixoSimples = baixo.size() + (denCoef.isEmpty() ? 0 : 1) <= 1;
        s.append(cimaTxt).append('/').append(baixoSimples ? baixoTxt : "(" + baixoTxt + ")");
        return s.toString();
    }

    private static String juntar(String coef, List<E> fatores) {
        StringBuilder s = new StringBuilder(coef);
        boolean soCoef = !coef.isEmpty();
        for (E f : fatores) {
            String t = f.texto();
            if (f instanceof Soma || t.startsWith("1/")) t = "(" + t + ")";
            if (s.length() > 0) {
                // o coeficiente cola ao fator seguinte (2x, 3sin(x), 2(x+1)); entre os outros fatores vai "·"
                boolean colar = soCoef && !Character.isDigit(t.charAt(0)) && t.charAt(0) != '-';
                if (!colar) s.append('·');
            }
            s.append(t);
            soCoef = false;
        }
        return s.toString();
    }
}
