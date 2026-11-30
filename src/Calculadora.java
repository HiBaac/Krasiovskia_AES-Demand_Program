import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.List;

// Motor da calculadora: lê uma expressão escrita no teclado e calcula o resultado.
// Tal como a NumWorks, dá o resultado exato (frações) sempre que a conta o permite
// e, ao lado, o valor aproximado. Ex.: "1/3" -> exato "1/3", aproximado "0.3333333333".
public class Calculadora {

    // ===================== ERROS =====================
    public static class ErroSintaxe extends Exception {
        ErroSintaxe(String m) { super(m); }
    }

    public static class ErroMatematico extends Exception {
        ErroMatematico(String m) { super(m); }
    }

    // usado por dentro: a conta tem algo que não dá valor exato (sin, π, √2...)
    private static class NaoExato extends Exception {
        NaoExato() { super(null, null, false, false); }
    }

    // ===================== RESULTADO =====================
    public static class Resultado {
        public final String exato;        // ex.: "1/3"; null se não houver forma exata diferente da aproximada
        public final String aproximado;   // ex.: "0.3333333333"
        public final double valor;

        Resultado(String exato, String aproximado, double valor) {
            this.exato = exato;
            this.aproximado = aproximado;
            this.valor = valor;
        }
    }

    private boolean graus = false;     // false = radianos (como a NumWorks vem de origem), true = graus
    private double ans = 0;            // último resultado (Ans)
    private Fracao ansExato = Fracao.ZERO;

    public boolean isGraus() { return graus; }
    public void setGraus(boolean graus) { this.graus = graus; }

    // calcula a expressão; se começar por um operador, usa o último resultado (ex.: "*2" -> "Ans*2")
    public Resultado calcular(String expressao) throws ErroSintaxe, ErroMatematico {
        String e = expressao.trim();
        if (e.isEmpty()) throw new ErroSintaxe("vazio");
        if ("+*/^×÷²!".indexOf(e.charAt(0)) >= 0) e = "ans" + e;

        No arvore = new Analisador(e, false).analisar();

        double v = arvore.aprox();
        if (Double.isNaN(v) || Double.isInfinite(v)) throw new ErroMatematico("indefinido");
        if (v == 0) v = 0;                                  // evita mostrar "-0"

        Fracao exato = null;
        try {
            exato = arvore.exato();
        } catch (NaoExato | ArithmeticException ignorado) {
            // fica só o valor aproximado
        }

        String aproximado = formatar(v);
        String textoExato = null;
        if (exato != null) {
            String f = exato.toString();
            // a fração irredutível aparece sempre que o resultado não é inteiro:
            //  - dízimas infinitas (1/3, 1/7), que o valor aproximado não consegue mostrar por inteiro;
            //  - divisões (10/4 -> 5/2) e decimais (0.5 -> 1/2, 0.75 -> 3/4, 0.1+0.2 -> 3/10).
            // Só fica de fora quando o denominador é enorme (ex.: 1E-20), que não ajudava nada.
            if (!exato.ehInteiro() && f.length() <= 30) {
                BigInteger d = exato.den;
                for (BigInteger p : new BigInteger[]{BigInteger.TWO, BigInteger.valueOf(5)}) {
                    while (d.mod(p).signum() == 0) d = d.divide(p);
                }
                boolean dizimaInfinita = !d.equals(BigInteger.ONE);
                boolean denominadorRazoavel = exato.den.compareTo(BigInteger.valueOf(1_000_000)) <= 0;
                if (dizimaInfinita || denominadorRazoavel) textoExato = f;
            }
            if (exato.ehInteiro() && exato.num.abs().toString().length() <= 15) {
                aproximado = exato.num.toString();          // inteiros grandes ficam certos até ao último dígito
            }
        }

        // factor(360): o resultado exato é a decomposição em primos
        if (arvore instanceof FuncaoN && ((FuncaoN) arvore).nome.equals("factor") && exato != null) {
            String fat = fatorizar(exato);
            if (fat != null && !fat.equals(exato.toString())) textoExato = fat;
        }
        // round(2.675,2): mostra só o número arredondado (sem a fração 107/40)
        if (arvore instanceof FuncaoN && ((FuncaoN) arvore).nome.equals("round")) textoExato = null;

        ans = v;
        ansExato = exato;
        return new Resultado(textoExato, aproximado, v);
    }

    // ===================== EXPRESSÕES COM VARIÁVEIS (funções e equações) =====================
    private double vx, vy, vz;                    // valores de x, y e z durante uma conta
    private double vn, vk;                        // n e k dentro de sum(...), product(...) e int(...)
    private final java.util.Map<Character, Fracao> ligadasExatas = new java.util.HashMap<>();

    public final class Expressao {
        private final No raiz;
        public final boolean usaX, usaY, usaZ;

        private Expressao(No raiz, java.util.Set<String> usadas) {
            this.raiz = raiz;
            usaX = usadas.contains("#x");
            usaY = usadas.contains("#y");
            usaZ = usadas.contains("#z");
        }

        // valor da expressão para os x, y, z dados; NaN se não existir (ex.: √x com x < 0)
        public double valor(double x, double y, double z) {
            vx = x; vy = y; vz = z;
            try {
                return raiz.aprox();
            } catch (ErroMatematico e) {
                return Double.NaN;
            }
        }

        public double valor(double x) { return valor(x, 0, 0); }

        // derivada em ordem a x, escrita como texto (ex.: "-0.5x^2+2.5x+3" -> "-x+2.5");
        // null se não houver derivada simbólica (ex.: fatorial)
        public String derivada() {
            try {
                return Simbolico.derivar(simbolico(raiz), graus).texto();
            } catch (RuntimeException | NaoExato e) {
                return null;
            }
        }
    }

    // passa a árvore da calculadora para a árvore simbólica (usada só para derivar)
    private Simbolico.E simbolico(No n) throws NaoExato {
        if (n instanceof Numero) return Simbolico.num(Fracao.deDecimal(((Numero) n).texto));
        if (n instanceof Variavel) return new Simbolico.Var(((Variavel) n).nome);
        if (n instanceof Constante) return new Simbolico.Const(((Constante) n).valor == Math.PI ? "π" : "e");
        if (n instanceof Ans) {
            try { return Simbolico.num(n.exato()); } catch (ErroMatematico e) { throw new NaoExato(); }
        }
        if (n instanceof Simetrico) return Simbolico.simetrico(simbolico(((Simetrico) n).a));
        if (n instanceof Binario) {
            Binario b = (Binario) n;
            Simbolico.E x = simbolico(b.a), y = simbolico(b.b);
            switch (b.op) {
                case '+': return Simbolico.soma(x, y);
                case '-': return Simbolico.diferenca(x, y);
                case '*': return Simbolico.produto(x, y);
                case '/': return Simbolico.divisao(x, y);
                default:  return Simbolico.potencia(x, y);
            }
        }
        if (n instanceof Funcao) return new Simbolico.Fn(((Funcao) n).nome, simbolico(((Funcao) n).a));
        if (n instanceof Derivada && ((Derivada) n).ponto == null) {
            try { return Simbolico.derivar(simbolico(((Derivada) n).f), graus); }
            catch (RuntimeException e) { throw new NaoExato(); }
        }
        throw new NaoExato();     // fatorial (e derivada num ponto): sem derivada simbólica
    }

    // ===================== FUNÇÕES DO UTILIZADOR (f, g, h…) =====================
    // como na NumWorks: uma função pode usar as outras — g(x) = d/dx(f(x)), h(x) = f(x) + g(x), f(2)…
    // f(a) é trocado pela expressão de f com cada x substituído por (a) antes de ler a conta
    private java.util.Map<String, String> funcoesUtilizador = java.util.Map.of();

    public void definirFuncoes(java.util.Map<String, String> funcoes) {
        java.util.Map<String, String> m = new java.util.HashMap<>();
        if (funcoes != null) for (java.util.Map.Entry<String, String> e : funcoes.entrySet())
            if (e.getValue() != null && !e.getValue().isBlank()) m.put(e.getKey().toLowerCase(java.util.Locale.ROOT), e.getValue());
        funcoesUtilizador = m;
    }

    private static String normalizar(String t) {
        return t.toLowerCase(java.util.Locale.ROOT)
                .replace('×', '*').replace('·', '*').replace('÷', '/')
                .replace('−', '-').replace("π", "pi").replace("√", "sqrt");
    }

    private String expandir(String t, int nivel) throws ErroSintaxe {
        if (funcoesUtilizador.isEmpty()) return t;
        StringBuilder out = new StringBuilder();
        int i = 0;
        while (i < t.length()) {
            char c = t.charAt(i);
            if (!Character.isLetter(c)) { out.append(c); i++; continue; }
            int j = i;
            while (j < t.length() && Character.isLetter(t.charAt(j))) j++;
            while (j < t.length() && t.charAt(j) >= '₀' && t.charAt(j) <= '₉') j++;     // f₁, g₂…
            String nome = t.substring(i, j);
            int k = j;
            while (k < t.length() && Character.isWhitespace(t.charAt(k))) k++;
            String corpo = funcoesUtilizador.get(nome);
            if (corpo == null || k >= t.length() || t.charAt(k) != '(') { out.append(nome); i = j; continue; }
            if (nivel > 12) throw new ErroSintaxe("função circular: " + nome);   // ex.: f(x) = f(x) + 1
            int prof = 0, fim = -1;
            for (int m = k; m < t.length(); m++) {
                char d = t.charAt(m);
                if (d == '(') prof++;
                else if (d == ')' && --prof == 0) { fim = m; break; }
            }
            if (fim < 0) throw new ErroSintaxe("falta )");
            String arg = expandir(t.substring(k + 1, fim), nivel + 1);
            String b = expandir(normalizar(corpo), nivel + 1);
            out.append('(').append(trocarX(b, arg)).append(')');
            i = fim + 1;
        }
        return out.toString();
    }

    // troca cada x por (arg), separando os nomes colados como o analisador faz ("exp" não tem nenhum x);
    // o x de "|x=" (derivada num ponto) é o nome da variável e fica; o valor depois do "=" é trocado
    private static String trocarX(String b, String arg) {
        String a = arg.trim();
        String novo = a.equals("x") ? "x" : "(" + a + ")";
        StringBuilder out = new StringBuilder();
        int i = 0;
        while (i < b.length()) {
            char c = b.charAt(i);
            // dentro de d/dx( ) o x é a variável da derivada: copia-se tal e qual;
            // sem "|x=" a seguir, a derivada passa a ser calculada no ponto pedido
            if (b.startsWith("d/dx(", i)) {
                int prof = 0, fim = -1;
                for (int m = i + 4; m < b.length(); m++) {
                    char d = b.charAt(m);
                    if (d == '(') prof++;
                    else if (d == ')' && --prof == 0) { fim = m; break; }
                }
                if (fim < 0) { out.append(b.substring(i)); break; }
                out.append(b, i, fim + 1);
                i = fim + 1;
                int k = i;
                while (k < b.length() && Character.isWhitespace(b.charAt(k))) k++;
                if ((k >= b.length() || b.charAt(k) != '|') && !novo.equals("x")) out.append("|x=").append(novo);
                continue;
            }
            if (c == '|') {
                java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\|\\s*x\\s*=").matcher(b);
                if (m.find(i) && m.start() == i) { out.append("|x="); i = m.end(); continue; }
            }
            if (!Character.isLetter(c)) { out.append(c); i++; continue; }
            int j = i;
            while (j < b.length() && Character.isLetter(b.charAt(j))) j++;
            String letras = b.substring(i, j);
            int k = 0;
            while (k < letras.length()) {
                String enc = null;
                for (String[] nm : NOMES)
                    if (letras.startsWith(nm[0], k) && (enc == null || nm[0].length() > enc.length())) enc = nm[0];
                if (enc == null) { out.append(letras.substring(k)); break; }      // o analisador dá o erro
                out.append(' ').append(enc.equals("x") ? novo : enc).append(' ');
                k += enc.length();
            }
            i = j;
        }
        return out.toString();
    }

    // lê uma expressão que pode usar x, y e z (ex.: "x^2-3x", "2x+y")
    public Expressao compilar(String texto) throws ErroSintaxe {
        String t = texto.trim();
        if (t.isEmpty()) throw new ErroSintaxe("vazio");
        Analisador a = new Analisador(t, true);
        No raiz = a.analisar();
        return new Expressao(raiz, a.variaveis);
    }

    // aproxima um decimal por uma fração simples (denominador até 1000): 1.5 -> "3/2"; null se não houver
    public static String fracaoSimples(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v) || Math.abs(v) > 1e9) return null;
        if (Math.abs(v - Math.rint(v)) < 1e-9) return null;              // inteiro: não vale a pena
        long h1 = 1, h0 = 0, k1 = 0, k0 = 1;
        double x = v;
        for (int i = 0; i < 25; i++) {
            long a = (long) Math.floor(x);
            long h2 = a * h1 + h0, k2 = a * k1 + k0;
            if (k2 > 1000) break;
            h0 = h1; h1 = h2; k0 = k1; k1 = k2;
            if (Math.abs(v - (double) h1 / k1) < 1e-9 * Math.max(1, Math.abs(v))) return h1 + "/" + k1;
            double resto = x - a;
            if (resto < 1e-12) break;
            x = 1 / resto;
        }
        return null;
    }

    // 10 algarismos significativos; notação científica para valores muito grandes ou muito pequenos
    public static String formatar(double v) {
        if (v == 0) return "0";
        BigDecimal b = new BigDecimal(v).round(new MathContext(10)).stripTrailingZeros();
        double a = Math.abs(v);
        if (a >= 1e10 || a < 1e-5) {
            String s = String.format(java.util.Locale.ROOT, "%.9E", b.doubleValue());   // 1.234500000E+12
            String mant = s.substring(0, s.indexOf('E'));
            int exp = Integer.parseInt(s.substring(s.indexOf('E') + 1));
            mant = new BigDecimal(mant).stripTrailingZeros().toPlainString();
            return mant + "E" + exp;
        }
        return b.toPlainString();
    }

    // ===================== FRAÇÕES EXATAS =====================
    static final class Fracao {
        static final Fracao ZERO = new Fracao(BigInteger.ZERO, BigInteger.ONE);
        final BigInteger num, den;

        Fracao(BigInteger n, BigInteger d) {
            if (d.signum() == 0) throw new ArithmeticException("divisão por zero");
            if (d.signum() < 0) { n = n.negate(); d = d.negate(); }
            BigInteger g = n.gcd(d);
            if (g.signum() != 0 && !g.equals(BigInteger.ONE)) { n = n.divide(g); d = d.divide(g); }
            num = n;
            den = d;
            if (num.bitLength() > 4000 || den.bitLength() > 4000) throw new ArithmeticException("grande demais");
        }

        static Fracao de(long n) { return new Fracao(BigInteger.valueOf(n), BigInteger.ONE); }

        static Fracao deDecimal(String s) {
            BigDecimal b = new BigDecimal(s);
            if (b.scale() <= 0) return new Fracao(b.toBigIntegerExact(), BigInteger.ONE);
            return new Fracao(b.unscaledValue(), BigInteger.TEN.pow(b.scale()));
        }

        boolean ehInteiro() { return den.equals(BigInteger.ONE); }
        boolean equals2(Fracao o) { return num.equals(o.num) && den.equals(o.den); }
        Fracao mais(Fracao o) { return new Fracao(num.multiply(o.den).add(o.num.multiply(den)), den.multiply(o.den)); }
        Fracao menos(Fracao o) { return new Fracao(num.multiply(o.den).subtract(o.num.multiply(den)), den.multiply(o.den)); }
        Fracao vezes(Fracao o) { return new Fracao(num.multiply(o.num), den.multiply(o.den)); }
        Fracao dividir(Fracao o) { return new Fracao(num.multiply(o.den), den.multiply(o.num)); }
        Fracao simetrico() { return new Fracao(num.negate(), den); }

        Fracao elevar(int e) {
            if (Math.abs(e) > 2000) throw new ArithmeticException("expoente grande demais");
            if (e < 0) return new Fracao(den.pow(-e), num.pow(-e));
            return new Fracao(num.pow(e), den.pow(e));
        }

        @Override
        public String toString() {
            return ehInteiro() ? num.toString() : num + "/" + den;
        }
    }

    // ===================== ÁRVORE DA EXPRESSÃO =====================
    private interface No {
        double aprox() throws ErroMatematico;
        Fracao exato() throws NaoExato, ErroMatematico;
    }

    private static final class Numero implements No {
        final String texto;
        Numero(String texto) { this.texto = texto; }
        public double aprox() { return Double.parseDouble(texto); }
        public Fracao exato() { return Fracao.deDecimal(texto); }
    }

    private final class Ans implements No {
        public double aprox() { return ans; }
        public Fracao exato() throws NaoExato {
            if (ansExato == null) throw new NaoExato();
            return ansExato;
        }
    }

    private final class Variavel implements No {
        final char nome;
        Variavel(char nome) { this.nome = nome; }
        public double aprox() {
            switch (nome) {
                case 'x': return vx;
                case 'y': return vy;
                case 'n': return vn;
                case 'k': return vk;
                default:  return vz;
            }
        }
        public Fracao exato() throws NaoExato {
            Fracao f = ligadasExatas.get(nome);         // n, k (ou x) dentro de sum(...)/product(...)
            if (f == null) throw new NaoExato();
            return f;
        }
    }

    private static final class Constante implements No {
        final double valor;
        Constante(double valor) { this.valor = valor; }
        public double aprox() { return valor; }
        public Fracao exato() throws NaoExato { throw new NaoExato(); }
    }

    private static final class Binario implements No {
        final char op;
        final No a, b;
        Binario(char op, No a, No b) { this.op = op; this.a = a; this.b = b; }

        public double aprox() throws ErroMatematico {
            double x = a.aprox(), y = b.aprox();
            switch (op) {
                case '+': return x + y;
                case '-': return x - y;
                case '*': return x * y;
                case '/':
                    if (y == 0) throw new ErroMatematico("divisão por zero");
                    return x / y;
                default:  // '^'
                    if (x == 0 && y <= 0) throw new ErroMatematico("0 elevado a não positivo");
                    if (x < 0 && y != Math.rint(y)) {
                        // raiz ímpar de negativo (ex.: (-8)^(1/3)) dá valor real; as outras não existem
                        double inv = 1 / y;
                        if (Math.abs(inv - Math.rint(inv)) < 1e-9 && ((long) Math.rint(inv)) % 2 != 0) {
                            return -Math.pow(-x, y);
                        }
                        throw new ErroMatematico("potência de negativo");
                    }
                    return Math.pow(x, y);
            }
        }

        public Fracao exato() throws NaoExato, ErroMatematico {
            Fracao x = a.exato(), y = b.exato();
            switch (op) {
                case '+': return x.mais(y);
                case '-': return x.menos(y);
                case '*': return x.vezes(y);
                case '/':
                    if (y.num.signum() == 0) throw new ErroMatematico("divisão por zero");
                    return x.dividir(y);
                default:
                    if (!y.ehInteiro() || y.num.bitLength() > 31) throw new NaoExato();
                    if (x.num.signum() == 0 && y.num.signum() <= 0) throw new ErroMatematico("0^0");
                    return x.elevar(y.num.intValue());
            }
        }
    }

    private static final class Simetrico implements No {
        final No a;
        Simetrico(No a) { this.a = a; }
        public double aprox() throws ErroMatematico { return -a.aprox(); }
        public Fracao exato() throws NaoExato, ErroMatematico { return a.exato().simetrico(); }
    }

    private static final class Fatorial implements No {
        final No a;
        Fatorial(No a) { this.a = a; }

        public double aprox() throws ErroMatematico {
            double x = a.aprox();
            if (x < 0 || x != Math.rint(x)) throw new ErroMatematico("fatorial");
            if (x > 170) throw new ErroMatematico("fatorial grande demais");
            double r = 1;
            for (int i = 2; i <= (int) x; i++) r *= i;
            return r;
        }

        public Fracao exato() throws NaoExato, ErroMatematico {
            Fracao x = a.exato();
            if (!x.ehInteiro() || x.num.signum() < 0) throw new ErroMatematico("fatorial");
            if (x.num.compareTo(BigInteger.valueOf(170)) > 0) throw new ErroMatematico("fatorial grande demais");
            BigInteger r = BigInteger.ONE;
            for (int i = 2; i <= x.num.intValue(); i++) r = r.multiply(BigInteger.valueOf(i));
            return new Fracao(r, BigInteger.ONE);
        }
    }

    private final class Funcao implements No {
        final String nome;
        final No a;
        Funcao(String nome, No a) { this.nome = nome; this.a = a; }

        public double aprox() throws ErroMatematico {
            double x = a.aprox();
            double ang = graus ? Math.toRadians(x) : x;
            switch (nome) {
                case "sqrt":
                    if (x < 0) throw new ErroMatematico("raiz de negativo");
                    return Math.sqrt(x);
                case "sin": return limpar(Math.sin(ang));
                case "cos": return limpar(Math.cos(ang));
                case "tan": {
                    if (Math.abs(limpar(Math.cos(ang))) == 0) throw new ErroMatematico("tangente indefinida");
                    return limpar(Math.tan(ang));
                }
                case "asin":
                case "acos": {
                    if (x < -1 || x > 1) throw new ErroMatematico("fora do domínio");
                    double r = nome.equals("asin") ? Math.asin(x) : Math.acos(x);
                    return graus ? limpar(Math.toDegrees(r)) : r;
                }
                case "atan": {
                    double r = Math.atan(x);
                    return graus ? limpar(Math.toDegrees(r)) : r;
                }
                case "ln":
                    if (x <= 0) throw new ErroMatematico("logaritmo");
                    return Math.log(x);
                case "log":
                    if (x <= 0) throw new ErroMatematico("logaritmo");
                    return Math.log10(x);
                case "exp": return Math.exp(x);
                case "sinh": return Math.sinh(x);
                case "cosh": return Math.cosh(x);
                case "tanh": return Math.tanh(x);
                case "asinh": return Math.log(x + Math.sqrt(x * x + 1));
                case "acosh":
                    if (x < 1) throw new ErroMatematico("fora do domínio");
                    return Math.log(x + Math.sqrt(x * x - 1));
                case "atanh":
                    if (x <= -1 || x >= 1) throw new ErroMatematico("fora do domínio");
                    return 0.5 * Math.log((1 + x) / (1 - x));
                default:  // abs
                    return Math.abs(x);
            }
        }

        public Fracao exato() throws NaoExato, ErroMatematico {
            if (nome.equals("abs")) {
                Fracao x = a.exato();
                return x.num.signum() < 0 ? x.simetrico() : x;
            }
            if (nome.equals("sqrt")) {
                // raiz exata só de quadrados perfeitos: √(9/4) = 3/2
                Fracao x = a.exato();
                if (x.num.signum() < 0) throw new ErroMatematico("raiz de negativo");
                BigInteger rn = x.num.sqrt(), rd = x.den.sqrt();
                if (rn.multiply(rn).equals(x.num) && rd.multiply(rd).equals(x.den)) return new Fracao(rn, rd);
            }
            throw new NaoExato();
        }

        // tira o "lixo" das contas com π: sin(π) dá 1.2E-16 em vez de 0
        private double limpar(double r) {
            if (Math.abs(r) < 1e-14) return 0;
            double arred = Math.rint(r * 1e12) / 1e12;
            return Math.abs(r - arred) < 1e-13 ? arred : r;
        }
    }


    // ===================== FUNÇÕES COM VÁRIOS VALORES (caixa de ferramentas da NumWorks) =====================
    // int(f,x,a,b)  sum(f,n,a,b)  product(f,n,a,b)  gcd  lcm  rem  quo  factor  floor  ceil  round  frac
    // binomial  permute  random()  randint(a,b)  log(x,a)  root(x,n)
    private final class FuncaoN implements No {
        final String nome;
        final No[] a;
        final char var;       // variável de int/sum/product (x, n ou k)
        FuncaoN(String nome, No[] a, char var) { this.nome = nome; this.a = a; this.var = var; }

        public double aprox() throws ErroMatematico {
            switch (nome) {
                case "int": return integral();
                case "sum":
                case "product": {
                    long[] lim = limites();
                    double r = nome.equals("sum") ? 0 : 1;
                    double guardado = lerVar();
                    try {
                        for (long i = lim[0]; i <= lim[1]; i++) {
                            porVar(i);
                            double t = a[0].aprox();
                            r = nome.equals("sum") ? r + t : r * t;
                        }
                    } finally {
                        porVar(guardado);
                    }
                    return r;
                }
                case "random": return Math.random();
                case "randint": {
                    long x = inteiro(a[0].aprox()), y = inteiro(a[1].aprox());
                    if (y < x) throw new ErroMatematico("intervalo");
                    return x + (long) Math.floor(Math.random() * (y - x + 1));
                }
                case "log": {
                    double x = a[0].aprox(), b = a[1].aprox();
                    if (x <= 0 || b <= 0 || b == 1) throw new ErroMatematico("logaritmo");
                    double r = Math.log(x) / Math.log(b);
                    double arred = Math.rint(r);
                    return Math.abs(r - arred) < 1e-12 ? arred : r;         // log(8,2) = 3 e não 2.9999999
                }
                case "root": {
                    double x = a[0].aprox(), n = a[1].aprox();
                    if (n == 0) throw new ErroMatematico("raiz de índice 0");
                    if (x < 0) {
                        if (n == Math.rint(n) && ((long) n) % 2 != 0) return -Math.pow(-x, 1 / n);
                        throw new ErroMatematico("raiz de negativo");
                    }
                    double r = Math.pow(x, 1 / n), arred = Math.rint(r);
                    return Math.abs(r - arred) < 1e-12 * Math.max(1, Math.abs(r)) ? arred : r;
                }
                case "floor": return Math.floor(a[0].aprox());
                case "ceil":  return Math.ceil(a[0].aprox());
                case "frac":  { double x = a[0].aprox(); return x - Math.floor(x); }
                case "round": {
                    double x = a[0].aprox();
                    int casas = a.length > 1 ? (int) inteiro(a[1].aprox()) : 0;
                    return BigDecimal.valueOf(x).setScale(casas, java.math.RoundingMode.HALF_UP).doubleValue();   // 2.675 -> 2.68
                }
                default:
                    // contas só de inteiros: gcd, lcm, rem, quo, binomial, permute, factor
                    try {
                        Fracao f = exato();
                        return f.num.doubleValue() / f.den.doubleValue();
                    } catch (NaoExato e) {
                        throw new ErroMatematico("só com inteiros");
                    }
            }
        }

        public Fracao exato() throws NaoExato, ErroMatematico {
            switch (nome) {
                case "int": case "random": case "randint": case "log": case "round":
                    if (nome.equals("round")) return arredondarExato();
                    if (nome.equals("log")) return logExato();
                    throw new NaoExato();
                case "sum":
                case "product": {
                    long[] lim = limites();
                    Fracao r = nome.equals("sum") ? Fracao.ZERO : Fracao.de(1);
                    Fracao antes = ligadasExatas.get(var);
                    double guardado = lerVar();
                    try {
                        for (long i = lim[0]; i <= lim[1]; i++) {
                            ligadasExatas.put(var, Fracao.de(i));
                            porVar(i);
                            Fracao t = a[0].exato();
                            r = nome.equals("sum") ? r.mais(t) : r.vezes(t);
                            // fração com números gigantes (ex.: sum(1/n^2,n,1,1000)): já não vale a pena ser exata,
                            // fica só o valor decimal, como na NumWorks (e a conta fica muito mais rápida)
                            if (r.den.bitLength() > 200 || r.num.bitLength() > 400) throw new NaoExato();
                        }
                    } finally {
                        if (antes == null) ligadasExatas.remove(var); else ligadasExatas.put(var, antes);
                        porVar(guardado);
                    }
                    return r;
                }
                case "root": return raizExata();
                case "floor": { Fracao x = a[0].exato(); return new Fracao(chao(x), BigInteger.ONE); }
                case "ceil":  { Fracao x = a[0].exato(); return new Fracao(chao(x.simetrico()).negate(), BigInteger.ONE); }
                case "frac":  { Fracao x = a[0].exato(); return x.menos(new Fracao(chao(x), BigInteger.ONE)); }
                case "factor": return a[0].exato();
                default:
                    break;
            }
            BigInteger[] v = new BigInteger[a.length];
            for (int i = 0; i < a.length; i++) {
                Fracao f = a[i].exato();
                if (!f.ehInteiro()) throw new ErroMatematico("só com inteiros");
                v[i] = f.num;
            }
            switch (nome) {
                case "gcd": {
                    BigInteger r = BigInteger.ZERO;
                    for (BigInteger b : v) r = r.gcd(b);
                    return new Fracao(r, BigInteger.ONE);
                }
                case "lcm": {
                    BigInteger r = BigInteger.ONE;
                    for (BigInteger b : v) {
                        if (b.signum() == 0) return Fracao.ZERO;
                        r = r.multiply(b.abs()).divide(r.gcd(b.abs()));
                    }
                    return new Fracao(r, BigInteger.ONE);
                }
                case "rem":
                case "quo": {
                    if (v[1].signum() == 0) throw new ErroMatematico("divisão por zero");
                    // como a NumWorks: quo = parte inteira por baixo, rem = o que sobra (rem(-7,3) = 2)
                    BigInteger[] qr = v[0].divideAndRemainder(v[1]);
                    BigInteger q = qr[0], r = qr[1];
                    if (r.signum() < 0) { r = r.add(v[1].abs()); q = v[1].signum() > 0 ? q.subtract(BigInteger.ONE) : q.add(BigInteger.ONE); }
                    return new Fracao(nome.equals("rem") ? r : q, BigInteger.ONE);
                }
                case "binomial":
                case "permute": {
                    BigInteger n = v[0], k = v[1];
                    if (k.signum() < 0 || n.signum() < 0 || k.compareTo(n) > 0) {
                        if (k.signum() >= 0 && n.signum() >= 0) return Fracao.ZERO;
                        throw new ErroMatematico("fora do domínio");
                    }
                    if (n.bitLength() > 31 || k.intValue() > 5000) throw new ErroMatematico("grande demais");
                    BigInteger r = BigInteger.ONE;
                    int kk = k.intValue();
                    for (int i = 0; i < kk; i++) r = r.multiply(n.subtract(BigInteger.valueOf(i)));
                    if (nome.equals("binomial")) {
                        BigInteger fk = BigInteger.ONE;
                        for (int i = 2; i <= kk; i++) fk = fk.multiply(BigInteger.valueOf(i));
                        r = r.divide(fk);
                    }
                    return new Fracao(r, BigInteger.ONE);
                }
                default:
                    throw new NaoExato();
            }
        }

        // ---- ajudas ----
        private double lerVar() { return var == 'n' ? vn : var == 'k' ? vk : vx; }
        private void porVar(double v) { if (var == 'n') vn = v; else if (var == 'k') vk = v; else vx = v; }

        private long[] limites() throws ErroMatematico {
            long de = inteiro(a[2].aprox()), ate = inteiro(a[3].aprox());
            if (ate - de > 100_000) throw new ErroMatematico("termos a mais");
            return new long[]{de, ate};
        }

        private long inteiro(double d) throws ErroMatematico {
            if (Double.isNaN(d) || Math.abs(d - Math.rint(d)) > 1e-9 || Math.abs(d) > 1e15) throw new ErroMatematico("só com inteiros");
            return (long) Math.rint(d);
        }

        private BigInteger chao(Fracao x) {
            BigInteger[] qr = x.num.divideAndRemainder(x.den);
            return x.num.signum() < 0 && qr[1].signum() != 0 ? qr[0].subtract(BigInteger.ONE) : qr[0];
        }

        private Fracao arredondarExato() throws NaoExato, ErroMatematico {
            Fracao x = a[0].exato();
            int casas = 0;
            if (a.length > 1) {
                Fracao c = a[1].exato();
                if (!c.ehInteiro() || c.num.abs().bitLength() > 10) throw new NaoExato();
                casas = c.num.intValue();
            }
            Fracao escala = Fracao.de(10).elevar(casas);
            Fracao y = x.vezes(escala).mais(new Fracao(BigInteger.ONE, BigInteger.TWO));
            boolean neg = x.num.signum() < 0;
            if (neg) y = x.simetrico().vezes(escala).mais(new Fracao(BigInteger.ONE, BigInteger.TWO));
            BigInteger r = chao(y);
            if (neg) r = r.negate();
            return new Fracao(r, BigInteger.ONE).dividir(escala);
        }

        // log(8,2) = 3 e log(1/9,3) = -2: exato quando dá inteiro
        private Fracao logExato() throws NaoExato, ErroMatematico {
            Fracao x = a[0].exato(), b = a[1].exato();
            if (x.num.signum() <= 0 || b.num.signum() <= 0 || (b.ehInteiro() && b.num.equals(BigInteger.ONE)))
                throw new ErroMatematico("logaritmo");
            double r = Math.rint(Math.log(x.num.doubleValue() / x.den.doubleValue()) / Math.log(b.num.doubleValue() / b.den.doubleValue()));
            if (Math.abs(r) > 2000) throw new NaoExato();
            if (b.elevar((int) r).equals2(x)) return Fracao.de((long) r);
            throw new NaoExato();
        }

        // root(27,3) = 3 e root(1/32,5) = 1/2: exato quando a raiz é certa
        private Fracao raizExata() throws NaoExato, ErroMatematico {
            Fracao x = a[0].exato(), n = a[1].exato();
            if (!n.ehInteiro() || n.num.signum() <= 0 || n.num.bitLength() > 10) throw new NaoExato();
            int k = n.num.intValue();
            boolean neg = x.num.signum() < 0;
            if (neg && k % 2 == 0) throw new ErroMatematico("raiz de negativo");
            BigInteger rn = raizInteira(x.num.abs(), k), rd = raizInteira(x.den, k);
            if (rn == null || rd == null) throw new NaoExato();
            return new Fracao(neg ? rn.negate() : rn, rd);
        }

        private BigInteger raizInteira(BigInteger v, int k) {
            if (v.signum() == 0) return BigInteger.ZERO;
            BigInteger r = BigInteger.valueOf(Math.round(Math.pow(v.doubleValue(), 1.0 / k)));
            for (int d = -1; d <= 1; d++) {
                BigInteger c = r.add(BigInteger.valueOf(d));
                if (c.signum() >= 0 && c.pow(k).equals(v)) return c;
            }
            return null;
        }

        // integral numérica (Simpson adaptativo), com x a percorrer de a até b
        private double integral() throws ErroMatematico {
            double de = a[2].aprox(), ate = a[3].aprox();
            if (Double.isNaN(de) || Double.isNaN(ate) || Double.isInfinite(de) || Double.isInfinite(ate))
                throw new ErroMatematico("limites");
            if (de == ate) return 0;
            double guardado = lerVar();
            try {
                double fa = f(de), fb = f(ate), m = (de + ate) / 2, fm = f(m);
                double inteiro = (ate - de) / 6 * (fa + 4 * fm + fb);
                double r = simpson(de, ate, fa, fm, fb, inteiro, 1e-10, 40);
                double arred = Math.rint(r * 1e9) / 1e9;                     // 0.3333333333 em vez de 0.33333333329
                return Math.abs(r - arred) < 1e-10 * Math.max(1, Math.abs(r)) ? arred : r;
            } finally {
                porVar(guardado);
            }
        }

        private double f(double v) throws ErroMatematico {
            porVar(v);
            double r = a[0].aprox();
            if (Double.isNaN(r) || Double.isInfinite(r)) throw new ErroMatematico("indefinido");
            return r;
        }

        private double simpson(double l, double r, double fl, double fm, double fr, double todo, double eps, int prof) throws ErroMatematico {
            double m = (l + r) / 2, lm = (l + m) / 2, rm = (m + r) / 2;
            double flm = f(lm), frm = f(rm);
            double esq = (m - l) / 6 * (fl + 4 * flm + fm), dir = (r - m) / 6 * (fm + 4 * frm + fr);
            if (prof <= 0 || Math.abs(esq + dir - todo) <= 15 * eps) return esq + dir + (esq + dir - todo) / 15;
            return simpson(l, m, fl, flm, fm, esq, eps / 2, prof - 1) + simpson(m, r, fm, frm, fr, dir, eps / 2, prof - 1);
        }
    }

    // decomposição em fatores primos: factor(360) -> "2^3*3^2*5"; factor(12/35) -> "(2^2*3)/(5*7)"
    static String fatorizar(Fracao f) {
        if (f.num.signum() == 0) return "0";
        String n = fatores(f.num.abs()), d = fatores(f.den);
        if (n == null || d == null) return null;
        String s = f.ehInteiro() ? n : (n.contains("*") ? "(" + n + ")" : n) + "/" + (d.contains("*") ? "(" + d + ")" : d);
        return f.num.signum() < 0 ? "-" + s : s;
    }

    private static String fatores(BigInteger v) {
        if (v.equals(BigInteger.ONE)) return "1";
        if (v.bitLength() > 62) return null;                           // grande demais para fatorizar depressa
        long n = v.longValue();
        StringBuilder sb = new StringBuilder();
        for (long p = 2; p * p <= n; p += (p == 2 ? 1 : 2)) {
            if (p > 3_000_000) break;
            int e = 0;
            while (n % p == 0) { n /= p; e++; }
            if (e > 0) {
                if (sb.length() > 0) sb.append('*');
                sb.append(p);
                if (e > 1) sb.append('^').append(e);
            }
        }
        if (n > 1) {
            if (sb.length() > 0) sb.append('*');
            sb.append(n);
        }
        return sb.toString();
    }

    // ===================== DERIVADA: d/dx(f)|x=a =====================
    // como na NumWorks: d/dx(20x-5x^2)|x=3 dá -10; sem "|x=a" (ou com |x=x) é a função derivada, para as Funções.
    // A derivada é calculada de forma simbólica (exata); se não houver (ex.: com fatorial), usa uma aproximação numérica.
    private final class Derivada implements No {
        final No f;           // a função a derivar (em x)
        final No ponto;       // onde se calcula; null = no x atual (função derivada)
        final No df;          // derivada simbólica já lida como expressão; null se não houver
        Derivada(No f, No ponto, No df) { this.f = f; this.ponto = ponto; this.df = df; }

        public double aprox() throws ErroMatematico {
            double guardado = vx;
            double a = ponto == null ? vx : ponto.aprox();
            try {
                vx = a;
                if (df != null) return df.aprox();
                // aproximação numérica: diferença central
                double h = 1e-5 * Math.max(1, Math.abs(a));
                vx = a + h; double f1 = f.aprox();
                vx = a - h; double f0 = f.aprox();
                return (f1 - f0) / (2 * h);
            } finally {
                vx = guardado;
            }
        }

        public Fracao exato() throws NaoExato, ErroMatematico {
            // exato quando a derivada é um polinómio e o ponto é exato (ex.: d/dx(x^2)|x=1/2 = 1)
            if (df == null || ponto == null) throw new NaoExato();
            Fracao a = ponto.exato();
            return substituir(df, a).exato();
        }
    }

    // troca x pelo número a (para contas exatas dentro de d/dx(...)|x=a)
    private No substituir(No n, Fracao a) {
        if (n instanceof Variavel && ((Variavel) n).nome == 'x') {
            Fracao v = a;
            return new No() {
                public double aprox() { return v.num.doubleValue() / v.den.doubleValue(); }
                public Fracao exato() { return v; }
            };
        }
        if (n instanceof Binario) { Binario b = (Binario) n; return new Binario(b.op, substituir(b.a, a), substituir(b.b, a)); }
        if (n instanceof Simetrico) return new Simetrico(substituir(((Simetrico) n).a, a));
        if (n instanceof Funcao) return new Funcao(((Funcao) n).nome, substituir(((Funcao) n).a, a));
        return n;
    }

    // ===================== LEITURA DA EXPRESSÃO =====================
    // nomes aceites (o que se escreve no teclado) e o nome interno
    private static final String[][] NOMES = {
        {"arcsin", "asin"}, {"arccos", "acos"}, {"arctan", "atan"},
        {"asin", "asin"}, {"acos", "acos"}, {"atan", "atan"},
        {"sqrt", "sqrt"}, {"raiz", "sqrt"},
        {"sin", "sin"}, {"sen", "sin"}, {"cos", "cos"}, {"tan", "tan"}, {"tg", "tan"},
        {"ln", "ln"}, {"log", "log"}, {"exp", "exp"}, {"abs", "abs"},
        // hiperbólicas
        {"sinh", "sinh"}, {"senh", "sinh"}, {"cosh", "cosh"}, {"tanh", "tanh"}, {"tgh", "tanh"},
        {"arsinh", "asinh"}, {"arcosh", "acosh"}, {"artanh", "atanh"},
        {"asinh", "asinh"}, {"acosh", "acosh"}, {"atanh", "atanh"},
        // funções com vários valores (como na caixa de ferramentas da NumWorks)
        {"int", "int"}, {"sum", "sum"}, {"product", "product"},
        {"gcd", "gcd"}, {"mdc", "gcd"}, {"lcm", "lcm"}, {"mmc", "lcm"},
        {"rem", "rem"}, {"quo", "quo"}, {"factor", "factor"},
        {"floor", "floor"}, {"ceil", "ceil"}, {"ceiling", "ceil"}, {"round", "round"}, {"frac", "frac"},
        {"binomial", "binomial"}, {"permute", "permute"}, {"random", "random"}, {"randint", "randint"},
        {"root", "root"},
        {"ans", "#ans"}, {"pi", "#pi"}, {"e", "#e"},
        {"x", "#x"}, {"y", "#y"}, {"z", "#z"}, {"n", "#n"}, {"k", "#k"}
    };

    // funções que recebem vários valores separados por vírgula (ou ;)
    private static final java.util.Set<String> VARIOS = java.util.Set.of(
        "int", "sum", "product", "gcd", "lcm", "rem", "quo", "binomial", "permute", "randint", "random",
        "round", "log", "root");
    // funções novas que vão para o nó FuncaoN
    private static final java.util.Set<String> NOVAS = java.util.Set.of(
        "int", "sum", "product", "gcd", "lcm", "rem", "quo", "factor", "floor", "ceil", "round", "frac",
        "binomial", "permute", "random", "randint", "root");

    private final class Analisador {
        private final List<String> fichas = new ArrayList<>();
        private int pos = 0;
        private final boolean comVariaveis;                 // x, y, z só nas funções e equações
        private int dentroDerivada = 0;                     // dentro de d/dx(...) o x é sempre permitido
        private final java.util.Map<Character, Integer> ligadas = new java.util.HashMap<>();   // variáveis de int/sum/product
        final java.util.Set<String> variaveis = new java.util.HashSet<>();

        Analisador(String texto, boolean comVariaveis) throws ErroSintaxe {
            this.comVariaveis = comVariaveis;
            dividir(expandir(normalizar(texto), 0));
        }

        // divide o texto em fichas: números, nomes, operadores e parênteses
        // nas funções com vários valores (ex.: gcd(12,18), log(8,2)) a vírgula separa os valores;
        // fora delas continua a ser a vírgula decimal (2,5 = 2.5). O ";" separa sempre.
        private void dividir(String t) throws ErroSintaxe {
            int i = 0;
            java.util.ArrayDeque<Boolean> pilha = new java.util.ArrayDeque<>();   // cada "(": é de uma função com vários valores?
            while (i < t.length()) {
                char c = t.charAt(i);
                if (Character.isWhitespace(c)) { i++; continue; }
                boolean separa = !pilha.isEmpty() && pilha.peek();

                if (c == ';' || (c == ',' && separa)) {
                    fichas.add(",");
                    i++;
                    continue;
                }

                if (Character.isDigit(c) || c == '.' || c == ',') {
                    StringBuilder n = new StringBuilder();
                    boolean ponto = false;
                    while (i < t.length() && (Character.isDigit(t.charAt(i)) || t.charAt(i) == '.' || (t.charAt(i) == ',' && !separa))) {
                        char d = t.charAt(i);
                        if (d == '.' || d == ',') {
                            if (ponto) throw new ErroSintaxe("dois pontos decimais");
                            ponto = true;
                            n.append('.');
                        } else {
                            n.append(d);
                        }
                        i++;
                    }
                    if (n.toString().equals(".")) throw new ErroSintaxe("número inválido");
                    // notação científica com E maiúsculo, como na NumWorks: 2E3 = 2000
                    // (o texto já está em minúsculas, por isso aceita "e" seguido de dígito ou sinal e dígito)
                    if (i < t.length() && t.charAt(i) == 'e' && i + 1 < t.length()
                            && (Character.isDigit(t.charAt(i + 1))
                                || ((t.charAt(i + 1) == '-' || t.charAt(i + 1) == '+') && i + 2 < t.length() && Character.isDigit(t.charAt(i + 2))))) {
                        int j = i + 1;
                        StringBuilder exp = new StringBuilder();
                        if (t.charAt(j) == '-' || t.charAt(j) == '+') exp.append(t.charAt(j++));
                        while (j < t.length() && Character.isDigit(t.charAt(j))) exp.append(t.charAt(j++));
                        n.append('E').append(exp);
                        i = j;
                    }
                    fichas.add(n.toString());
                    continue;
                }

                // d/dx( : derivada (como na NumWorks)
                if (t.startsWith("d/dx(", i)) {
                    fichas.add("#ddx");
                    i += 4;                 // o "(" fica para a leitura do argumento
                    continue;
                }

                if (Character.isLetter(c)) {
                    int j = i;
                    while (j < t.length() && Character.isLetter(t.charAt(j))) j++;
                    String letras = t.substring(i, j);
                    // separa nomes colados: "2pie" -> pi, e
                    int k = 0;
                    while (k < letras.length()) {
                        String encontrado = null, interno = null;
                        for (String[] nm : NOMES) {
                            if (letras.startsWith(nm[0], k) && (encontrado == null || nm[0].length() > encontrado.length())) {
                                encontrado = nm[0];
                                interno = nm[1];
                            }
                        }
                        if (encontrado == null) throw new ErroSintaxe("nome desconhecido: " + letras.substring(k));
                        fichas.add(interno);
                        k += encontrado.length();
                    }
                    i = j;
                    continue;
                }

                if ("+-*/^()!²|=".indexOf(c) >= 0) {
                    if (c == '(') {
                        String antes = fichas.isEmpty() ? "" : fichas.get(fichas.size() - 1);
                        pilha.push(VARIOS.contains(antes));
                    } else if (c == ')' && !pilha.isEmpty()) {
                        pilha.pop();
                    }
                    fichas.add(String.valueOf(c));
                    i++;
                    continue;
                }
                throw new ErroSintaxe("símbolo inválido: " + c);
            }
        }

        No analisar() throws ErroSintaxe {
            No n = soma();
            if (pos < fichas.size()) throw new ErroSintaxe("sobra: " + fichas.get(pos));
            return n;
        }

        private String espreitar() { return pos < fichas.size() ? fichas.get(pos) : null; }

        private boolean aceitar(String s) {
            if (s.equals(espreitar())) { pos++; return true; }
            return false;
        }

        // soma := produto (('+' | '-') produto)*
        private No soma() throws ErroSintaxe {
            No n = produto();
            while (true) {
                if (aceitar("+")) n = new Binario('+', n, produto());
                else if (aceitar("-")) n = new Binario('-', n, produto());
                else return n;
            }
        }

        // produto := sinal (('*' | '/' | multiplicação implícita) sinal)*      ex.: 2π, 3(4+1), 2sin(30)
        private No produto() throws ErroSintaxe {
            No n = sinal();
            while (true) {
                if (aceitar("*")) n = new Binario('*', n, sinal());
                else if (aceitar("/")) n = new Binario('/', n, sinal());
                else if (comecaPrimario()) n = new Binario('*', n, potencia());
                else return n;
            }
        }

        private boolean comecaPrimario() {
            String f = espreitar();
            if (f == null) return false;
            return f.equals("(") || Character.isDigit(f.charAt(0)) || f.charAt(0) == '.'
                    || f.startsWith("#") || Character.isLetter(f.charAt(0));
        }

        // sinal := ('-' | '+') sinal | potencia          (-2^2 = -4, como na NumWorks)
        private No sinal() throws ErroSintaxe {
            if (aceitar("-")) return new Simetrico(sinal());
            if (aceitar("+")) return sinal();
            return potencia();
        }

        // potencia := posfixo ('^' sinal)?              (2^3^2 = 2^9: da direita para a esquerda)
        private No potencia() throws ErroSintaxe {
            No base = posfixo();
            if (aceitar("^")) return new Binario('^', base, sinal());
            return base;
        }

        // posfixo := primario ('!' | '²')*
        private No posfixo() throws ErroSintaxe {
            No n = primario();
            while (true) {
                if (aceitar("!")) n = new Fatorial(n);
                else if (aceitar("²")) n = new Binario('^', n, new Numero("2"));
                else return n;
            }
        }

        private No primario() throws ErroSintaxe {
            String f = espreitar();
            if (f == null) throw new ErroSintaxe("falta um valor");
            pos++;

            if (f.equals("(")) {
                No n = soma();
                if (!aceitar(")")) throw new ErroSintaxe("falta )");
                return n;
            }
            if (Character.isDigit(f.charAt(0)) || f.charAt(0) == '.') return new Numero(f);
            switch (f) {
                case "#ans": return new Ans();
                case "#pi":  return new Constante(Math.PI);
                case "#e":   return new Constante(Math.E);
                case "#ddx":
                    return derivada();
                case "#x":
                case "#y":
                case "#z":
                case "#n":
                case "#k": {
                    char v = f.charAt(1);
                    if (ligadas.getOrDefault(v, 0) > 0) return new Variavel(v);     // x/n/k de int, sum, product
                    if (v == 'n' || v == 'k') throw new ErroSintaxe(v + " só dentro de sum, product ou int");
                    if (!comVariaveis && !(v == 'x' && dentroDerivada > 0))
                        throw new ErroSintaxe("variável fora das funções");
                    variaveis.add(f);
                    return new Variavel(v);
                }
                default:
                    break;
            }
            if (Character.isLetter(f.charAt(0))) {
                if (NOVAS.contains(f) || (f.equals("log") && temVirgula())) return funcaoN(f);
                // funções: com parênteses, ou só √ (sqrt) aplicada ao valor seguinte: √9
                if (aceitar("(")) {
                    No arg = soma();
                    if (!aceitar(")")) throw new ErroSintaxe("falta )");
                    return new Funcao(f, arg);
                }
                if (f.equals("sqrt")) return new Funcao(f, posfixo());
                throw new ErroSintaxe("falta ( depois de " + f);
            }
            throw new ErroSintaxe("inesperado: " + f);
        }

        // há uma vírgula ao nível destes parênteses? (log(x) ou log(x,a))
        private boolean temVirgula() {
            if (!"(".equals(espreitar())) return false;
            int nivel = 0;
            for (int j = pos; j < fichas.size(); j++) {
                String s = fichas.get(j);
                if (s.equals("(")) nivel++;
                else if (s.equals(")")) { if (--nivel == 0) return false; }
                else if (s.equals(",") && nivel == 1) return true;
            }
            return false;
        }

        // nome( v1 , v2 , ... )  — em int/sum/product a 2.ª ficha é a variável (x, n ou k)
        private No funcaoN(String nome) throws ErroSintaxe {
            if (!aceitar("(")) throw new ErroSintaxe("falta ( depois de " + nome);
            List<No> args = new ArrayList<>();
            char var = 0;
            boolean comVar = nome.equals("int") || nome.equals("sum") || nome.equals("product");
            if (comVar) {
                // descobre a variável antes de ler a função: int(x^2,x,0,1)
                int nivel = 0, j = pos;
                for (; j < fichas.size(); j++) {
                    String s = fichas.get(j);
                    if (s.equals("(")) nivel++;
                    else if (s.equals(")")) { if (nivel-- == 0) break; }
                    else if (s.equals(",") && nivel == 0) break;
                }
                String v = j + 1 < fichas.size() ? fichas.get(j + 1) : null;
                if (j >= fichas.size() || !",".equals(fichas.get(j)) || v == null
                        || !(v.equals("#x") || v.equals("#n") || v.equals("#k")))
                    throw new ErroSintaxe("escreve " + nome + "(função, variável, início, fim)");
                var = v.charAt(1);
                ligadas.merge(var, 1, Integer::sum);
                try {
                    args.add(soma());
                } finally {
                    ligadas.merge(var, -1, Integer::sum);
                }
                if (!aceitar(",")) throw new ErroSintaxe("falta ,");
                pos++;                                           // a variável
                args.add(null);
            } else if (!")".equals(espreitar())) {
                args.add(soma());
            }
            while (aceitar(",")) args.add(soma());
            if (!aceitar(")")) throw new ErroSintaxe("falta )");
            if (comVar) args.remove(1);
            int n = args.size();
            int min, max;
            switch (nome) {
                case "int": case "sum": case "product": min = max = 3; break;
                case "random": min = max = 0; break;
                case "gcd": case "lcm": min = 2; max = 50; break;
                case "round": min = 1; max = 2; break;
                case "factor": case "floor": case "ceil": case "frac": min = max = 1; break;
                default: min = max = 2;          // rem, quo, binomial, permute, randint, log, root
            }
            if (n < min || n > max) throw new ErroSintaxe(nome + ": número de valores errado");
            No[] a = new No[comVar ? 4 : n];
            if (comVar) { a[0] = args.get(0); a[1] = null; a[2] = args.get(1); a[3] = args.get(2); }
            else for (int i = 0; i < n; i++) a[i] = args.get(i);
            return new FuncaoN(nome, a, var);
        }

        // d/dx( f ) [ |x= a ]
        private No derivada() throws ErroSintaxe {
            if (!aceitar("(")) throw new ErroSintaxe("falta ( depois de d/dx");
            dentroDerivada++;
            No f;
            try {
                f = soma();
            } finally {
                dentroDerivada--;
            }
            if (!aceitar(")")) throw new ErroSintaxe("falta )");
            No ponto = null;
            if (aceitar("|")) {
                if (!aceitar("#x") || !aceitar("=")) throw new ErroSintaxe("escreve |x= e o valor");
                if ("#x".equals(espreitar()) && (pos + 1 >= fichas.size() || !"(".equals(fichas.get(pos + 1)))) {
                    pos++;                       // |x=x: a própria função derivada
                } else {
                    ponto = produto();
                }
            }
            if (ponto == null) {
                if (!comVariaveis) throw new ErroSintaxe("falta |x= e o valor");
                variaveis.add("#x");
            }
            // derivada simbólica, lida de novo como expressão em x
            No df = null;
            try {
                String texto = Simbolico.derivar(simbolico(f), graus).texto();
                Analisador a = new Analisador(texto, true);
                df = a.analisar();
            } catch (NaoExato | ErroSintaxe | RuntimeException e) {
                df = null;                       // fica a aproximação numérica
            }
            return new Derivada(f, ponto, df);
        }
    }
}
