import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import javax.swing.*;

// Desenha uma conta "como no caderno", à maneira da NumWorks:
//   1/3      -> fração com o 1 em cima e o 3 em baixo
//   2^10     -> expoente pequeno e levantado
//   √(2)     -> sinal de raiz com o traço por cima
// Lê o mesmo texto que a Calculadora e nunca dá erro: o que faltar (ex.: "3/" a meio da escrita)
// aparece como uma caixinha vazia, e o que não conhecer fica escrito tal e qual.
public class Formula2D extends JComponent {

    private Caixa caixa;
    private String texto = "";
    private Font fonte = new Font(Plataforma.fonte("Segoe UI"), Font.PLAIN, 18);
    private int alinhamento = SwingConstants.LEFT;

    public Formula2D() {
        setOpaque(false);
    }

    public Formula2D(String texto, Font fonte, Color cor, int alinhamento) {
        this();
        this.alinhamento = alinhamento;
        setForeground(cor);
        setFont(fonte);
        setTexto(texto);
    }

    public void setTexto(String texto) {
        this.texto = texto == null ? "" : texto;
        refazer();
    }

    @Override
    public void setFont(Font f) {
        super.setFont(f);
        if (f != null) fonte = f;
        refazer();
    }

    public void setAlinhamento(int a) {
        alinhamento = a;
        repaint();
    }

    // true se o desenho for diferente do texto simples (tem frações, potências ou raízes)
    public static boolean temDesenho(String s) {
        return s != null && (s.contains("/") || s.contains("^") || s.contains("√") || s.contains("sqrt")
                || s.contains("raiz") || s.contains("÷") || s.contains("d/dx") || s.contains("int(")
                || s.contains("sum(") || s.contains("product(") || s.contains("root(") || s.contains("binomial(")
                || s.contains("floor(") || s.contains("ceil") || s.contains("log(") && (s.contains(";") || s.contains(",")));
    }

    private void refazer() {
        caixa = new Leitor(texto, fonte).ler();
        revalidate();
        repaint();
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(caixa.largura + 4, caixa.subida + caixa.descida + 6);
    }

    @Override
    public Dimension getMinimumSize() { return getPreferredSize(); }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setColor(getForeground());
        int x = alinhamento == SwingConstants.RIGHT ? getWidth() - caixa.largura - 2
              : alinhamento == SwingConstants.CENTER ? (getWidth() - caixa.largura) / 2 : 2;
        int livre = getHeight() - (caixa.subida + caixa.descida);
        caixa.desenhar(g2, x, livre / 2 + caixa.subida);
        g2.dispose();
    }

    // ===================== CAIXAS =====================
    // cada pedaço da conta sabe a largura, quanto sobe acima da linha de base e quanto desce
    abstract static class Caixa {
        int largura, subida, descida;
        abstract void desenhar(Graphics2D g, int x, int base);
    }

    static final Graphics2D MEDIDOR = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics();

    static class Texto extends Caixa {
        final String s;
        final Font f;
        Texto(String s, Font f) {
            this.s = s;
            this.f = f;
            FontMetrics fm = MEDIDOR.getFontMetrics(f);
            largura = fm.stringWidth(s);
            subida = fm.getAscent() - fm.getAscent() / 6;
            descida = fm.getDescent();
        }
        void desenhar(Graphics2D g, int x, int base) {
            g.setFont(f);
            g.drawString(s, x, base);
        }
    }

    // caixinha vazia, para o que ainda falta escrever (como na NumWorks)
    static class Vazio extends Caixa {
        Vazio(Font f) {
            FontMetrics fm = MEDIDOR.getFontMetrics(f);
            largura = Math.max(8, fm.getAscent() * 2 / 3);
            subida = fm.getAscent() * 3 / 4;
            descida = 2;
        }
        void desenhar(Graphics2D g, int x, int base) {
            Stroke s = g.getStroke();
            g.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[]{2, 2}, 0));
            g.draw(new Rectangle2D.Float(x + 1, base - subida + 1, largura - 2, subida + descida - 2));
            g.setStroke(s);
        }
    }

    static class Linha extends Caixa {
        final ArrayList<Caixa> partes = new ArrayList<>();
        void juntar(Caixa c) {
            partes.add(c);
            largura += c.largura;
            subida = Math.max(subida, c.subida);
            descida = Math.max(descida, c.descida);
        }
        void desenhar(Graphics2D g, int x, int base) {
            for (Caixa c : partes) {
                c.desenhar(g, x, base);
                x += c.largura;
            }
        }
    }

    static class Fracao extends Caixa {
        final Caixa num, den;
        final int eixo, folga = 3, margem = 3;
        Fracao(Caixa num, Caixa den, Font f) {
            this.num = num;
            this.den = den;
            eixo = MEDIDOR.getFontMetrics(f).getAscent() * 3 / 10;   // altura do traço (meio do "−")
            largura = Math.max(num.largura, den.largura) + 2 * margem + 4;
            subida = eixo + folga + num.descida + num.subida;
            descida = -eixo + folga + den.subida + den.descida;
        }
        void desenhar(Graphics2D g, int x, int base) {
            int y = base - eixo;
            num.desenhar(g, x + (largura - num.largura) / 2, y - folga - num.descida);
            den.desenhar(g, x + (largura - den.largura) / 2, y + folga + den.subida + 1);
            Stroke s = g.getStroke();
            g.setStroke(new BasicStroke(1.4f));
            g.draw(new Line2D.Float(x + 2, y, x + largura - 2, y));
            g.setStroke(s);
        }
    }

    static class Potencia extends Caixa {
        final Caixa base, expoente;
        final int levantar;
        Potencia(Caixa base, Caixa expoente) {
            this.base = base;
            this.expoente = expoente;
            // o fundo do expoente fica sempre acima do meio da base (8^(1/3) não parece "8 e 1/3")
            levantar = Math.max(base.subida / 2, Math.max(base.subida - expoente.subida / 2, expoente.descida + base.subida * 2 / 5));
            largura = base.largura + expoente.largura + 1;
            subida = Math.max(base.subida, levantar + expoente.subida);
            descida = Math.max(base.descida, expoente.descida - levantar);
        }
        void desenhar(Graphics2D g, int x, int b) {
            base.desenhar(g, x, b);
            expoente.desenhar(g, x + base.largura + 1, b - levantar);
        }
    }

    static class Raiz extends Caixa {
        final Caixa dentro;
        final int gancho;
        Raiz(Caixa dentro) {
            this.dentro = dentro;
            gancho = Math.max(9, (dentro.subida + dentro.descida) / 3 + 5);
            largura = gancho + dentro.largura + 4;
            subida = dentro.subida + 4;
            descida = dentro.descida + 1;
        }
        void desenhar(Graphics2D g, int x, int base) {
            int topo = base - subida + 1, fundo = base + descida - 1;
            Path2D p = new Path2D.Float();
            p.moveTo(x + 1, base - (subida + descida) * 0.35f + descida);
            p.lineTo(x + gancho * 0.35f, base - (subida + descida) * 0.45f + descida);
            p.lineTo(x + gancho * 0.6f, fundo);
            p.lineTo(x + gancho, topo);
            p.lineTo(x + largura - 1, topo);
            Stroke s = g.getStroke();
            g.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(p);
            g.setStroke(s);
            dentro.desenhar(g, x + gancho + 2, base);
        }
    }

    // parênteses que crescem com o que têm dentro (ex.: à volta de uma fração)
    static class Parenteses extends Caixa {
        final Caixa dentro;
        final boolean fecha;
        final int lado;
        Parenteses(Caixa dentro, boolean fecha, Font f) {
            this.dentro = dentro;
            this.fecha = fecha;
            FontMetrics fm = MEDIDOR.getFontMetrics(f);
            int h = Math.max(dentro.subida + dentro.descida, fm.getAscent());
            lado = Math.max(5, Math.min(10, h / 5 + 3));
            largura = 2 * lado + dentro.largura + 2;
            subida = Math.max(dentro.subida, fm.getAscent() * 4 / 5) + 1;
            descida = Math.max(dentro.descida, fm.getDescent()) + 1;
        }
        void desenhar(Graphics2D g, int x, int base) {
            int topo = base - subida, h = subida + descida;
            Stroke s = g.getStroke();
            g.setStroke(new BasicStroke(1.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(new Arc2D.Float(x + 2, topo, (lado - 2) * 2, h, 105, 150, Arc2D.OPEN));
            if (fecha) {
                int xd = x + largura - (lado - 2) * 2 - 2;
                g.draw(new Arc2D.Float(xd, topo, (lado - 2) * 2, h, -75, 150, Arc2D.OPEN));
            }
            g.setStroke(s);
            dentro.desenhar(g, x + lado + 1, base);
        }
    }

    // d/dx(f)|x=a: a barra cresce com a conta e o "x=a" fica pequeno, em baixo (como na NumWorks)
    static class Avaliada extends Caixa {
        final Caixa corpo, indice;
        final int baixar;
        Avaliada(Caixa corpo, Caixa indice) {
            this.corpo = corpo;
            this.indice = indice;
            baixar = corpo.descida + indice.subida / 2;
            largura = corpo.largura + 6 + indice.largura;
            subida = corpo.subida;
            descida = Math.max(corpo.descida, baixar + indice.descida);
        }
        void desenhar(Graphics2D g, int x, int base) {
            corpo.desenhar(g, x, base);
            int xb = x + corpo.largura + 3;
            Stroke st = g.getStroke();
            g.setStroke(new BasicStroke(1.3f));
            g.draw(new Line2D.Float(xb, base - corpo.subida, xb, base + corpo.descida + 2));
            g.setStroke(st);
            indice.desenhar(g, xb + 3, base + baixar);
        }
    }

    // ∫ com os limites, Σ e Π com "n=a" em baixo e o fim em cima (como na NumWorks)
    static class Operador extends Caixa {
        final Texto simbolo;
        final Caixa cima, baixo, corpo;
        final boolean integral;
        final int larguraOp, folga = 2;
        Operador(String simb, Caixa cima, Caixa baixo, Caixa corpo, Font f) {
            integral = simb.equals("∫");
            this.cima = cima;
            this.baixo = baixo;
            this.corpo = corpo;
            float tam = f.getSize2D() * (integral ? 1.7f : 1.45f);
            simbolo = new Texto(simb, f.deriveFont(tam));
            if (integral) {
                larguraOp = simbolo.largura + Math.max(cima.largura, baixo.largura) + 3;
                subida = Math.max(corpo.subida, simbolo.subida + cima.subida / 2);
                descida = Math.max(corpo.descida, simbolo.descida + baixo.descida + baixo.subida / 2);
            } else {
                larguraOp = Math.max(simbolo.largura, Math.max(cima.largura, baixo.largura)) + 4;
                subida = Math.max(corpo.subida, simbolo.subida + folga + cima.subida + cima.descida);
                descida = Math.max(corpo.descida, simbolo.descida + folga + baixo.subida + baixo.descida);
            }
            largura = larguraOp + corpo.largura + 2;
        }
        void desenhar(Graphics2D g, int x, int base) {
            int eixo = simbolo.subida / 3;            // o símbolo fica centrado na conta
            int bs = base + eixo;
            if (integral) {
                simbolo.desenhar(g, x, bs);
                int xl = x + simbolo.largura;
                cima.desenhar(g, xl, bs - simbolo.subida + cima.subida / 2);
                baixo.desenhar(g, xl - 3, bs + simbolo.descida + baixo.subida / 2);
            } else {
                simbolo.desenhar(g, x + (larguraOp - simbolo.largura) / 2, bs);
                cima.desenhar(g, x + (larguraOp - cima.largura) / 2, bs - simbolo.subida - folga - cima.descida);
                baixo.desenhar(g, x + (larguraOp - baixo.largura) / 2, bs + simbolo.descida + folga + baixo.subida);
            }
            corpo.desenhar(g, x + larguraOp + 2, base);
        }
    }

    // raiz de índice n: o n pequeno em cima do "gancho"
    static class RaizN extends Caixa {
        final Raiz raiz;
        final Caixa indice;
        final int recuo;
        RaizN(Caixa dentro, Caixa indice) {
            raiz = new Raiz(dentro);
            this.indice = indice;
            recuo = Math.max(0, indice.largura - raiz.gancho / 2);
            largura = recuo + raiz.largura;
            subida = Math.max(raiz.subida, (raiz.subida + raiz.descida) * 2 / 5 + indice.subida + indice.descida - raiz.descida);
            descida = raiz.descida;
        }
        void desenhar(Graphics2D g, int x, int base) {
            raiz.desenhar(g, x + recuo, base);
            int yb = base + raiz.descida - (raiz.subida + raiz.descida) * 2 / 5 - indice.descida;
            indice.desenhar(g, x + recuo + raiz.gancho / 2 - indice.largura, yb);
        }
    }

    // índice em baixo (a base do logaritmo)
    static class Baixo extends Caixa {
        final Caixa c;
        final int baixar;
        Baixo(Caixa c) {
            this.c = c;
            baixar = c.subida / 2 + 1;
            largura = c.largura + 1;
            subida = Math.max(0, c.subida - baixar);
            descida = baixar + c.descida;
        }
        void desenhar(Graphics2D g, int x, int base) { c.desenhar(g, x, base + baixar); }
    }

    // binomial(n,k): n em cima de k, sem traço, dentro de parênteses
    static class Pilha extends Caixa {
        final Caixa cima, baixo;
        final int eixo, folga = 2;
        Pilha(Caixa cima, Caixa baixo, Font f) {
            this.cima = cima;
            this.baixo = baixo;
            eixo = MEDIDOR.getFontMetrics(f).getAscent() * 3 / 10;
            largura = Math.max(cima.largura, baixo.largura) + 4;
            subida = eixo + folga + cima.descida + cima.subida;
            descida = -eixo + folga + baixo.subida + baixo.descida;
        }
        void desenhar(Graphics2D g, int x, int base) {
            int y = base - eixo;
            cima.desenhar(g, x + (largura - cima.largura) / 2, y - folga - cima.descida);
            baixo.desenhar(g, x + (largura - baixo.largura) / 2, y + folga + baixo.subida + 1);
        }
    }

    // ===================== LEITURA =====================
    // mesma ordem de contas que a Calculadora: + −, depois × ÷, depois sinal, depois ^, depois ! ²
    static final class Leitor {
        private final String s;
        private final Font f;
        private int i = 0;
        // cada "(" aberto: é de uma função com vários valores? (aí a vírgula separa, como na Calculadora)
        private final java.util.ArrayDeque<Boolean> pilha;
        // a ordem conta: o primeiro nome que servir é o escolhido (sinh antes de sin)
        private static final String[][] NOMES = {
            {"arcsin", "sin⁻¹"}, {"arccos", "cos⁻¹"}, {"arctan", "tan⁻¹"},
            {"arsinh", "sinh⁻¹"}, {"arcosh", "cosh⁻¹"}, {"artanh", "tanh⁻¹"},
            {"asinh", "sinh⁻¹"}, {"acosh", "cosh⁻¹"}, {"atanh", "tanh⁻¹"},
            {"asin", "sin⁻¹"}, {"acos", "cos⁻¹"}, {"atan", "tan⁻¹"},
            {"sinh", "sinh"}, {"senh", "sinh"}, {"cosh", "cosh"}, {"tanh", "tanh"}, {"tgh", "tanh"},
            {"sqrt", "√"}, {"raiz", "√"}, {"sin", "sin"}, {"sen", "sin"}, {"cos", "cos"},
            {"tan", "tan"}, {"tg", "tan"}, {"ln", "ln"}, {"log", "log"}, {"exp", "exp"}, {"abs", "abs"},
            {"int", "∫"}, {"sum", "Σ"}, {"product", "Π"}, {"root", "root"},
            {"binomial", "binomial"}, {"floor", "floor"}, {"ceiling", "ceil"}, {"ceil", "ceil"},
            {"gcd", "gcd"}, {"mdc", "mdc"}, {"lcm", "lcm"}, {"mmc", "mmc"}, {"rem", "rem"}, {"quo", "quo"},
            {"factor", "factor"}, {"frac", "frac"}, {"round", "round"}, {"permute", "permute"},
            {"randint", "randint"}, {"random", "random"},
            {"ans", "ans"}, {"pi", "π"}
        };
        private static final java.util.Set<String> VARIOS = java.util.Set.of(
            "∫", "Σ", "Π", "root", "binomial", "gcd", "mdc", "lcm", "mmc", "rem", "quo", "round", "permute",
            "randint", "random", "log");

        Leitor(String texto, Font f) {
            this(texto, f, new java.util.ArrayDeque<>());
        }

        private Leitor(String texto, Font f, java.util.ArrayDeque<Boolean> pilha) {
            this.s = texto.replace('×', '*').replace('·', '*').replace('÷', '/').replace('−', '-');
            this.f = f;
            this.pilha = pilha;
        }

        // leitor para um expoente ou índice: continua a saber em que parênteses está
        private Leitor filho(Font p) { return new Leitor(restoExpoente(), p, pilha.clone()); }

        private boolean separa() { return !pilha.isEmpty() && pilha.peek(); }

        private boolean ehSeparador(char c) { return c == ';' || (c == ',' && separa()); }

        Caixa ler() {
            Linha l = new Linha();
            if (s.trim().isEmpty()) { l.juntar(new Texto("", f)); return l; }
            l.juntar(soma());
            // o que sobrar (ex.: um ")" a mais) fica escrito
            while (i < s.length()) {
                l.juntar(new Texto(String.valueOf(s.charAt(i)), f));
                i++;
                if (i < s.length()) l.juntar(soma());
            }
            return l;
        }

        private char ver() {
            while (i < s.length() && s.charAt(i) == ' ') i++;
            return i < s.length() ? s.charAt(i) : '\0';
        }

        private Font menor() { return f.deriveFont(Math.max(9f, f.getSize2D() * 0.72f)); }

        private Caixa soma() {
            Linha l = new Linha();
            l.juntar(produto());
            while (true) {
                char c = ver();
                if (c == '+' || c == '-') {
                    i++;
                    l.juntar(new Texto(c == '+' ? " + " : " − ", f));
                    l.juntar(produto());
                } else {
                    return l;
                }
            }
        }

        // a/b: o que já está multiplicado à esquerda fica em cima (2x/3 -> 2x sobre 3)
        private Caixa produto() {
            Linha atual = new Linha();
            atual.juntar(sinal());
            while (true) {
                char c = ver();
                if (c == '*') {
                    i++;
                    atual.juntar(new Texto(" × ", f));
                    atual.juntar(sinal());
                } else if (c == '/') {
                    i++;
                    Caixa den = sinal();
                    Fracao fr = new Fracao(semParenteses(atual), semParenteses(den), f);
                    atual = new Linha();
                    atual.juntar(fr);
                } else if (comecaValor(c)) {
                    atual.juntar(potencia());                  // multiplicação sem sinal: 2x, 3(1+2)
                } else {
                    return atual;
                }
            }
        }

        private boolean comecaValor(char c) {
            if (ehSeparador(c)) return false;
            return c == '(' || Character.isLetterOrDigit(c) || c == '.' || c == ',' || c == 'π' || c == '√';
        }

        private Caixa sinal() {
            char c = ver();
            if (c == '-' || c == '+') {
                i++;
                Linha l = new Linha();
                l.juntar(new Texto(c == '-' ? "−" : "+", f));
                l.juntar(sinal());
                return l;
            }
            return potencia();
        }

        private Caixa potencia() {
            Caixa base = posfixo();
            if (ver() == '^') {
                i++;
                Caixa exp = filho(menor()).lerExpoente(this);
                return new Potencia(base, exp);
            }
            return base;
        }

        // o expoente lê-se com letra mais pequena, a partir da posição atual
        private String restoExpoente() { return s.substring(i); }

        private Caixa lerExpoente(Leitor pai) {
            Caixa c = semParenteses(sinal());
            pai.i += i;                                         // avança o leitor de fora o que foi lido
            return c;
        }

        private Caixa lerSoma(Leitor pai) {
            Caixa c = semParenteses(soma());
            pai.i += i;
            return c;
        }

        private Caixa posfixo() {
            Caixa c = primario();
            while (true) {
                char ch = ver();
                if (ch == '!') { i++; Linha l = new Linha(); l.juntar(c); l.juntar(new Texto("!", f)); c = l; }
                else if (ch == '²') { i++; c = new Potencia(c, new Texto("2", menor())); }
                else return c;
            }
        }

        private Caixa primario() {
            char c = ver();
            if (c == '\0' || c == ')' || "+*/^!²".indexOf(c) >= 0 || ehSeparador(c)) return new Vazio(f);   // falta escrever

            if (c == '(') {
                i++;
                pilha.push(false);
                Caixa dentro = soma();
                pilha.pop();
                boolean fecha = ver() == ')';
                if (fecha) i++;
                return new Parenteses(dentro, fecha, f);
            }
            if (Character.isDigit(c) || c == '.' || c == ',') {
                boolean sep = separa();
                int j = i;
                while (j < s.length() && (Character.isDigit(s.charAt(j)) || s.charAt(j) == '.' || (s.charAt(j) == ',' && !sep))) j++;
                // notação científica: 2E3
                if (j + 1 < s.length() && (s.charAt(j) == 'E' || s.charAt(j) == 'e')
                        && (Character.isDigit(s.charAt(j + 1)) || ((s.charAt(j + 1) == '-' || s.charAt(j + 1) == '+')
                            && j + 2 < s.length() && Character.isDigit(s.charAt(j + 2))))) {
                    j += 2;
                    while (j < s.length() && Character.isDigit(s.charAt(j))) j++;
                }
                String n = s.substring(i, j);
                i = j;
                return new Texto(n, f);
            }
            if (c == '√') {
                i++;
                return raiz();
            }
            if (c == 'π') { i++; return new Texto("π", f); }
            if (s.startsWith("d/dx", i)) {
                i += 4;
                return derivada();
            }
            if (Character.isLetter(c)) {
                String resto = s.substring(i).toLowerCase(java.util.Locale.ROOT);
                for (String[] nm : NOMES) {
                    if (!resto.startsWith(nm[0])) continue;
                    i += nm[0].length();
                    if (nm[1].equals("√")) return raiz();
                    if (nm[1].equals("ans") || nm[1].equals("π")) return new Texto(nm[1], f);
                    if (VARIOS.contains(nm[1]) || nm[1].equals("factor") || nm[1].equals("frac")
                            || nm[1].equals("floor") || nm[1].equals("ceil")) return varios(nm[1]);
                    // função: nome + (argumento)
                    Linha l = new Linha();
                    l.juntar(new Texto(nm[1], f));
                    if (ver() == '(') {
                        i++;
                        pilha.push(false);
                        Caixa arg = soma();
                        pilha.pop();
                        boolean fecha = ver() == ')';
                        if (fecha) i++;
                        if (nm[1].equals("abs")) {
                            // |x| como na calculadora
                            Linha a = new Linha();
                            a.juntar(new Texto("|", f));
                            a.juntar(arg);
                            a.juntar(new Texto(fecha ? "|" : "", f));
                            return a;
                        }
                        l.juntar(new Parenteses(arg, fecha, f));
                    } else {
                        l.juntar(new Parenteses(new Vazio(f), false, f));
                    }
                    return l;
                }
                // uma letra sozinha (x, y, z, e) ou algo desconhecido: fica escrito
                i++;
                return new Texto(String.valueOf(c), f.deriveFont(c == 'e' || c == 'x' || c == 'y' || c == 'z' ? Font.ITALIC : Font.PLAIN));
            }
            i++;
            return new Texto(String.valueOf(c), f);
        }

        // funções com vários valores: lê "(v1, v2, ...)" e desenha cada uma à sua maneira
        private Caixa varios(String nome) {
            java.util.List<Caixa> args = new java.util.ArrayList<>();
            boolean fecha = false;
            Font p = menor();
            boolean comVar = nome.equals("∫") || nome.equals("Σ") || nome.equals("Π");
            if (ver() == '(') {
                i++;
                pilha.push(VARIOS.contains(nome));
                int n = 0;
                while (true) {
                    // em ∫ Σ Π: a função em tamanho normal; a variável e os limites pequenos
                    if (comVar && n >= 1) args.add(filho(p).lerSoma(this));
                    else args.add(soma());
                    n++;
                    if (ehSeparador(ver())) { i++; continue; }
                    break;
                }
                pilha.pop();
                fecha = ver() == ')';
                if (fecha) i++;
            }
            while (args.size() < (comVar ? 4 : 1)) args.add(new Vazio(comVar && !args.isEmpty() ? p : f));
            if (comVar) {
                Caixa corpo = args.get(0), var = args.get(1), de = args.get(2), ate = args.get(3);
                if (nome.equals("∫")) {
                    Linha l = new Linha();
                    l.juntar(semParenteses(corpo));
                    l.juntar(new Texto(" d", f));
                    l.juntar(new Leitor(textoDe(var), f).ler());
                    return new Operador("∫", ate, de, l, f);
                }
                Linha baixo = new Linha();
                baixo.juntar(var);
                baixo.juntar(new Texto("=", p));
                baixo.juntar(de);
                return new Operador(nome, ate, baixo, corpo, f);
            }
            if (nome.equals("root") && args.size() == 2) return new RaizN(args.get(0), semParenteses(args.get(1)) instanceof Texto ? retexto(args.get(1), p) : args.get(1));
            if (nome.equals("log") && args.size() == 2) {
                // log com a base pequena em baixo: log₂(8)
                Linha l = new Linha();
                Caixa base = retexto(args.get(1), p);
                l.juntar(new Texto("log", f));
                l.juntar(new Baixo(base));
                l.juntar(new Parenteses(args.get(0), fecha, f));
                return l;
            }
            if (nome.equals("binomial") && args.size() == 2) return new Parenteses(new Pilha(args.get(0), args.get(1), f), fecha, f);
            if (nome.equals("floor") || nome.equals("ceil")) {
                boolean ch = nome.equals("floor");
                Linha l = new Linha();
                l.juntar(new Texto(ch ? "⌊" : "⌈", f));
                l.juntar(args.get(0));
                l.juntar(new Texto(!fecha ? "" : ch ? "⌋" : "⌉", f));
                return l;
            }
            // os outros: nome(v1, v2, ...)
            Linha dentro = new Linha();
            for (int k = 0; k < args.size(); k++) {
                if (k > 0) dentro.juntar(new Texto(", ", f));
                dentro.juntar(args.get(k));
            }
            Linha l = new Linha();
            l.juntar(new Texto(nome, f));
            l.juntar(new Parenteses(dentro, fecha, f));
            return l;
        }

        // o texto original de uma caixa simples (para voltar a desenhar a variável em tamanho normal)
        private static String textoDe(Caixa c) {
            c = semParenteses(c);
            return c instanceof Texto ? ((Texto) c).s : "x";
        }

        // número simples desenhado em letra pequena (índice da raiz, base do log)
        private static Caixa retexto(Caixa c, Font p) {
            Caixa s = semParenteses(c);
            if (s instanceof Texto) return new Texto(((Texto) s).s, p);
            return c;
        }

        // d/dx( f ) |x=a
        private Caixa derivada() {
            Linha l = new Linha();
            Linha dx = new Linha();
            dx.juntar(new Texto("d", f));
            dx.juntar(new Texto("x", f.deriveFont(Font.ITALIC)));
            l.juntar(new Fracao(new Texto("d", f), dx, f));
            if (ver() == '(') {
                i++;
                Caixa arg = soma();
                boolean fecha = ver() == ')';
                if (fecha) i++;
                l.juntar(new Parenteses(arg, fecha, f));
            } else {
                l.juntar(new Parenteses(new Vazio(f), false, f));
            }
            if (ver() == '|') {
                i++;
                Linha ind = new Linha();
                Font p = menor();
                if (ver() == 'x') { i++; ind.juntar(new Texto("x", p.deriveFont(Font.ITALIC))); }
                if (ver() == '=') { i++; ind.juntar(new Texto("=", p)); }
                ind.juntar(filho(p).lerExpoente(this));
                return new Avaliada(l, ind);
            }
            return l;
        }

        private Caixa raiz() {
            if (ver() == '(') {
                i++;
                Caixa dentro = soma();
                if (ver() == ')') i++;
                return new Raiz(dentro);
            }
            return new Raiz(posfixo());
        }

        // numa fração ou num expoente, os parênteses de agrupar não se desenham: (1+2)/3 -> 1+2 sobre 3
        private static Caixa semParenteses(Caixa c) {
            while (true) {
                if (c instanceof Parenteses && ((Parenteses) c).fecha) { c = ((Parenteses) c).dentro; continue; }
                if (c instanceof Linha && ((Linha) c).partes.size() == 1) { c = ((Linha) c).partes.get(0); continue; }
                return c;
            }
        }
    }
}
