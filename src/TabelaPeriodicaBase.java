import java.awt.*;
import java.awt.event.*;
import java.awt.geom.RoundRectangle2D;
import java.util.Map;
import javax.swing.*;

// Tabela periódica completa (118 elementos). Clica-se num elemento, ou usam-se as setas,
// e os detalhes aparecem no espaço vazio do meio da tabela.
public abstract class TabelaPeriodicaBase extends JComponent {

    abstract PainelCalculadora.Estilo estilo();

    // ===================== DADOS =====================
    // número atómico | símbolo | nome (inglês) | nome (português) | massa atómica ("[x]" = isótopo mais estável)
    private static final String DADOS =
        "1|H|Hydrogen|Hidrogénio|1.008;2|He|Helium|Hélio|4.0026;3|Li|Lithium|Lítio|6.94;4|Be|Beryllium|Berílio|9.0122;"
      + "5|B|Boron|Boro|10.81;6|C|Carbon|Carbono|12.011;7|N|Nitrogen|Azoto|14.007;8|O|Oxygen|Oxigénio|15.999;"
      + "9|F|Fluorine|Flúor|18.998;10|Ne|Neon|Néon|20.180;11|Na|Sodium|Sódio|22.990;12|Mg|Magnesium|Magnésio|24.305;"
      + "13|Al|Aluminium|Alumínio|26.982;14|Si|Silicon|Silício|28.085;15|P|Phosphorus|Fósforo|30.974;16|S|Sulfur|Enxofre|32.06;"
      + "17|Cl|Chlorine|Cloro|35.45;18|Ar|Argon|Árgon|39.948;19|K|Potassium|Potássio|39.098;20|Ca|Calcium|Cálcio|40.078;"
      + "21|Sc|Scandium|Escândio|44.956;22|Ti|Titanium|Titânio|47.867;23|V|Vanadium|Vanádio|50.942;24|Cr|Chromium|Crómio|51.996;"
      + "25|Mn|Manganese|Manganês|54.938;26|Fe|Iron|Ferro|55.845;27|Co|Cobalt|Cobalto|58.933;28|Ni|Nickel|Níquel|58.693;"
      + "29|Cu|Copper|Cobre|63.546;30|Zn|Zinc|Zinco|65.38;31|Ga|Gallium|Gálio|69.723;32|Ge|Germanium|Germânio|72.630;"
      + "33|As|Arsenic|Arsénio|74.922;34|Se|Selenium|Selénio|78.971;35|Br|Bromine|Bromo|79.904;36|Kr|Krypton|Crípton|83.798;"
      + "37|Rb|Rubidium|Rubídio|85.468;38|Sr|Strontium|Estrôncio|87.62;39|Y|Yttrium|Ítrio|88.906;40|Zr|Zirconium|Zircónio|91.224;"
      + "41|Nb|Niobium|Nióbio|92.906;42|Mo|Molybdenum|Molibdénio|95.95;43|Tc|Technetium|Tecnécio|[98];44|Ru|Ruthenium|Ruténio|101.07;"
      + "45|Rh|Rhodium|Ródio|102.91;46|Pd|Palladium|Paládio|106.42;47|Ag|Silver|Prata|107.87;48|Cd|Cadmium|Cádmio|112.41;"
      + "49|In|Indium|Índio|114.82;50|Sn|Tin|Estanho|118.71;51|Sb|Antimony|Antimónio|121.76;52|Te|Tellurium|Telúrio|127.60;"
      + "53|I|Iodine|Iodo|126.90;54|Xe|Xenon|Xénon|131.29;55|Cs|Caesium|Césio|132.91;56|Ba|Barium|Bário|137.33;"
      + "57|La|Lanthanum|Lantânio|138.91;58|Ce|Cerium|Cério|140.12;59|Pr|Praseodymium|Praseodímio|140.91;60|Nd|Neodymium|Neodímio|144.24;"
      + "61|Pm|Promethium|Promécio|[145];62|Sm|Samarium|Samário|150.36;63|Eu|Europium|Európio|151.96;64|Gd|Gadolinium|Gadolínio|157.25;"
      + "65|Tb|Terbium|Térbio|158.93;66|Dy|Dysprosium|Disprósio|162.50;67|Ho|Holmium|Hólmio|164.93;68|Er|Erbium|Érbio|167.26;"
      + "69|Tm|Thulium|Túlio|168.93;70|Yb|Ytterbium|Itérbio|173.05;71|Lu|Lutetium|Lutécio|174.97;72|Hf|Hafnium|Háfnio|178.49;"
      + "73|Ta|Tantalum|Tântalo|180.95;74|W|Tungsten|Tungsténio|183.84;75|Re|Rhenium|Rénio|186.21;76|Os|Osmium|Ósmio|190.23;"
      + "77|Ir|Iridium|Irídio|192.22;78|Pt|Platinum|Platina|195.08;79|Au|Gold|Ouro|196.97;80|Hg|Mercury|Mercúrio|200.59;"
      + "81|Tl|Thallium|Tálio|204.38;82|Pb|Lead|Chumbo|207.2;83|Bi|Bismuth|Bismuto|208.98;84|Po|Polonium|Polónio|[209];"
      + "85|At|Astatine|Ástato|[210];86|Rn|Radon|Rádon|[222];87|Fr|Francium|Frâncio|[223];88|Ra|Radium|Rádio|[226];"
      + "89|Ac|Actinium|Actínio|[227];90|Th|Thorium|Tório|232.04;91|Pa|Protactinium|Protactínio|231.04;92|U|Uranium|Urânio|238.03;"
      + "93|Np|Neptunium|Neptúnio|[237];94|Pu|Plutonium|Plutónio|[244];95|Am|Americium|Amerício|[243];96|Cm|Curium|Cúrio|[247];"
      + "97|Bk|Berkelium|Berquélio|[247];98|Cf|Californium|Califórnio|[251];99|Es|Einsteinium|Einsténio|[252];100|Fm|Fermium|Férmio|[257];"
      + "101|Md|Mendelevium|Mendelévio|[258];102|No|Nobelium|Nobélio|[259];103|Lr|Lawrencium|Laurêncio|[266];104|Rf|Rutherfordium|Rutherfórdio|[267];"
      + "105|Db|Dubnium|Dúbnio|[268];106|Sg|Seaborgium|Seabórgio|[269];107|Bh|Bohrium|Bóhrio|[270];108|Hs|Hassium|Hássio|[277];"
      + "109|Mt|Meitnerium|Meitnério|[278];110|Ds|Darmstadtium|Darmstácio|[281];111|Rg|Roentgenium|Roentgénio|[282];112|Cn|Copernicium|Copernício|[285];"
      + "113|Nh|Nihonium|Nihónio|[286];114|Fl|Flerovium|Fleróvio|[289];115|Mc|Moscovium|Moscóvio|[290];116|Lv|Livermorium|Livermório|[293];"
      + "117|Ts|Tennessine|Tenesso|[294];118|Og|Oganesson|Oganésson|[294]";

    static final int N = 118;
    static final String[] SIMBOLO = new String[N + 1], NOME_EN = new String[N + 1], NOME_PT = new String[N + 1], MASSA = new String[N + 1];
    static final int[] LINHA = new int[N + 1], COLUNA = new int[N + 1], CATEGORIA = new int[N + 1];
    static final int[] PERIODO = new int[N + 1], GRUPO = new int[N + 1];

    // categorias: 0 alcalinos, 1 alcalinoterrosos, 2 transição, 3 outros metais, 4 semimetais,
    // 5 não metais, 6 halogéneos, 7 gases nobres, 8 lantanídeos, 9 actinídeos, 10 desconhecidas
    static final Color[] CORES = {
        new Color(255, 120, 110), new Color(255, 190, 110), new Color(250, 214, 120), new Color(170, 200, 160),
        new Color(140, 205, 190), new Color(120, 190, 240), new Color(160, 170, 245), new Color(205, 150, 240),
        new Color(255, 165, 200), new Color(235, 140, 170), new Color(205, 205, 205)
    };

    static {
        for (String e : DADOS.split(";")) {
            String[] c = e.split("\\|");
            int z = Integer.parseInt(c[0]);
            SIMBOLO[z] = c[1];
            NOME_EN[z] = c[2];
            NOME_PT[z] = c[3];
            MASSA[z] = c[4];
        }
        for (int z = 1; z <= N; z++) {
            int[] p = posicao(z);
            LINHA[z] = p[0];
            COLUNA[z] = p[1];
            PERIODO[z] = p[2];
            GRUPO[z] = p[3];
            CATEGORIA[z] = categoria(z);
        }
    }

    // {linha no desenho, coluna no desenho, período, grupo (0 = lantanídeos/actinídeos)}
    private static int[] posicao(int z) {
        int[] inicio = {0, 1, 3, 11, 19, 37, 55, 87};
        int p = 1;
        while (p < 7 && z >= inicio[p + 1]) p++;
        int i = z - inicio[p];                  // posição dentro do período
        int g;
        if (p == 1) g = z == 1 ? 1 : 18;
        else if (p <= 3) g = i < 2 ? i + 1 : i + 11;
        else if (p <= 5) g = i + 1;
        else {
            if (i < 2) g = i + 1;
            else if (i < 17) return new int[]{p + 1, i, p, 0};       // 57-71 e 89-103: linhas de baixo (colunas 3 a 17)
            else g = i - 13;
        }
        return new int[]{p - 1, g - 1, p, g};
    }

    private static int categoria(int z) {
        if (z >= 57 && z <= 71) return 8;
        if (z >= 89 && z <= 103) return 9;
        if (z >= 109) return 10;
        switch (z) {
            case 3: case 11: case 19: case 37: case 55: case 87: return 0;
            case 4: case 12: case 20: case 38: case 56: case 88: return 1;
            case 5: case 14: case 32: case 33: case 51: case 52: return 4;
            case 1: case 6: case 7: case 8: case 15: case 16: case 34: return 5;
            case 9: case 17: case 35: case 53: case 85: return 6;
            case 2: case 10: case 18: case 36: case 54: case 86: return 7;
            case 13: case 31: case 49: case 50: case 81: case 82: case 83: case 84: return 3;
            default: return 2;
        }
    }

    // configuração eletrónica abreviada (cerne de gás nobre + orbitais por ordem de preenchimento)
    private static final String[] ORBITAIS = {"1s", "2s", "2p", "3s", "3p", "4s", "3d", "4p", "5s", "4d", "5p",
            "6s", "4f", "5d", "6p", "7s", "5f", "6d", "7p"};

    static String configuracao(int z) {
        String excecao = excecao(z);
        int[] nobres = {86, 54, 36, 18, 10, 2};
        String[] nomes = {"[Rn]", "[Xe]", "[Kr]", "[Ar]", "[Ne]", "[He]"};
        int cerne = 0;
        String prefixo = "";
        for (int i = 0; i < nobres.length; i++) {
            if (z > nobres[i]) { cerne = nobres[i]; prefixo = nomes[i] + " "; break; }
        }
        if (excecao != null) return prefixo + sobrescrito(excecao);

        StringBuilder sb = new StringBuilder(prefixo);
        int resto = z, contados = 0;
        for (String o : ORBITAIS) {
            if (resto == 0) break;
            int cap = switch (o.charAt(1)) { case 's' -> 2; case 'p' -> 6; case 'd' -> 10; default -> 14; };
            int n = Math.min(cap, resto);
            resto -= n;
            if (contados >= cerne) sb.append(o).append(n).append(' ');
            contados += n;
        }
        return sobrescrito(sb.toString().trim());
    }

    // elementos que fogem à regra de preenchimento (parte depois do cerne de gás nobre)
    private static String excecao(int z) {
        switch (z) {
            case 24: return "4s1 3d5";
            case 29: return "4s1 3d10";
            case 41: return "5s1 4d4";
            case 42: return "5s1 4d5";
            case 44: return "5s1 4d7";
            case 45: return "5s1 4d8";
            case 46: return "4d10";
            case 47: return "5s1 4d10";
            case 57: return "6s2 5d1";
            case 58: return "6s2 4f1 5d1";
            case 64: return "6s2 4f7 5d1";
            case 78: return "6s1 4f14 5d9";
            case 79: return "6s1 4f14 5d10";
            case 89: return "7s2 6d1";
            case 90: return "7s2 6d2";
            case 91: return "7s2 5f2 6d1";
            case 92: return "7s2 5f3 6d1";
            case 93: return "7s2 5f4 6d1";
            case 96: return "7s2 5f7 6d1";
            case 103: return "7s2 5f14 7p1";
            default: return null;
        }
    }

    // "3d10" -> "3d¹⁰" (só o número de eletrões, depois da letra do orbital)
    private static String sobrescrito(String s) {
        String sup = "⁰¹²³⁴⁵⁶⁷⁸⁹";
        StringBuilder r = new StringBuilder();
        for (String parte : s.split(" ")) {
            if (r.length() > 0) r.append(' ');
            if (parte.matches("\\d[spdf]\\d+")) {
                r.append(parte, 0, 2);
                for (char c : parte.substring(2).toCharArray()) r.append(sup.charAt(c - '0'));
            } else {
                r.append(parte);
            }
        }
        return r.toString();
    }

    // ===================== DESENHO E TECLADO =====================
    private int selecionado = 26;          // começa no ferro
    private Map<String, String> t;
    private boolean portugues = true;

    void setTextos(Map<String, String> textos, boolean portugues) {
        this.t = textos;
        this.portugues = portugues;
        repaint();
    }

    TabelaPeriodicaBase() {
        setFocusable(true);
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                requestFocusInWindow();
                int z = elementoEm(e.getX(), e.getY());
                if (z > 0) { selecionado = z; repaint(); }
            }
        });
        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                int dl = 0, dc = 0;
                switch (e.getKeyCode()) {
                    case KeyEvent.VK_LEFT: dc = -1; break;
                    case KeyEvent.VK_RIGHT: dc = 1; break;
                    case KeyEvent.VK_UP: dl = -1; break;
                    case KeyEvent.VK_DOWN: dl = 1; break;
                    default: return;
                }
                mover(dl, dc);
            }
        });
        addFocusListener(new FocusAdapter() {
            @Override public void focusGained(FocusEvent e) { repaint(); }
            @Override public void focusLost(FocusEvent e) { repaint(); }
        });
    }

    // anda pelas setas; salta as casas vazias até encontrar um elemento
    private void mover(int dl, int dc) {
        int l = LINHA[selecionado], c = COLUNA[selecionado];
        for (int passo = 1; passo < 18; passo++) {
            int nl = l + dl * passo, nc = c + dc * passo;
            if (nl < 0 || nl > 8 || nc < 0 || nc > 17) break;
            int z = elementoNaCasa(nl, nc);
            if (z == 0 && dl != 0) {
                // na vertical, procura o elemento mais próximo nessa linha
                for (int d = 1; d < 18 && z == 0; d++) {
                    z = elementoNaCasa(nl, nc - d);
                    if (z == 0) z = elementoNaCasa(nl, nc + d);
                }
            }
            if (z > 0) { selecionado = z; repaint(); return; }
        }
    }

    private static int elementoNaCasa(int l, int c) {
        for (int z = 1; z <= N; z++) if (LINHA[z] == l && COLUNA[z] == c) return z;
        return 0;
    }

    // tamanho das casas e margens, conforme o espaço disponível
    private int lado, ox, oy;

    private void medir() {
        int w = getWidth(), h = getHeight();
        lado = Math.max(16, Math.min((w - 4) / 18, (int) ((h - 4) / 10.6)));
        ox = (w - lado * 18) / 2;
        oy = 2;
    }

    private Rectangle casa(int z) {
        int l = LINHA[z], c = COLUNA[z];
        int y = oy + l * lado + (l >= 7 ? lado / 3 : 0);       // separa as linhas dos lantanídeos/actinídeos
        return new Rectangle(ox + c * lado, y, lado, lado);
    }

    private int elementoEm(int x, int y) {
        medir();
        for (int z = 1; z <= N; z++) if (casa(z).contains(x, y)) return z;
        return 0;
    }

    @Override
    protected void paintComponent(Graphics g) {
        PainelCalculadora.Estilo est = estilo();
        if (est.cartao == null || t == null) return;
        medir();
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        Font fZ = new Font(est.fonte, Font.PLAIN, Math.max(8, lado / 4));
        Font fS = new Font(est.fonte, Font.BOLD, Math.max(10, lado * 2 / 5));
        Color escuro = new Color(30, 30, 36);

        for (int z = 1; z <= N; z++) {
            Rectangle r = casa(z);
            boolean sel = z == selecionado;
            g2.setColor(CORES[CATEGORIA[z]]);
            g2.fill(new RoundRectangle2D.Float(r.x + 1, r.y + 1, r.width - 2, r.height - 2, 6, 6));
            if (sel) {
                g2.setColor(est.destaque);
                g2.setStroke(new BasicStroke(3f));
                g2.draw(new RoundRectangle2D.Float(r.x + 1, r.y + 1, r.width - 2, r.height - 2, 6, 6));
            }
            g2.setColor(escuro);
            g2.setFont(fZ);
            g2.drawString(String.valueOf(z), r.x + 4, r.y + g2.getFontMetrics().getAscent() + 1);
            g2.setFont(fS);
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(SIMBOLO[z], r.x + (r.width - fm.stringWidth(SIMBOLO[z])) / 2, r.y + r.height - fm.getDescent() - 2);
        }

        // marcas na casa do grupo 3 que remetem para as linhas de baixo
        g2.setFont(fZ);
        g2.setColor(misturar(est.texto, est.cartao, 0.4f));
        for (int[] m : new int[][]{{5, 8}, {6, 9}}) {
            int x = ox + 2 * lado, y = oy + m[0] * lado;
            g2.setColor(CORES[m[1]]);
            g2.fill(new RoundRectangle2D.Float(x + 1, y + 1, lado - 2, lado - 2, 6, 6));
            g2.setColor(escuro);
            String s = m[1] == 8 ? "57-71" : "89-103";
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(s, x + (lado - fm.stringWidth(s)) / 2, y + lado / 2 + fm.getAscent() / 2);
        }

        desenharDetalhes(g2, est);
        desenharLegenda(g2, est);

        if (isFocusOwner()) {
            g2.setColor(est.destaque);
            g2.setStroke(new BasicStroke(1.5f));
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
        }
        g2.dispose();
    }

    // quadro de detalhes no vazio entre os grupos 2 e 13 (linhas 1 a 3)
    private void desenharDetalhes(Graphics2D g2, PainelCalculadora.Estilo est) {
        int z = selecionado;
        int x = ox + 2 * lado + 4, y = oy + 4, w = lado * 10 - 8, h = lado * 3 - 8;
        g2.setColor(est.cartao);
        g2.fill(new RoundRectangle2D.Float(x, y, w, h, 12, 12));
        g2.setColor(CORES[CATEGORIA[z]]);
        g2.setStroke(new BasicStroke(2f));
        g2.draw(new RoundRectangle2D.Float(x, y, w, h, 12, 12));

        // símbolo grande à esquerda
        int q = h - 16;
        g2.fill(new RoundRectangle2D.Float(x + 8, y + 8, q, q, 10, 10));
        g2.setColor(new Color(30, 30, 36));
        g2.setFont(new Font(est.fonte, Font.PLAIN, Math.max(9, q / 6)));
        g2.drawString(String.valueOf(z), x + 14, y + 10 + g2.getFontMetrics().getAscent());
        g2.setFont(new Font(est.fonte, Font.BOLD, Math.max(14, q / 2)));
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(SIMBOLO[z], x + 8 + (q - fm.stringWidth(SIMBOLO[z])) / 2, y + 8 + q / 2 + fm.getAscent() / 2 - 4);

        // texto à direita
        int tx = x + q + 22, ty = y + 10;
        int tam = Math.max(9, Math.min(est.tamanho, (int) ((h - 14) / 6.8)));   // 5 linhas têm de caber no quadro
        g2.setColor(est.texto);
        g2.setFont(new Font(est.fonte, Font.BOLD, tam + 3));
        fm = g2.getFontMetrics();
        ty += fm.getAscent();
        g2.drawString(portugues ? NOME_PT[z] : NOME_EN[z], tx, ty);

        g2.setFont(new Font(est.fonte, Font.PLAIN, tam));
        fm = g2.getFontMetrics();
        String grupo = GRUPO[z] == 0 ? "3" : String.valueOf(GRUPO[z]);
        String[] linhas = {
            t.get("cat" + CATEGORIA[z]),
            t.get("tabMass") + ": " + MASSA[z] + " u",
            t.get("tabGroup") + " " + grupo + "  ·  " + t.get("tabPeriod") + " " + PERIODO[z],
            t.get("tabConfig") + ": " + configuracao(z)
        };
        int largura = x + w - tx - 8;
        for (String l : linhas) {
            ty += fm.getHeight();
            if (ty > y + h - 4) break;
            // linhas compridas (ex.: configuração do rádon) encolhem a letra para caberem no quadro
            Font f = g2.getFont();
            int tl = tam;
            while (g2.getFontMetrics().stringWidth(l) > largura && tl > 8) {
                g2.setFont(new Font(est.fonte, Font.PLAIN, --tl));
            }
            g2.drawString(l, tx, ty);
            g2.setFont(f);
        }
    }

    // legenda das cores por baixo da tabela
    private void desenharLegenda(Graphics2D g2, PainelCalculadora.Estilo est) {
        int y = oy + 9 * lado + lado / 3 + 12;
        if (y + 14 > getHeight()) return;
        g2.setFont(new Font(est.fonte, Font.PLAIN, Math.max(10, Math.min(13, lado / 3))));
        FontMetrics fm = g2.getFontMetrics();
        int x = ox, linha = fm.getHeight() + 4;
        for (int c = 0; c < CORES.length; c++) {
            String s = t.get("cat" + c);
            int largura = 16 + fm.stringWidth(s) + 16;
            if (x + largura > ox + lado * 18) { x = ox; y += linha; }
            if (y + fm.getHeight() > getHeight()) return;
            g2.setColor(CORES[c]);
            g2.fillRoundRect(x, y, 12, 12, 4, 4);
            g2.setColor(est.texto);
            g2.drawString(s, x + 16, y + 11);
            x += largura;
        }
    }

    private static Color misturar(Color a, Color b, float p) {
        return PainelCalculadora.misturar(a, b, p);
    }
}
