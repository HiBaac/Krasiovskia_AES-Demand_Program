import java.util.ArrayList;
import java.util.Map;

// Resolve as equações da aplicação "Equações":
//  - uma equação com uma incógnita: 1.º e 2.º grau de forma exata; as outras por aproximação entre -100 e 100;
//  - sistemas lineares com até 3 equações e 3 incógnitas (x, y, z).
// Devolve linhas de texto: "x = 2" (resultado), "!..." (erro) ou "~..." (nota).
public class SolucionadorEquacoes {

    private static final double EPS = 1e-9;
    private final Calculadora motor;

    public SolucionadorEquacoes(Calculadora motor) {
        this.motor = motor;
    }

    // f(x, y, z) = lado esquerdo - lado direito
    private static final class Equacao {
        final Calculadora.Expressao esq, dir;
        Equacao(Calculadora.Expressao esq, Calculadora.Expressao dir) { this.esq = esq; this.dir = dir; }
        double f(double x, double y, double z) { return esq.valor(x, y, z) - (dir == null ? 0 : dir.valor(x, y, z)); }
        boolean usa(char v) {
            boolean e = v == 'x' ? esq.usaX : v == 'y' ? esq.usaY : esq.usaZ;
            boolean d = dir != null && (v == 'x' ? dir.usaX : v == 'y' ? dir.usaY : dir.usaZ);
            return e || d;
        }
    }

    public ArrayList<String> resolver(String[] textos, Map<String, String> t) throws Calculadora.ErroSintaxe {
        ArrayList<String> r = new ArrayList<>();
        ArrayList<Equacao> eqs = new ArrayList<>();
        for (String s : textos) {
            if (s == null || s.trim().isEmpty()) continue;
            String[] lados = s.split("=", -1);
            if (lados.length > 2) throw new Calculadora.ErroSintaxe("dois sinais de igual");
            Calculadora.Expressao esq = motor.compilar(lados[0]);
            Calculadora.Expressao dir = lados.length == 2 ? motor.compilar(lados[1]) : null;   // sem "=" fica "= 0"
            eqs.add(new Equacao(esq, dir));
        }
        if (eqs.isEmpty()) return r;

        // incógnitas usadas, pela ordem x, y, z
        StringBuilder vars = new StringBuilder();
        for (char v : new char[]{'x', 'y', 'z'}) {
            for (Equacao e : eqs) {
                if (e.usa(v)) { vars.append(v); break; }
            }
        }

        if (eqs.size() == 1 && vars.length() <= 1) {
            resolverUmaIncognita(eqs.get(0), vars.length() == 0 ? 'x' : vars.charAt(0), r, t);
        } else {
            resolverSistema(eqs, vars.toString(), r, t);
        }
        return r;
    }

    // ===================== UMA EQUAÇÃO, UMA INCÓGNITA =====================
    private void resolverUmaIncognita(Equacao e, char v, ArrayList<String> r, Map<String, String> t) {
        // coeficientes a, b, c tirados de f(-1), f(0), f(1); confirma-se o grau com f(2) e f(3)
        double fm1 = val(e, v, -1), f0 = val(e, v, 0), f1 = val(e, v, 1);
        double c = f0, a = (f1 + fm1 - 2 * f0) / 2, b = (f1 - fm1) / 2;
        boolean polinomio = !Double.isNaN(fm1) && !Double.isNaN(f0) && !Double.isNaN(f1);
        for (double x : new double[]{2, 3, -2.5, 0.5}) {
            double esperado = a * x * x + b * x + c, real = val(e, v, x);
            if (Double.isNaN(real) || Math.abs(real - esperado) > 1e-7 * Math.max(1, Math.abs(real))) polinomio = false;
        }
        a = limpar(a); b = limpar(b); c = limpar(c);

        if (polinomio && a == 0) {
            if (b == 0) {
                r.add(c == 0 ? "~" + t.get("eqInfinite") : "!" + t.get("eqNone"));
            } else {
                r.add(v + " = " + numero(-c / b));
            }
            return;
        }

        if (polinomio) {
            double delta = limpar(b * b - 4 * a * c);
            r.add("~Δ = " + numero(delta));
            if (delta < 0) {
                r.add("!" + t.get("eqNoReal"));
                // soluções complexas, como na calculadora: -b/2a ± i·√(-Δ)/2a
                double re = limpar(-b / (2 * a)), im = Math.abs(Math.sqrt(-delta) / (2 * a));
                r.add(v + "₁ = " + complexo(re, -im));
                r.add(v + "₂ = " + complexo(re, im));
            } else if (delta == 0) {
                r.add(v + " = " + numero(-b / (2 * a)));
            } else {
                double s = Math.sqrt(delta);
                double x1 = (-b - s) / (2 * a), x2 = (-b + s) / (2 * a);
                double menor = Math.min(x1, x2), maior = Math.max(x1, x2);
                r.add(v + "₁ = " + numero(menor));
                r.add(v + "₂ = " + numero(maior));
            }
            return;
        }

        // outras equações: procura mudanças de sinal entre -100 e 100 e afina com bissecção
        ArrayList<Double> raizes = new ArrayList<>();
        int n = 40000;
        double ini = -100, fim = 100, passo = (fim - ini) / n;
        double xAnt = ini, fAnt = val(e, v, ini);
        for (int i = 1; i <= n && raizes.size() < 500; i++) {
            double x = ini + i * passo, fx = val(e, v, x);
            if (!Double.isNaN(fAnt) && !Double.isNaN(fx)) {
                if (fx == 0) {
                    juntar(raizes, x);
                } else if (fAnt * fx < 0) {
                    double raiz = bisseccao(e, v, xAnt, x);
                    // descarta "falsas raízes" de descontinuidades como 1/x em 0
                    if (Math.abs(val(e, v, raiz)) < 1e-6) juntar(raizes, raiz);
                }
            }
            xAnt = x;
            fAnt = fx;
        }
        // ficam as 10 mais perto de 0, por ordem crescente (sin(x) = 0.5 tem dezenas de soluções)
        raizes.sort((p, q) -> Double.compare(Math.abs(p), Math.abs(q)));
        while (raizes.size() > 10) raizes.remove(raizes.size() - 1);
        raizes.sort(Double::compare);
        if (raizes.isEmpty()) {
            r.add("!" + t.get("eqNone"));
        } else {
            for (int i = 0; i < raizes.size(); i++) {
                r.add(v + (raizes.size() > 1 ? indice(i + 1) : "") + " ≈ " + Calculadora.formatar(arred(raizes.get(i))));
            }
        }
        r.add("~" + t.get("eqNumeric"));
    }

    private static double val(Equacao e, char v, double x) {
        return v == 'x' ? e.f(x, 0, 0) : v == 'y' ? e.f(0, x, 0) : e.f(0, 0, x);
    }

    private static double bisseccao(Equacao e, char v, double a, double b) {
        double fa = val(e, v, a);
        for (int i = 0; i < 80; i++) {
            double m = (a + b) / 2, fm = val(e, v, m);
            if (fm == 0) return m;
            if (fa * fm < 0) b = m;
            else { a = m; fa = fm; }
        }
        return (a + b) / 2;
    }

    private static void juntar(ArrayList<Double> lista, double x) {
        for (double y : lista) if (Math.abs(y - x) < 1e-6) return;
        lista.add(x);
    }

    // ===================== SISTEMAS LINEARES =====================
    private void resolverSistema(ArrayList<Equacao> eqs, String vars, ArrayList<String> r, Map<String, String> t) {
        int m = eqs.size(), n = vars.length();
        if (n == 0) {
            // só números: cada equação é verdadeira ou falsa
            boolean todas = true;
            for (Equacao e : eqs) if (Math.abs(e.f(0, 0, 0)) > EPS) todas = false;
            r.add(todas ? "~" + t.get("eqInfinite") : "!" + t.get("eqNone"));
            return;
        }

        // matriz aumentada: cada equação tem de ser a1·x + a2·y + a3·z + c = 0
        double[][] A = new double[m][n + 1];
        double[] p = {1.3, -0.7, 2.1};
        for (int i = 0; i < m; i++) {
            Equacao e = eqs.get(i);
            double c = e.f(0, 0, 0);
            double previsto = c;
            for (int j = 0; j < n; j++) {
                double[] u = new double[3];
                u[indiceVar(vars.charAt(j))] = 1;
                A[i][j] = e.f(u[0], u[1], u[2]) - c;
                previsto += A[i][j] * p[indiceVar(vars.charAt(j))];
            }
            double real = e.f(p[0], p[1], p[2]);
            if (Double.isNaN(real) || Double.isNaN(c) || Math.abs(real - previsto) > 1e-7 * Math.max(1, Math.abs(real))) {
                r.add("!" + t.get("eqOnlyLinear"));
                return;
            }
            A[i][n] = -c;
        }

        // eliminação de Gauss com pivô parcial
        int linha = 0;
        int[] colunaPivo = new int[m];
        java.util.Arrays.fill(colunaPivo, -1);
        for (int col = 0; col < n && linha < m; col++) {
            int melhor = linha;
            for (int i = linha + 1; i < m; i++) if (Math.abs(A[i][col]) > Math.abs(A[melhor][col])) melhor = i;
            if (Math.abs(A[melhor][col]) < EPS) continue;
            double[] tmp = A[linha]; A[linha] = A[melhor]; A[melhor] = tmp;
            for (int i = 0; i < m; i++) {
                if (i == linha) continue;
                double f = A[i][col] / A[linha][col];
                for (int k = col; k <= n; k++) A[i][k] -= f * A[linha][k];
            }
            colunaPivo[linha] = col;
            linha++;
        }
        // linha do tipo 0 = c (com c diferente de 0): impossível
        for (int i = linha; i < m; i++) {
            if (Math.abs(A[i][n]) > 1e-7) { r.add("!" + t.get("eqNone")); return; }
        }
        if (linha < n) { r.add("~" + t.get("eqInfinite")); return; }
        for (int i = 0; i < linha; i++) {
            int col = colunaPivo[i];
            r.add(vars.charAt(col) + " = " + numero(A[i][n] / A[i][col]));
        }
    }

    private static int indiceVar(char v) { return v == 'x' ? 0 : v == 'y' ? 1 : 2; }

    // ===================== ESCRITA DOS NÚMEROS =====================
    // valor com fração quando é simples: 1.5 -> "3/2 ≈ 1.5"
    private static String numero(double v) {
        v = arred(v);
        String fr = Calculadora.fracaoSimples(v);
        String dec = Calculadora.formatar(v);
        return fr != null ? fr + "   ≈ " + dec : dec;
    }

    private static String complexo(double re, double im) {
        String r = re == 0 ? "" : Calculadora.formatar(arred(re)) + (im < 0 ? " − " : " + ");
        String i = Calculadora.formatar(arred(Math.abs(im)));
        if (re == 0 && im < 0) r = "−";
        return r + ("1".equals(i) ? "" : i) + "i";
    }

    private static double limpar(double v) {
        if (Math.abs(v) < 1e-10) return 0;
        double r = Math.rint(v);
        return Math.abs(v - r) < 1e-10 ? r : v;
    }

    // tira o "lixo" de 15.º/16.º algarismo (0.30000000000000004 -> 0.3)
    private static double arred(double v) {
        if (v == 0 || Double.isNaN(v) || Double.isInfinite(v)) return v;
        return new java.math.BigDecimal(v).round(new java.math.MathContext(12)).doubleValue();
    }

    private static String indice(int n) {
        StringBuilder sb = new StringBuilder();
        for (char c : String.valueOf(n).toCharArray()) sb.append((char) ('₀' + (c - '0')));
        return sb.toString();
    }
}
