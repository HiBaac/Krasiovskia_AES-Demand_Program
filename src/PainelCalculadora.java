import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.util.ArrayList;
import java.util.Map;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;

// Calculadora da Unifild: ecrã de aplicações (Cálculo, Funções, Equações e Tabela periódica),
// pensado para se usar só com o teclado, como numa calculadora gráfica.
// As cores, o tipo de letra e os textos vêm da janela principal (ConversorSwing).
public class PainelCalculadora extends JPanel {

    // ===================== ESTILO (vem do tema da app) =====================
    public static final class Estilo {
        public Color fundo, cartao, borda, campo, campoBorda, texto, destaque, destaqueTexto, resultado;
        public String fonte = Plataforma.fonte("Segoe UI");
        public int tamanho = 16;
    }

    private Estilo est = new Estilo();
    private Map<String, String> t;                 // textos no idioma escolhido

    private final Calculadora motor = new Calculadora();
    private final CardLayout cartoes = new CardLayout();
    private final JPanel paginas = new JPanel(cartoes);
    private String paginaAtual = "apps";

    // ---------- ecrã das aplicações ----------
    private final AppIcone[] icones = new AppIcone[6];
    private Runnable abrirConversor;               // o conversor de demandas é da janela principal
    private int iconeSelecionado = 0;
    private JLabel lblTituloApps;

    // ---------- cabeçalhos das aplicações ----------
    private final ArrayList<JButton> botoesVoltar = new ArrayList<>();
    private final ArrayList<JLabel> titulosApps = new ArrayList<>();
    private final ArrayList<JLabel> dicas = new ArrayList<>();

    // ---------- cálculo ----------
    private JPanel listaContas;
    private JScrollPane scrollContas;
    private JTextField entradaCalculo;
    private Formula2D previsao;
    private JButton btnAngulo, btnLimparContas, btnHistCalculos;
    private final ArrayList<JButton> botoesHistorico = new ArrayList<>();   // "Histórico" no cabeçalho das Funções, Equações e Xénon
    private final ArrayList<String[]> contas = new ArrayList<>();   // {expressão, exato ou null, aproximado, erro? "1":"0"}
    private int posHistorico = -1;                                  // para as setas ↑↓

    // ---------- funções ----------
    // quantas funções forem precisas: f, g, h, p, q, r, ... (o botão "+" junta mais uma)
    private final ArrayList<JTextField> camposFuncao = new ArrayList<>();
    private JPopupMenu menuFerramentas;           // menu de ferramentas aberto (para a tecla de menu o fechar)
    private boolean teclaMenuEmBaixo;
    private final ArrayList<JLabel> nomesFuncao = new ArrayList<>();
    private final ArrayList<JLabel> derivadasFuncao = new ArrayList<>();     // f′(x) = ... por baixo de cada função
    private final ArrayList<JPanel> linhasFuncao = new ArrayList<>();
    private final JTextField[] ultimoCampoFuncao = new JTextField[1];        // onde escreve o teclado no ecrã
    private JPanel listaFuncoes;
    private JScrollPane scrollFuncoes;
    private Botao btnAdicionarFuncao;
    private Grafico grafico;
    private JTextField campoIrX;
    private JLabel lblValorY;                                       // = ... ao lado da caixa "x ="
    private Botao btnFuncaoY;                                       // escolhe a função para calcular o y
    private int funcaoY = -1;                                       // -1 = a do cursor (ou a primeira)
    private int ultimaCurvaCursor = -1;                             // para o "f(x) =" seguir a curva do cursor (↑ ↓ ou clique)
    private final JButton[] botoesCalculo = new JButton[4];      // zero, mínimo, máximo, interseção
    private static final Color[] CORES_FUNCOES = {
        new Color(232, 93, 4), new Color(37, 99, 235), new Color(22, 163, 74), new Color(147, 51, 234),
        new Color(219, 39, 119), new Color(13, 148, 136), new Color(202, 138, 4), new Color(220, 38, 38)};
    private static final String LETRAS_FUNCOES = "fghpqrsuvw";

    static Color corFuncao(int i) { return CORES_FUNCOES[i % CORES_FUNCOES.length]; }

    // f, g, h, p, q, r, s, u, v, w e depois f₁, g₁, ...
    static String nomeFuncao(int i) {
        String base = String.valueOf(LETRAS_FUNCOES.charAt(i % LETRAS_FUNCOES.length()));
        int volta = i / LETRAS_FUNCOES.length();
        if (volta == 0) return base;
        StringBuilder b = new StringBuilder(base);
        for (char c : String.valueOf(volta).toCharArray()) b.append((char) ('₀' + (c - '0')));
        return b.toString();
    }

    // ---------- equações ----------
    private final JTextField[] camposEquacao = new JTextField[3];
    private JButton btnResolver;
    private JPanel painelSolucoes;

    // ---------- tabela de valores (nas funções) ----------
    private final CardLayout cartoesFuncoes = new CardLayout();
    private JPanel vistasFuncoes;
    private Botao btnVerExpressoes, btnVerGrafico, btnVerTabela;
    private int vistaFuncoes = 0;                                   // 0 = expressões, 1 = gráfico, 2 = tabela
    private boolean vendoTabela = false;
    private JTable tabelaValores;
    private JScrollPane scrollValores;
    private ModeloValores modeloValores;
    private final ArrayList<Double> xsTabela = new ArrayList<>();
    private int funcaoTabela = 0;                                   // função mostrada na tabela (0 = f, 1 = g, ...)
    private final ArrayList<Botao> botoesFuncaoTabela = new ArrayList<>();
    private JPanel escolhaFuncaoTabela;

    // ---------- teclado no ecrã ----------
    private final ArrayList<JPanel> teclados = new ArrayList<>();
    private final ArrayList<JButton> botoesTeclado = new ArrayList<>();
    private boolean tecladoVisivel = false;

    // ---------- tabela periódica ----------
    private TabelaPeriodica tabela;

    public PainelCalculadora() {
        setOpaque(false);
        setLayout(new BorderLayout());
        paginas.setOpaque(false);
        paginas.add(construirApps(), "apps");
        paginas.add(construirCalculo(), "calc");
        paginas.add(comHistorico(construirFuncoes(), "func"), "func");
        paginas.add(comHistorico(construirEquacoes(), "eq"), "eq");
        paginas.add(construirTabela(), "tab");
        paginas.add(comHistorico(construirXenon(), "xe"), "xe");
        add(paginas, BorderLayout.CENTER);
        grafico.atualizar();

        // tecla de menu do teclado (ao lado do Alt Gr): abre a caixa de ferramentas (∫ Σ Π d/dx…),
        // como a tecla de ferramentas da NumWorks — no Cálculo, nas Funções e nas Equações
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(e -> {
            if (e.getKeyCode() != KeyEvent.VK_CONTEXT_MENU) return false;
            if (e.getID() == KeyEvent.KEY_RELEASED) { teclaMenuEmBaixo = false; return false; }
            if (e.getID() != KeyEvent.KEY_PRESSED) return false;
            // tecla presa: o Windows repete o "carregar" — só conta a primeira vez
            if (teclaMenuEmBaixo) return menuFerramentas != null;
            // com o menu aberto, a mesma tecla fecha-o (nunca abre um por cima do outro)
            if (menuFerramentas != null && menuFerramentas.isVisible()) {
                teclaMenuEmBaixo = true;
                menuFerramentas.setVisible(false);
                menuFerramentas = null;
                return true;
            }
            Component f = e.getComponent();
            if (!(f instanceof JTextField) || !isShowing()) return false;
            JTextField c = (JTextField) f;
            boolean daCalculadora = c == entradaCalculo || camposFuncao.contains(c)
                    || java.util.Arrays.asList(camposEquacao).contains(c);
            if (!daCalculadora) return false;
            teclaMenuEmBaixo = true;
            mostrarFerramentas(c, c);
            return true;
        });
    }

    // ===================== CHAMADO PELA JANELA PRINCIPAL =====================
    public void setTextos(Map<String, String> textos, boolean portugues) {
        this.t = textos;
        lblTituloApps.setText(textos.get("apps"));
        String[] nomes = {textos.get("appCalc"), textos.get("appFunc"), textos.get("appEq"), textos.get("appTab"),
                textos.get("appXenon"), textos.get("tabConverter")};
        for (int i = 0; i < icones.length; i++) icones[i].nome = nomes[i];
        for (int i = 0; i < titulosApps.size(); i++) titulosApps.get(i).setText(nomes[i]);
        for (JButton b : botoesVoltar) b.setText("‹  " + textos.get("apps"));
        dicas.get(0).setText(textos.get("calcHint"));
        dicas.get(1).setText(textos.get(vendoTabela ? "funcTableHint" : "funcHint"));
        dicas.get(2).setText(textos.get("eqHint"));
        dicas.get(3).setText(textos.get("tabHint"));
        dicas.get(4).setText(textos.get("xeHint"));
        lblXeAntes.setText(textos.get("xeBefore"));
        lblXeDepois.setText(textos.get("xeAfter"));
        lblXeHoras.setText(textos.get("xeHours"));
        nomesXe[0].setText(textos.get("xeNow"));
        nomesXe[1].setText(textos.get("xePeak"));
        nomesXe[2].setText(textos.get("xeEquil"));
        atualizarXenon();
        btnLimparContas.setText(textos.get("calcClear"));
        btnHistCalculos.setText(textos.get("calcHistory"));
        for (JButton b : botoesHistorico) b.setText(textos.get("calcHistory"));
        btnResolver.setText(textos.get("eqSolve"));
        for (JButton b : botoesTeclado) b.setText(textos.get("calcKeyboard"));
        btnVerExpressoes.setText(textos.getOrDefault("funcExpr", "Expressões"));
        btnVerGrafico.setText(textos.get("funcGraph"));
        btnVerTabela.setText(textos.get("funcTable"));
        btnAdicionarFuncao.setText("+  " + textos.getOrDefault("funcAdd", "Função"));
        String[] calc = {"funcZero", "funcMin", "funcMax", "funcInter"};
        for (int i = 0; i < 4; i++) botoesCalculo[i].setText(textos.get(calc[i]));
        grafico.atualizarBotaoIntersecao();
        atualizarListaContas();
        tabela.setTextos(textos, portugues);
        repaint();
    }

    public void aplicarEstilo(Estilo e) {
        this.est = e;
        aplicarEstiloEm(this);
        atualizarXenon();
        grafico.atualizar();                     // repõe o vermelho nas funções com erro
        atualizarPrevisao();
        estiloTabelaValores();
        marcarFuncaoTabela();
        atualizarListaContas();
        repaint();
    }

    // o ícone do conversor de demandas abre a secção da janela principal
    public void setAbrirConversor(Runnable r) {
        this.abrirConversor = r;
    }

    // volta ao ecrã das aplicações (ex.: ao sair do conversor)
    public void mostrarApps() {
        paginaAtual = "apps";
        cartoes.show(paginas, "apps");
        aoMostrar();
    }

    // quando se abre a secção da calculadora: põe o foco no sítio certo para o teclado funcionar logo
    public void aoMostrar() {
        SwingUtilities.invokeLater(this::focarPagina);
    }

    // ===================== AJUDANTES DE ESTILO =====================
    private void aplicarEstiloEm(Component c) {
        Font normal = new Font(est.fonte, Font.PLAIN, est.tamanho);
        Font negrito = new Font(est.fonte, Font.BOLD, est.tamanho);
        if (c instanceof Campo) {
            Campo f = (Campo) c;
            f.setBackground(est.campo);
            f.setForeground(est.texto);
            f.setCaretColor(est.texto);
            f.setSelectionColor(est.destaque);
            f.setSelectedTextColor(est.destaqueTexto);
            f.borda = est.campoBorda;
            f.foco = est.destaque;
            f.setFont(new Font(est.fonte, Font.PLAIN, est.tamanho + 2));
        } else if (c instanceof Botao) {
            Botao b = (Botao) c;
            b.setCursor(Cursor.getPredefinedCursor(b.isEnabled() ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
            Object tipo = b.getClientProperty("tecla");
            if ("numero".equals(tipo)) {
                b.setBackground(misturar(est.campo, est.texto, 0.10f));
                b.setForeground(est.texto);
            } else if ("ativo".equals(tipo)) {
                b.setBackground(est.destaque);
                b.setForeground(est.destaqueTexto);
            } else if (b.secundario) {
                b.setBackground(est.campo);
                b.setForeground(est.texto);
            } else {
                b.setBackground(est.destaque);
                b.setForeground(est.destaqueTexto);
            }
            b.setFont(b.getClientProperty("tecla") != null && !"ativo".equals(b.getClientProperty("tecla"))
                    ? new Font(est.fonte, Font.PLAIN, est.tamanho) : negrito);
            // símbolos que a letra escolhida não tem (ex.: ⌫ ou ∛ na Segoe UI): usa a letra do Java, que os tem
            if (b.getText() != null && b.getFont().canDisplayUpTo(b.getText()) != -1) {
                b.setFont(new Font(Font.DIALOG, b.getFont().getStyle(), b.getFont().getSize()));
            }
        } else if (c instanceof JLabel) {
            JLabel l = (JLabel) c;
            if (Boolean.TRUE.equals(l.getClientProperty("dica"))) {
                l.setForeground(misturar(est.texto, est.fundo, 0.4f));
                l.setFont(new Font(est.fonte, Font.PLAIN, Math.max(12, est.tamanho - 3)));
            } else if (Boolean.TRUE.equals(l.getClientProperty("titulo"))) {
                l.setForeground(est.texto);
                l.setFont(new Font(est.fonte, Font.BOLD, est.tamanho + 4));
            } else if (l.getClientProperty("corFuncao") == null) {
                l.setForeground(est.texto);
                l.setFont(normal);
            } else {
                l.setFont(negrito);
            }
        } else if (c instanceof JScrollPane && Boolean.TRUE.equals(((JScrollPane) c).getClientProperty("semBorda"))) {
            // lista das funções: transparente, sem moldura
        } else if (c instanceof JScrollPane) {
            JScrollPane s = (JScrollPane) c;
            s.getViewport().setBackground(est.cartao);
            s.setBackground(est.cartao);
            s.setBorder(BorderFactory.createLineBorder(est.borda));
        }
        if (c instanceof Container) {
            for (Component filho : ((Container) c).getComponents()) aplicarEstiloEm(filho);
        }
    }

    static Color misturar(Color a, Color b, float p) {
        return new Color(
                Math.round(a.getRed() * (1 - p) + b.getRed() * p),
                Math.round(a.getGreen() * (1 - p) + b.getGreen() * p),
                Math.round(a.getBlue() * (1 - p) + b.getBlue() * p));
    }

    // caixa de texto de cantos redondos
    static class Campo extends JTextField {
        Color borda = Color.GRAY, foco = Color.BLUE;

        Campo() {
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(getBackground());
            g2.fill(new RoundRectangle2D.Float(0.5f, 0.5f, getWidth() - 1, getHeight() - 1, 12, 12));
            boolean f = isFocusOwner();
            g2.setColor(f ? foco : borda);
            g2.setStroke(new BasicStroke(f ? 2f : 1f));
            g2.draw(new RoundRectangle2D.Float(1, 1, getWidth() - 2, getHeight() - 2, 12, 12));
            g2.dispose();
            super.paintComponent(g);
        }
    }

    // botão de cantos redondos
    static class Botao extends JButton {
        final boolean secundario;

        Botao(boolean secundario) {
            this.secundario = secundario;
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setRolloverEnabled(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color c = getBackground();
            if (!isEnabled()) c = new Color(c.getRed(), c.getGreen(), c.getBlue(), 110);     // desligado: mais apagado
            else if (getModel().isPressed()) c = misturar(c, Color.BLACK, 0.2f);
            else if (getModel().isRollover()) c = misturar(c, Color.WHITE, 0.15f);
            g2.setColor(c);
            g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 14, 14));
            g2.dispose();
            super.paintComponent(g);
        }
    }

    // triângulo de aviso (laranja) desenhado à mão
    static class IconeAviso implements Icon {
        @Override public int getIconWidth() { return 34; }
        @Override public int getIconHeight() { return 30; }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.translate(x, y);
            java.awt.geom.Path2D.Float tri = new java.awt.geom.Path2D.Float();
            tri.moveTo(17, 2); tri.lineTo(32, 28); tri.lineTo(2, 28); tri.closePath();
            g2.setColor(new Color(245, 158, 11));
            g2.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.fill(tri);
            g2.draw(tri);
            g2.setColor(new Color(30, 30, 34));
            g2.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.drawLine(17, 10, 17, 19);
            g2.fillOval(15, 22, 4, 4);
            g2.dispose();
        }
    }

    // cruz (apagar) desenhada à mão, na cor do texto do botão
    static class IconeCruz implements Icon {
        @Override public int getIconWidth() { return 12; }
        @Override public int getIconHeight() { return 12; }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(c.getForeground());
            g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.drawLine(x + 1, y + 1, x + 11, y + 11);
            g2.drawLine(x + 11, y + 1, x + 1, y + 11);
            g2.dispose();
        }
    }

    // ícone de teclado desenhado à mão, na cor do texto do botão
    static class IconeTeclado implements Icon {
        @Override public int getIconWidth() { return 20; }
        @Override public int getIconHeight() { return 14; }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(c.getForeground());
            g2.setStroke(new BasicStroke(1.4f));
            g2.draw(new RoundRectangle2D.Float(x + 0.7f, y + 0.7f, 18.6f, 12.6f, 4, 4));
            for (int fila = 0; fila < 2; fila++) {
                for (int col = 0; col < 5; col++) {
                    g2.fill(new Rectangle2D.Float(x + 3.2f + col * 3, y + 3.2f + fila * 3, 1.8f, 1.8f));
                }
            }
            g2.fill(new Rectangle2D.Float(x + 6, y + 9.2f, 8, 1.8f));      // barra de espaços
            g2.dispose();
        }
    }

    // ícones das teclas ⌫ (apagar), ◀ e ▶ (mover o cursor), na cor do texto da tecla
    static class IconeTecla implements Icon {
        final char tipo;
        IconeTecla(char tipo) { this.tipo = tipo; }
        @Override public int getIconWidth() { return tipo == '⌫' ? 22 : tipo == 'F' ? 14 : 12; }
        @Override public int getIconHeight() { return tipo == 'F' ? 20 : 14; }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(c.getForeground());
            if (tipo == 'F') {
                // fração: duas caixinhas, uma em cima da outra, com o traço no meio
                g2.setStroke(new BasicStroke(1.2f));
                g2.draw(new Rectangle2D.Float(x + 3, y + 1, 8, 6.5f));
                g2.draw(new Rectangle2D.Float(x + 3, y + 12.5f, 8, 6.5f));
                g2.setStroke(new BasicStroke(1.6f));
                g2.draw(new Line2D.Float(x + 0.5f, y + 10, x + 13.5f, y + 10));
            } else if (tipo == '⌫') {
                Path2D p = new Path2D.Float();
                p.moveTo(x + 6, y + 1);
                p.lineTo(x + 20, y + 1);
                p.lineTo(x + 20, y + 13);
                p.lineTo(x + 6, y + 13);
                p.lineTo(x + 1, y + 7);
                p.closePath();
                g2.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.draw(p);
                g2.draw(new Line2D.Float(x + 10, y + 4.5f, x + 15, y + 9.5f));
                g2.draw(new Line2D.Float(x + 15, y + 4.5f, x + 10, y + 9.5f));
            } else {
                Path2D p = new Path2D.Float();
                if (tipo == '◀') { p.moveTo(x + 10, y + 1); p.lineTo(x + 10, y + 13); p.lineTo(x + 2, y + 7); }
                else             { p.moveTo(x + 2, y + 1);  p.lineTo(x + 2, y + 13);  p.lineTo(x + 10, y + 7); }
                p.closePath();
                g2.fill(p);
            }
            g2.dispose();
        }
    }

    private JLabel dica() {
        JLabel l = new JLabel();
        l.putClientProperty("dica", Boolean.TRUE);
        dicas.add(l);
        return l;
    }

    // cabeçalho de cada aplicação: botão para voltar às aplicações + título
    private JPanel cabecalho() {
        JPanel p = new JPanel(new BorderLayout(14, 0));
        p.setOpaque(false);
        p.setBorder(BorderFactory.createEmptyBorder(0, 0, 12, 0));
        Botao voltar = new Botao(true);
        voltar.setFocusable(false);
        voltar.addActionListener(e -> mostrar("apps"));
        botoesVoltar.add(voltar);
        JLabel titulo = new JLabel();
        titulo.putClientProperty("titulo", Boolean.TRUE);
        titulosApps.add(titulo);
        p.add(voltar, BorderLayout.WEST);
        p.add(titulo, BorderLayout.CENTER);
        return p;
    }

    // página base: cabeçalho em cima, conteúdo ao centro; Esc volta às aplicações
    private JPanel pagina(JComponent conteudo, JComponent rodape) {
        return pagina(conteudo, rodape, null);
    }

    // com teclado: o botão "⌨ Teclado" no cabeçalho mostra/esconde o teclado por baixo do conteúdo
    private JPanel pagina(JComponent conteudo, JComponent rodape, JPanel teclado) {
        JPanel p = new JPanel(new BorderLayout(0, 10));
        p.setOpaque(false);
        p.setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));
        JPanel cab = cabecalho();
        p.add(cab, BorderLayout.NORTH);
        p.add(conteudo, BorderLayout.CENTER);
        if (teclado != null) {
            Botao b = new Botao(true);
            b.setFocusable(false);
            b.setIcon(new IconeTeclado());          // desenhado: o símbolo ⌨ não existe na Segoe UI
            b.setIconTextGap(8);
            b.addActionListener(e -> mostrarTeclado(!tecladoVisivel));
            botoesTeclado.add(b);
            cab.add(b, BorderLayout.EAST);
            teclado.setVisible(tecladoVisivel);
            teclados.add(teclado);
            JPanel sul = new JPanel(new BorderLayout(0, 10));
            sul.setOpaque(false);
            sul.add(teclado, BorderLayout.NORTH);
            if (rodape != null) sul.add(rodape, BorderLayout.CENTER);
            rodape = sul;
        }
        if (rodape != null) p.add(rodape, BorderLayout.SOUTH);
        p.registerKeyboardAction(e -> mostrar("apps"), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT);
        return p;
    }

    private void mostrar(String id) {
        // ao sair das Funções ou do Xénon guarda o que lá estava (se mudou desde a última vez)
        if ("func".equals(paginaAtual) && !"func".equals(id)) guardarFuncoes();
        if ("xe".equals(paginaAtual) && !"xe".equals(id)) guardarXenon();
        paginaAtual = id;
        cartoes.show(paginas, id);
        focarPagina();
    }

    private void focarPagina() {
        switch (paginaAtual) {
            case "calc": entradaCalculo.requestFocusInWindow(); break;
            case "func":
                if (vistaFuncoes == 0) (ultimoCampoFuncao[0] != null ? ultimoCampoFuncao[0] : camposFuncao.get(0)).requestFocusInWindow();
                else if (vistaFuncoes == 1) grafico.requestFocusInWindow();
                else selecionarLinhaEmBranco();
                break;
            case "eq":   camposEquacao[0].requestFocusInWindow(); break;
            case "tab":  tabela.requestFocusInWindow(); break;
            case "xe":   campoXeAntes.requestFocusInWindow(); break;
            default:     icones[iconeSelecionado].requestFocusInWindow(); break;
        }
    }

    // ===================== ECRÃ DAS APLICAÇÕES =====================
    private JPanel construirApps() {
        JPanel p = new JPanel(new BorderLayout(0, 18));
        p.setOpaque(false);
        p.setBorder(BorderFactory.createEmptyBorder(22, 30, 22, 30));

        lblTituloApps = new JLabel("", SwingConstants.CENTER);
        lblTituloApps.putClientProperty("titulo", Boolean.TRUE);
        p.add(lblTituloApps, BorderLayout.NORTH);

        // 6 aplicações em 2 filas de 3
        JPanel grelha = new JPanel(new GridLayout(2, 3, 22, 22));
        grelha.setOpaque(false);
        final int colunas = 3;
        for (int i = 0; i < icones.length; i++) {
            final int n = i;
            icones[i] = new AppIcone(i);
            icones[i].addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) { abrirApp(n); }
                @Override public void mouseEntered(MouseEvent e) { selecionarIcone(n); }
            });
            icones[i].addKeyListener(new KeyAdapter() {
                @Override
                public void keyPressed(KeyEvent e) {
                    int s = iconeSelecionado;
                    switch (e.getKeyCode()) {
                        case KeyEvent.VK_LEFT:  if (s % colunas > 0) s--; break;
                        case KeyEvent.VK_RIGHT: if (s % colunas < colunas - 1 && s + 1 < icones.length) s++; break;
                        case KeyEvent.VK_UP:    if (s >= colunas) s -= colunas; break;
                        case KeyEvent.VK_DOWN:  s = Math.min(s + colunas, icones.length - 1); break;
                        case KeyEvent.VK_ENTER:
                        case KeyEvent.VK_SPACE: abrirApp(iconeSelecionado); return;
                        default: return;
                    }
                    selecionarIcone(s);
                }
            });
            grelha.add(icones[i]);
        }
        p.add(grelha, BorderLayout.CENTER);
        return p;
    }

    private void abrirApp(int n) {
        String[] ids = {"calc", "func", "eq", "tab", "xe"};
        if (n < ids.length) mostrar(ids[n]);
        else if (abrirConversor != null) abrirConversor.run();
    }

    private void selecionarIcone(int n) {
        iconeSelecionado = n;
        icones[n].requestFocusInWindow();
        for (AppIcone a : icones) a.repaint();
    }

    // "botão" de cada aplicação, com um ícone desenhado à mão
    private class AppIcone extends JComponent {
        final int tipo;
        String nome = "";

        AppIcone(int tipo) {
            this.tipo = tipo;
            setFocusable(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addFocusListener(new FocusAdapter() {
                @Override public void focusGained(FocusEvent e) { repaint(); }
                @Override public void focusLost(FocusEvent e) { repaint(); }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            boolean sel = tipo == iconeSelecionado;

            g2.setColor(est.cartao);
            g2.fill(new RoundRectangle2D.Float(1, 1, w - 2, h - 2, 22, 22));
            g2.setColor(sel ? est.destaque : est.borda);
            g2.setStroke(new BasicStroke(sel ? 3f : 1f));
            g2.draw(new RoundRectangle2D.Float(1.5f, 1.5f, w - 3, h - 3, 22, 22));

            // ícone
            int lado = Math.min(w, h) / 2;
            int ix = (w - lado) / 2, iy = Math.max(10, (h - lado) / 2 - est.tamanho);
            desenharIcone(g2, ix, iy, lado);

            // nome: se não couber numa linha parte-se em duas (ex.: "Периодическая таблица"),
            // e se mesmo assim não couber a letra encolhe
            g2.setColor(sel ? est.destaque : est.texto);
            int margem = 16;
            String[] linhas = {nome};
            Font fonte = new Font(est.fonte, Font.BOLD, est.tamanho + 1);
            FontMetrics fm = g2.getFontMetrics(fonte);
            if (fm.stringWidth(nome) > w - margem && nome.contains(" ")) {
                int meio = nome.length() / 2, corte = -1;
                for (int d = 0; d < nome.length() && corte < 0; d++) {
                    if (meio - d >= 0 && nome.charAt(meio - d) == ' ') corte = meio - d;
                    else if (meio + d < nome.length() && nome.charAt(meio + d) == ' ') corte = meio + d;
                }
                linhas = new String[]{nome.substring(0, corte), nome.substring(corte + 1)};
            }
            int maior = 0;
            for (String l : linhas) maior = Math.max(maior, fm.stringWidth(l));
            while (maior > w - margem && fonte.getSize() > 9) {
                fonte = fonte.deriveFont((float) fonte.getSize() - 1);
                fm = g2.getFontMetrics(fonte);
                maior = 0;
                for (String l : linhas) maior = Math.max(maior, fm.stringWidth(l));
            }
            g2.setFont(fonte);
            int yTexto = iy + lado + fm.getAscent() + 10;
            for (String l : linhas) {
                g2.drawString(l, (w - fm.stringWidth(l)) / 2, yTexto);
                yTexto += fm.getHeight();
            }
            g2.dispose();
        }

        private void desenharIcone(Graphics2D g2, int x, int y, int l) {
            Color a = est.destaque, b = est.texto;
            g2.setStroke(new BasicStroke(Math.max(2f, l / 16f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            switch (tipo) {
                case 0: { // cálculo: + − × =
                    g2.setFont(new Font(est.fonte, Font.BOLD, l / 3));
                    FontMetrics fm = g2.getFontMetrics();
                    String[] s = {"+", "−", "×", "="};
                    for (int i = 0; i < 4; i++) {
                        int cx = x + (i % 2) * l / 2 + l / 4, cy = y + (i / 2) * l / 2 + l / 4;
                        g2.setColor(i == 3 ? a : b);
                        g2.drawString(s[i], cx - fm.stringWidth(s[i]) / 2, cy + fm.getAscent() / 2 - 2);
                    }
                    break;
                }
                case 1: { // funções: eixos e uma curva
                    g2.setColor(b);
                    g2.drawLine(x + l / 8, y + l * 7 / 8, x + l * 7 / 8, y + l * 7 / 8);
                    g2.drawLine(x + l / 8, y + l / 8, x + l / 8, y + l * 7 / 8);
                    g2.setColor(a);
                    Path2D c = new Path2D.Float();
                    c.moveTo(x + l / 8.0, y + l * 0.8);
                    c.curveTo(x + l * 0.45, y + l * 0.8, x + l * 0.5, y + l * 0.2, x + l * 0.88, y + l * 0.18);
                    g2.draw(c);
                    break;
                }
                case 2: { // equações: x = ?
                    g2.setColor(b);
                    g2.setFont(new Font(est.fonte, Font.BOLD | Font.ITALIC, l / 2));
                    FontMetrics fm = g2.getFontMetrics();
                    g2.drawString("x", x + l / 10, y + l / 2 + fm.getAscent() / 3);
                    g2.setColor(a);
                    g2.setFont(new Font(est.fonte, Font.BOLD, l / 2));
                    g2.drawString("=?", x + l / 10 + fm.stringWidth("x") + 4, y + l / 2 + fm.getAscent() / 3);
                    break;
                }
                case 4: { // xénon: "Xe" e a curva que sobe até ao pico e volta a descer
                    g2.setFont(new Font(est.fonte, Font.BOLD, l * 2 / 5));
                    FontMetrics fm = g2.getFontMetrics();
                    g2.setColor(b);
                    g2.drawString("Xe", x + l / 20, y + fm.getAscent() - l / 20);
                    g2.setColor(a);
                    Path2D c = new Path2D.Float();
                    c.moveTo(x + l * 0.05, y + l * 0.82);
                    c.curveTo(x + l * 0.35, y + l * 0.82, x + l * 0.4, y + l * 0.38, x + l * 0.58, y + l * 0.38);
                    c.curveTo(x + l * 0.76, y + l * 0.38, x + l * 0.8, y + l * 0.92, x + l * 0.95, y + l * 0.92);
                    g2.draw(c);
                    g2.setColor(b);
                    g2.drawLine(x + l / 20, y + l * 19 / 20, x + l * 19 / 20, y + l * 19 / 20);
                    break;
                }
                case 5: { // conversor de demandas: um raio (MWt -> MWe)
                    Path2D r = new Path2D.Float();
                    r.moveTo(x + l * 0.58, y + l * 0.04);
                    r.lineTo(x + l * 0.22, y + l * 0.56);
                    r.lineTo(x + l * 0.48, y + l * 0.56);
                    r.lineTo(x + l * 0.38, y + l * 0.96);
                    r.lineTo(x + l * 0.80, y + l * 0.40);
                    r.lineTo(x + l * 0.53, y + l * 0.40);
                    r.closePath();
                    g2.setColor(a);
                    g2.fill(r);
                    g2.setColor(b);
                    g2.draw(r);
                    break;
                }
                default: { // tabela periódica: blocos
                    int c = l / 6;
                    int[][] blocos = {{0, 0}, {5, 0}, {0, 1}, {1, 1}, {3, 1}, {4, 1}, {5, 1}, {0, 2}, {1, 2}, {2, 2}, {3, 2}, {4, 2}, {5, 2}};
                    for (int[] bl : blocos) {
                        g2.setColor(bl[0] == 5 ? a : bl[0] >= 3 ? misturar(a, b, 0.5f) : b);
                        g2.fill(new RoundRectangle2D.Float(x + bl[0] * c + 1, y + l / 5f + bl[1] * c + 1, c - 3, c - 3, 4, 4));
                    }
                    g2.setColor(misturar(b, est.cartao, 0.4f));
                    for (int i = 0; i < 4; i++) {
                        g2.fill(new RoundRectangle2D.Float(x + (1 + i) * c + 1, y + l / 5f + 3.4f * c, c - 3, c - 3, 4, 4));
                    }
                }
            }
        }
    }

    // ===================== CÁLCULO =====================
    // ===================== TECLADO NO ECRÃ =====================
    // como o teclado da NumWorks: funções à esquerda, números à direita. Escreve no campo onde
    // se estava a escrever; com texto selecionado, "sin" fica à volta dele: sin(texto).
    // cada tecla: {o que aparece, o que escreve}; as especiais começam por "#"
    private static final String[][] TECLAS_FUNCOES = {
        {"sin", "sin("}, {"cos", "cos("}, {"tan", "tan("}, {"ln", "ln("}, {"log", "log("}, {"eˣ", "e^("},
        {"sin⁻¹", "asin("}, {"cos⁻¹", "acos("}, {"tan⁻¹", "atan("}, {"√", "√("}, {"x²", "²"}, {"xʸ", "^"},
        {"π", "π"}, {"e", "e"}, {"(", "("}, {")", ")"}, {"▭/▭", "#fracao"}, {"|x|", "abs("}
    };
    private static final String[][] TECLAS_NUMEROS = {
        {"7", "7"}, {"8", "8"}, {"9", "9"}, {"⌫", "#apagar"}, {"C", "#limpar"},
        {"4", "4"}, {"5", "5"}, {"6", "6"}, {"×", "*"}, {"÷", "/"},
        {"1", "1"}, {"2", "2"}, {"3", "3"}, {"+", "+"}, {"−", "-"},
        {"0", "0"}, {".", "."}, {"×10ˣ", "*10^"}, {"ans", "ans"}, {"EXE", "#exe"}
    };

    // ultimaFila: 6 teclas próprias de cada aplicação (ex.: x, y, z, =)
    private JPanel criarTeclado(JTextField[] alvos, String[][] ultimaFila, Runnable exe) {
        final JTextField[] ultimo = {alvos[0]};
        for (JTextField c : alvos) {
            c.addFocusListener(new FocusAdapter() {
                @Override public void focusGained(FocusEvent e) { ultimo[0] = c; }
            });
        }
        return criarTecladoPara(ultimo, ultimaFila, exe);
    }

    // versão em que quem chama guarda o campo de destino (as funções têm campos que vão aparecendo)
    private JPanel criarTecladoPara(final JTextField[] ultimo, String[][] ultimaFila, Runnable exe) {
        JPanel funcoes = new JPanel(new GridLayout(4, 6, 5, 5));
        funcoes.setOpaque(false);
        for (String[] t : TECLAS_FUNCOES) funcoes.add(tecla(t, "funcao", ultimo, exe));
        for (String[] t : ultimaFila) funcoes.add(tecla(t, "funcao", ultimo, exe));

        JPanel numeros = new JPanel(new GridLayout(4, 5, 5, 5));
        numeros.setOpaque(false);
        for (String[] t : TECLAS_NUMEROS) numeros.add(tecla(t, "#exe".equals(t[1]) ? "ativo" : "numero", ultimo, exe));

        JPanel p = new JPanel(new GridLayout(1, 2, 14, 0));
        p.setOpaque(false);
        p.add(funcoes);
        p.add(numeros);
        return p;
    }

    private Botao tecla(String[] t, String tipo, JTextField[] ultimo, Runnable exe) {
        Botao b = new Botao(true);
        b.putClientProperty("tecla", tipo);
        // ⌫ ◀ ▶ não existem na letra do Windows: são desenhados
        if (t[0].equals("⌫") || t[0].equals("◀") || t[0].equals("▶")) b.setIcon(new IconeTecla(t[0].charAt(0)));
        else if (t[0].equals("▭/▭")) b.setIcon(new IconeTecla('F'));
        else b.setText(t[0]);
        b.setFocusable(false);
        b.setBorder(BorderFactory.createEmptyBorder(5, 2, 5, 2));
        b.addActionListener(e -> {
            JTextField c = ultimo[0];
            if (c == null) return;
            // tecla com modelo (ex.: d/dx): o "¦" marca onde fica o cursor e onde entra o texto selecionado
            if (t[1].startsWith("#modelo:")) {
                String modelo = t[1].substring(8);
                int marca = modelo.indexOf('¦');
                String sel = c.getSelectedText();
                String meio = sel == null ? "" : sel;
                int ini = c.getSelectionStart();
                c.replaceSelection(modelo.substring(0, marca) + meio + modelo.substring(marca + 1));
                // sem seleção o cursor fica dentro dos ( ); com seleção passa para o fim (ex.: para o valor de x=)
                c.setCaretPosition(meio.isEmpty() ? ini + marca : ini + modelo.length() - 1 + meio.length());
                c.requestFocusInWindow();
                return;
            }
            switch (t[1]) {
                case "#apagar":
                    if (c.getSelectedText() != null) c.replaceSelection("");
                    else if (c.getCaretPosition() > 0) {
                        int pos = c.getCaretPosition();
                        c.setText(c.getText().substring(0, pos - 1) + c.getText().substring(pos));
                        c.setCaretPosition(pos - 1);
                    }
                    break;
                case "#limpar": c.setText(""); break;
                case "#fracao": escreverFracao(c); break;
                case "#esq": c.setCaretPosition(Math.max(0, c.getCaretPosition() - 1)); break;
                case "#dir": c.setCaretPosition(Math.min(c.getText().length(), c.getCaretPosition() + 1)); break;
                case "#exe": c.requestFocusInWindow(); exe.run(); return;
                case "#ferramentas": mostrarFerramentas(b, c); return;
                default:
                    String sel = c.getSelectedText();
                    if (t[1].endsWith("(") && sel != null && !sel.isEmpty()) c.replaceSelection(t[1] + sel + ")");
                    else c.replaceSelection(t[1]);
            }
            c.requestFocusInWindow();
        });
        return b;
    }

    // caixa de ferramentas (como a tecla da NumWorks). Cada grupo: {chave do nome traduzido, símbolos};
    // cada linha: {chave do nome traduzido, sintaxe que se mostra, o que escreve}.
    // O "¦" marca onde fica o cursor (e onde entra o texto selecionado)
    private static final String[][][] FERRAMENTAS = {
        {{"tbG1", "∫ Σ Π d/dx"},
         {"tbInt", "int(f, x, a, b)", "int(¦,x,,)"}, {"tbSum", "sum(f, n, a, b)", "sum(¦,n,,)"},
         {"tbProd", "product(f, n, a, b)", "product(¦,n,,)"}, {"tbDer", "d/dx(f)|x=a", "d/dx(¦)|x="}},
        {{"tbG2", ""},
         {"tbGcd", "gcd(a, b)", "gcd(¦,)"}, {"tbLcm", "lcm(a, b)", "lcm(¦,)"}, {"tbFactor", "factor(n)", "factor(¦)"},
         {"tbRem", "rem(a, b)", "rem(¦,)"}, {"tbQuo", "quo(a, b)", "quo(¦,)"}},
        {{"tbG3", "⌊x⌋ ⌈x⌉"},
         {"tbFloor", "floor(x)", "floor(¦)"}, {"tbCeil", "ceil(x)", "ceil(¦)"}, {"tbRound", "round(x, n)", "round(¦,)"}, {"tbFrac", "frac(x)", "frac(¦)"}},
        {{"tbG4", "(n k)"},
         {"tbBinom", "binomial(n, k)", "binomial(¦,)"}, {"tbPerm", "permute(n, k)", "permute(¦,)"},
         {"tbRand", "random()", "random()¦"}, {"tbRandint", "randint(a, b)", "randint(¦,)"}},
        {{"tbG5", "logₐ ⁿ√"},
         {"tbLogA", "log(x, a)", "log(¦,)"}, {"tbRoot", "root(x, n)", "root(¦,)"},
         {"tbSinh", "sinh(x)", "sinh(¦)"}, {"tbCosh", "cosh(x)", "cosh(¦)"}, {"tbTanh", "tanh(x)", "tanh(¦)"},
         {"tbAsinh", "arsinh(x)", "arsinh(¦)"}, {"tbAcosh", "arcosh(x)", "arcosh(¦)"}, {"tbAtanh", "artanh(x)", "artanh(¦)"}}
    };

    private String nomeFerramenta(String chave) {
        String s = t == null ? null : t.get(chave);
        return s == null ? chave : s;
    }

    // menus (caixa de ferramentas e escolha da função) com as cores do tema da app:
    // fundo do cartão, texto do tema e a cor de destaque na opção escolhida
    private void temaMenus() {
        Color fundo = est.cartao, texto = est.texto;
        for (String k : new String[]{"MenuItem", "Menu"}) {
            UIManager.put(k + ".selectionBackground", est.destaque);
            UIManager.put(k + ".selectionForeground", est.destaqueTexto);
            UIManager.put(k + ".background", fundo);
            UIManager.put(k + ".foreground", texto);
            UIManager.put(k + ".acceleratorForeground", texto);
            UIManager.put(k + ".acceleratorSelectionForeground", est.destaqueTexto);
        }
        UIManager.put("PopupMenu.background", fundo);
        UIManager.put("PopupMenu.border", BorderFactory.createLineBorder(est.borda));
    }

    private JPopupMenu novoMenu() {
        temaMenus();
        JPopupMenu m = new JPopupMenu();
        m.setBackground(est.cartao);
        m.setBorder(BorderFactory.createLineBorder(est.borda));
        return m;
    }

    private <T extends JMenuItem> T itemTema(T item) {
        item.setOpaque(true);
        item.setBackground(est.cartao);
        item.setForeground(est.texto);
        item.setBorder(BorderFactory.createEmptyBorder(5, 8, 5, 8));
        if (item instanceof JMenu) {
            JPopupMenu p = ((JMenu) item).getPopupMenu();
            p.setBackground(est.cartao);
            p.setBorder(BorderFactory.createLineBorder(est.borda));
        }
        return item;
    }

    // tecla de ferramentas (∫Σ ou a tecla de menu do teclado): dentro da função de int(…), sum(…),
    // product(…) ou d/dx(…) pergunta primeiro se queres usar uma das funções já escritas (f, g, h…);
    // noutro sítio, ou se não houver funções, abre logo a caixa de ferramentas
    private void mostrarFerramentas(Component origem, JTextField c) {
        String[] arg = argumentoAberto(c.getText(), c.getCaretPosition());
        java.util.List<Integer> escritas = new java.util.ArrayList<>();
        if (arg != null) {
            for (int i = 0; i < camposFuncao.size(); i++) {
                JTextField f = camposFuncao.get(i);
                if (f != c && !f.getText().trim().isEmpty()) escritas.add(i);   // f não se usa dentro de f
            }
        }
        if (escritas.isEmpty()) { mostrarCaixaFerramentas(origem, c); return; }

        fecharMenuFerramentas();
        JPopupMenu menu = novoMenu();
        menuFerramentas = menu;
        Font fonte = new Font(est.fonte, Font.PLAIN, est.tamanho);
        JMenuItem titulo = itemTema(new JMenuItem(nomeFerramenta("tbUseFunc")));
        titulo.setFont(fonte.deriveFont(Font.BOLD));
        titulo.setEnabled(false);
        menu.add(titulo);
        for (int i : escritas) {
            String nome = nomeFuncao(i), chamada = nome + "(" + arg[1] + ")";
            JMenuItem item = itemTema(new JMenuItem(chamada + "   ·   " + nome + "(x) = " + camposFuncao.get(i).getText().trim()));
            item.setFont(fonte);
            item.setForeground(corFuncao(i));
            item.addActionListener(e -> {
                c.replaceSelection(chamada);
                c.requestFocusInWindow();
            });
            menu.add(item);
        }
        menu.addSeparator();
        JMenuItem caixa = itemTema(new JMenuItem("∫Σ   " + nomeFerramenta("tbOpenTools")));
        caixa.setFont(fonte);
        caixa.addActionListener(e -> SwingUtilities.invokeLater(() -> mostrarCaixaFerramentas(origem, c)));
        menu.add(caixa);
        menu.show(origem, 0, -menu.getPreferredSize().height);
    }

    // O cursor está dentro da função de int( sum( product( d/dx( ? Devolve {nome, variável} ou null.
    // Também conta dentro de outras funções lá dentro (int(sin(¦ …)); nos limites (depois da 1.ª vírgula) não.
    static String[] argumentoAberto(String txt, int cur) {
        int nivel = 0;
        boolean virgula = false;
        for (int k = Math.min(cur, txt.length()) - 1; k >= 0; k--) {
            char ch = txt.charAt(k);
            if (ch == ')') nivel++;
            else if (ch == ',' && nivel == 0) virgula = true;
            else if (ch == '(') {
                if (nivel > 0) { nivel--; continue; }
                String antes = txt.substring(0, k);
                String nome = null;
                for (String n : new String[]{"int", "sum", "product", "d/dx"}) if (antes.endsWith(n)) { nome = n; break; }
                if (nome != null) {
                    if (virgula) return null;
                    String variavel = nome.equals("sum") || nome.equals("product") ? "n" : "x";
                    int n2 = 0;
                    for (int j = cur; j < txt.length(); j++) {
                        char d = txt.charAt(j);
                        if (d == '(') n2++;
                        else if (d == ')') { if (n2-- == 0) break; }
                        else if (d == ',' && n2 == 0) {
                            String resto = txt.substring(j + 1).trim();
                            if (!resto.isEmpty() && Character.isLetter(resto.charAt(0))) variavel = String.valueOf(resto.charAt(0));
                            break;
                        }
                    }
                    return new String[]{nome, variavel};
                }
                virgula = false;            // outra função (sin, cos…): continua para fora
            }
        }
        return null;
    }

    private void fecharMenuFerramentas() {
        if (menuFerramentas != null) menuFerramentas.setVisible(false);
        menuFerramentas = null;
    }

    private void mostrarCaixaFerramentas(Component origem, JTextField c) {
        fecharMenuFerramentas();
        JPopupMenu menu = novoMenu();
        menuFerramentas = menu;
        Font fonte = new Font(est.fonte, Font.PLAIN, est.tamanho);
        for (String[][] grupo : FERRAMENTAS) {
            String simbolos = grupo[0][1];
            JMenu sub = itemTema(new JMenu(nomeFerramenta(grupo[0][0]) + (simbolos.isEmpty() ? "" : "   " + simbolos)));
            sub.setFont(fonte.deriveFont(Font.BOLD));
            for (int k = 1; k < grupo.length; k++) {
                String modelo = grupo[k][2];
                JMenuItem item = itemTema(new JMenuItem(nomeFerramenta(grupo[k][0]) + "   ·   " + grupo[k][1]));
                item.setFont(fonte);
                item.addActionListener(e -> {
                    int marca = modelo.indexOf('¦');
                    String sel = c.getSelectedText();
                    String antes = modelo.substring(0, marca), depois = modelo.substring(marca + 1);
                    String meio = sel == null ? "" : sel;
                    int ini = c.getSelectionStart();
                    c.replaceSelection(antes + meio + depois);
                    c.setCaretPosition(ini + antes.length() + meio.length());
                    c.requestFocusInWindow();
                });
                sub.add(item);
            }
            menu.add(sub);
        }
        menu.show(origem, 0, -menu.getPreferredSize().height);        // abre para cima, por cima do teclado
    }

    // tecla de fração, como na NumWorks:
    //  - com texto selecionado, ele fica em cima:            2+3  -> (2+3)/()
    //  - logo a seguir a um número ou a um ( ), ele sobe:    12   -> (12)/()
    //  - sem nada antes, abre uma fração vazia:                    -> ()/()
    // o cursor fica na caixa que falta preencher. Os parênteses não aparecem no desenho.
    private void escreverFracao(JTextField c) {
        String txt = c.getText();
        String sel = c.getSelectedText();
        if (sel != null && !sel.isEmpty()) {
            int ini = c.getSelectionStart();
            c.replaceSelection("(" + sel + ")/()");
            c.setCaretPosition(ini + sel.length() + 4);
            return;
        }
        int pos = c.getCaretPosition();
        int ini = pos;
        if (pos > 0 && txt.charAt(pos - 1) == ')') {
            // recua até ao "(" correspondente (e ao nome da função, se houver: sin(…))
            int nivel = 0;
            for (int k = pos - 1; k >= 0; k--) {
                char ch = txt.charAt(k);
                if (ch == ')') nivel++;
                else if (ch == '(' && --nivel == 0) { ini = k; break; }
            }
            while (ini > 0 && Character.isLetter(txt.charAt(ini - 1))) ini--;
        } else {
            while (ini > 0 && (Character.isDigit(txt.charAt(ini - 1)) || txt.charAt(ini - 1) == '.'
                    || txt.charAt(ini - 1) == 'π')) ini--;
        }
        if (ini < pos) {
            String numerador = txt.substring(ini, pos);
            c.setText(txt.substring(0, ini) + "(" + numerador + ")/()" + txt.substring(pos));
            c.setCaretPosition(ini + numerador.length() + 4);
        } else {
            c.setText(txt.substring(0, pos) + "()/()" + txt.substring(pos));
            c.setCaretPosition(pos + 1);
        }
    }

    private void mostrarTeclado(boolean ver) {
        tecladoVisivel = ver;
        for (JPanel t : teclados) t.setVisible(ver);
        for (JButton b : botoesTeclado) {
            b.putClientProperty("tecla", ver ? "ativo" : null);
            aplicarEstiloEm(b);
        }
        revalidate();
        repaint();
        focarPagina();
    }

    private JPanel construirCalculo() {
        listaContas = new JPanel();
        listaContas.setLayout(new BoxLayout(listaContas, BoxLayout.Y_AXIS));
        listaContas.setOpaque(false);

        JPanel envolvente = new JPanel(new BorderLayout());   // mantém as contas encostadas em baixo, como na calculadora
        envolvente.setOpaque(false);
        envolvente.add(listaContas, BorderLayout.SOUTH);

        scrollContas = new JScrollPane(envolvente);
        scrollContas.getVerticalScrollBar().setUnitIncrement(16);
        scrollContas.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);

        entradaCalculo = new Campo();
        entradaCalculo.addActionListener(e -> calcularEntrada());
        entradaCalculo.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_UP) { navegarHistorico(-1); e.consume(); }
                else if (e.getKeyCode() == KeyEvent.VK_DOWN) { navegarHistorico(1); e.consume(); }
            }
        });

        btnAngulo = new Botao(true);
        btnAngulo.setFocusable(false);
        btnAngulo.setText("rad");
        btnAngulo.addActionListener(e -> {
            motor.setGraus(!motor.isGraus());
            btnAngulo.setText(motor.isGraus() ? "deg" : "rad");
            entradaCalculo.requestFocusInWindow();
        });

        btnLimparContas = new Botao(true);
        btnLimparContas.setFocusable(false);
        btnLimparContas.addActionListener(e -> {
            contas.clear();
            posHistorico = -1;
            atualizarListaContas();
            entradaCalculo.requestFocusInWindow();
        });

        JPanel linha = new JPanel(new BorderLayout(8, 0));
        linha.setOpaque(false);
        linha.add(entradaCalculo, BorderLayout.CENTER);
        // histórico: os cálculos ficam guardados na base de dados e podem ir-se buscar mais tarde
        btnHistCalculos = new Botao(true);
        btnHistCalculos.setFocusable(false);
        btnHistCalculos.addActionListener(e -> abrirHistorico("calc"));

        JPanel botoes = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        botoes.setOpaque(false);
        botoes.add(btnAngulo);
        botoes.add(btnHistCalculos);
        botoes.add(btnLimparContas);
        linha.add(botoes, BorderLayout.EAST);

        // ecrã (contas + linha de escrever) em cima; o teclado, quando aberto, fica por baixo
        JPanel ecra = new JPanel(new BorderLayout(0, 10));
        ecra.setOpaque(false);
        ecra.add(scrollContas, BorderLayout.CENTER);
        // pré-visualização da conta "como no caderno" (frações, potências, raízes), enquanto se escreve
        previsao = new Formula2D();
        previsao.setVisible(false);
        entradaCalculo.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { atualizarPrevisao(); }
            public void removeUpdate(DocumentEvent e) { atualizarPrevisao(); }
            public void changedUpdate(DocumentEvent e) { atualizarPrevisao(); }
        });
        JPanel escrita = new JPanel(new BorderLayout(0, 6));
        escrita.setOpaque(false);
        escrita.add(previsao, BorderLayout.NORTH);
        escrita.add(linha, BorderLayout.CENTER);
        ecra.add(escrita, BorderLayout.SOUTH);

        JPanel teclado = criarTeclado(new JTextField[]{entradaCalculo},
                new String[][]{{"◀", "#esq"}, {"▶", "#dir"}, {"x⁻¹", "^(-1)"}, {"∫Σ", "#ferramentas"}, {"deriv", "#modelo:d/dx(¦)|x="}, {"³√", "^(1/3)"}},
                this::calcularEntrada);
        return pagina(ecra, dica(), teclado);
    }

    private void atualizarPrevisao() {
        String s = entradaCalculo.getText();
        boolean ver = Formula2D.temDesenho(s);
        previsao.setFont(new Font(est.fonte, Font.PLAIN, est.tamanho + 3));
        previsao.setForeground(est.texto);
        previsao.setTexto(ver ? s : "");
        if (previsao.isVisible() != ver) {
            previsao.setVisible(ver);
            previsao.getParent().revalidate();
        }
    }

    private void calcularEntrada() {
        String exp = entradaCalculo.getText().trim();
        if (exp.isEmpty()) return;
        try {
            Calculadora.Resultado r = motor.calcular(exp);
            contas.add(new String[]{exp, r.exato, r.aproximado, "0"});
            // guarda na base de dados sem atrasar o ecrã (só as contas que deram resultado)
            guardarNaBD("calc", exp, r.exato, r.aproximado, null);
        } catch (Calculadora.ErroSintaxe e) {
            contas.add(new String[]{exp, null, "syntax", "1"});
        } catch (Calculadora.ErroMatematico e) {
            contas.add(new String[]{exp, null, "math", "1"});
        }
        entradaCalculo.setText("");
        posHistorico = -1;
        atualizarListaContas();
    }

    // ===================== HISTÓRICO DE CÁLCULOS (base de dados) =====================
    // janela com os cálculos guardados: procurar, usar (volta para a caixa), apagar um ou apagar todos
    private void abrirHistorico(String app) {
        Window dono = SwingUtilities.getWindowAncestor(this);
        JDialog d = new JDialog(dono, t.get("calcHistTitle"), Dialog.ModalityType.APPLICATION_MODAL);
        Font normal = new Font(est.fonte, Font.PLAIN, est.tamanho);
        Font negrito = new Font(est.fonte, Font.BOLD, est.tamanho + 1);
        Font pequena = new Font(est.fonte, Font.PLAIN, Math.max(10, est.tamanho - 2));

        DefaultListModel<String[]> modelo = new DefaultListModel<>();
        JList<String[]> lista = new JList<>(modelo);
        lista.setBackground(est.cartao);
        lista.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        lista.setCellRenderer((l, v, i, sel, foco) -> {
            JPanel c = new JPanel(new BorderLayout(12, 2));
            c.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, est.borda),
                    BorderFactory.createEmptyBorder(8, 12, 8, 12)));
            c.setBackground(sel ? est.destaque : est.cartao);
            Color tx = sel ? est.destaqueTexto : est.texto;
            JLabel conta = new JLabel(v[1]);
            conta.setFont(negrito);
            conta.setForeground(tx);
            String res = v[2] != null ? v[2] + (v[3] != null && !v[3].equals(v[2]) ? "  ≈  " + v[3] : "") : v[3];
            JLabel resultado = new JLabel(res == null ? " " : "calc".equals(app) ? "= " + res : res);
            resultado.setFont(normal);
            resultado.setForeground(sel ? est.destaqueTexto : est.resultado);
            JLabel data = new JLabel(v[4] == null ? "" : v[4]);
            data.setFont(pequena);
            data.setForeground(sel ? est.destaqueTexto : misturar(est.texto, est.cartao, 0.45f));
            JPanel textos = new JPanel(new GridLayout(2, 1, 0, 2));
            textos.setOpaque(false);
            textos.add(conta);
            textos.add(resultado);
            c.add(textos, BorderLayout.CENTER);
            c.add(data, BorderLayout.EAST);
            return c;
        });

        Campo procurar = new Campo();
        aplicarEstiloEm(procurar);
        JLabel lblProcurar = new JLabel(t.get("calcHistSearch"));
        lblProcurar.setFont(negrito);
        lblProcurar.setForeground(est.texto);
        JLabel vazio = new JLabel(t.get("histEmpty"), SwingConstants.CENTER);
        vazio.setFont(normal);
        vazio.setForeground(misturar(est.texto, est.fundo, 0.4f));

        JScrollPane scroll = new JScrollPane(lista);
        scroll.setBorder(BorderFactory.createLineBorder(est.borda));
        scroll.getViewport().setBackground(est.cartao);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        CardLayout cartoes = new CardLayout();
        JPanel meio = new JPanel(cartoes);
        meio.setOpaque(false);
        meio.add(scroll, "lista");
        meio.add(vazio, "vazio");

        // quanto ocupa: este histórico, todos os históricos e o ficheiro da base de dados
        JLabel lblTamanho = new JLabel(" ");
        lblTamanho.setFont(pequena);
        lblTamanho.setForeground(misturar(est.texto, est.fundo, 0.35f));
        Runnable carregar = () -> {
            modelo.clear();
            for (String[] c : Database.getCalculos(app, procurar.getText())) modelo.addElement(c);
            if (!modelo.isEmpty()) lista.setSelectedIndex(0);
            cartoes.show(meio, modelo.isEmpty() ? "vazio" : "lista");
            long[] este = Database.tamanhoCalculos(app), todos = Database.tamanhoCalculos(null);
            long bd = Database.tamanhoBD();
            lblTamanho.setText(t.get("calcHistSize")
                    .replace("{0}", tamanho(este[1])).replace("{1}", String.valueOf(este[0]))
                    .replace("{2}", tamanho(todos[1])).replace("{3}", tamanho(bd)));
            // a base de dados passou dos 200 MB: o aviso fica a vermelho (convém limpar históricos)
            boolean grande = bd > LIMITE_BD;
            lblTamanho.setForeground(grande ? new Color(239, 68, 68) : misturar(est.texto, est.fundo, 0.35f));
            lblTamanho.setFont(grande ? pequena.deriveFont(Font.BOLD) : pequena);
        };
        procurar.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { carregar.run(); }
            public void removeUpdate(DocumentEvent e) { carregar.run(); }
            public void changedUpdate(DocumentEvent e) { carregar.run(); }
        });

        Runnable usar = () -> {
            String[] v = lista.getSelectedValue();
            if (v == null) return;
            d.dispose();
            usarRegisto(app, v);
        };
        Runnable apagar = () -> {
            String[] v = lista.getSelectedValue();
            if (v == null) return;
            int i = lista.getSelectedIndex();
            Database.apagarCalculo(Integer.parseInt(v[0]));
            carregar.run();
            if (!modelo.isEmpty()) lista.setSelectedIndex(Math.min(i, modelo.size() - 1));
        };
        lista.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { if (e.getClickCount() == 2) usar.run(); }
        });
        lista.addKeyListener(new KeyAdapter() {
            @Override public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER) usar.run();
                else if (e.getKeyCode() == KeyEvent.VK_DELETE) apagar.run();
            }
        });
        procurar.addActionListener(e -> usar.run());
        procurar.addKeyListener(new KeyAdapter() {
            @Override public void keyPressed(KeyEvent e) {
                int n = modelo.size();
                if (n == 0) return;
                if (e.getKeyCode() == KeyEvent.VK_DOWN) { lista.setSelectedIndex(Math.min(n - 1, lista.getSelectedIndex() + 1)); e.consume(); }
                else if (e.getKeyCode() == KeyEvent.VK_UP) { lista.setSelectedIndex(Math.max(0, lista.getSelectedIndex() - 1)); e.consume(); }
                lista.ensureIndexIsVisible(lista.getSelectedIndex());
            }
        });

        Botao btUsar = new Botao(false);
        btUsar.setText(t.get("calcHistUse"));
        btUsar.addActionListener(e -> usar.run());
        Botao btApagar = new Botao(true);
        btApagar.setText(t.get("histDeleteRow"));
        btApagar.addActionListener(e -> apagar.run());
        // apagar tudo pede confirmação: o 1.º clique muda o botão para vermelho, o 2.º apaga
        Botao btLimpar = new Botao(true);
        btLimpar.setText(t.get("histClear"));
        Timer desarmar = new Timer(4000, null);
        desarmar.setRepeats(false);
        btLimpar.addActionListener(e -> {
            if (!Boolean.TRUE.equals(btLimpar.getClientProperty("armado"))) {
                btLimpar.putClientProperty("armado", true);
                btLimpar.setText(t.get("histDelete") + "?");
                btLimpar.setBackground(new Color(220, 38, 38));
                btLimpar.setForeground(Color.WHITE);
                desarmar.restart();
                return;
            }
            Database.limparCalculos(app);
            btLimpar.putClientProperty("armado", false);
            btLimpar.setText(t.get("histClear"));
            aplicarEstiloEm(btLimpar);
            carregar.run();
        });
        desarmar.addActionListener(e -> {
            btLimpar.putClientProperty("armado", false);
            btLimpar.setText(t.get("histClear"));
            aplicarEstiloEm(btLimpar);
        });
        // apagar os históricos de TODAS as aplicações: pede confirmação com um aviso
        Botao btTodos = new Botao(true);
        btTodos.setText(t.get("calcHistClearAll"));
        btTodos.addActionListener(e -> {
            if (confirmarApagarTudo(d)) {
                Database.limparTodosCalculos();
                carregar.run();
            }
        });
        Botao btFechar = new Botao(true);
        btFechar.setText(t.get("cancel"));
        btFechar.addActionListener(e -> d.dispose());
        for (Botao b : new Botao[]{btUsar, btApagar, btLimpar, btTodos, btFechar}) {
            b.setFocusable(false);
            aplicarEstiloEm(b);
            b.setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
        }

        JPanel topo = new JPanel(new BorderLayout(10, 0));
        topo.setOpaque(false);
        topo.add(lblProcurar, BorderLayout.WEST);
        topo.add(procurar, BorderLayout.CENTER);
        JPanel esquerda = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        esquerda.setOpaque(false);
        esquerda.add(btApagar);
        esquerda.add(btLimpar);
        JPanel direita = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        direita.setOpaque(false);
        direita.add(btFechar);
        direita.add(btUsar);
        JPanel botoesRodape = new JPanel(new BorderLayout());
        botoesRodape.setOpaque(false);
        botoesRodape.add(esquerda, BorderLayout.WEST);
        botoesRodape.add(direita, BorderLayout.EAST);
        JPanel rodape = new JPanel(new BorderLayout(0, 8));
        rodape.setOpaque(false);
        // em cima: quanto ocupa; por baixo, à direita, "Apagar todos os históricos"
        JPanel linhaTodos = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        linhaTodos.setOpaque(false);
        linhaTodos.add(btTodos);
        JPanel linhaTamanho = new JPanel(new BorderLayout(0, 6));
        linhaTamanho.setOpaque(false);
        linhaTamanho.add(lblTamanho, BorderLayout.NORTH);
        linhaTamanho.add(linhaTodos, BorderLayout.CENTER);
        rodape.add(linhaTamanho, BorderLayout.NORTH);
        rodape.add(botoesRodape, BorderLayout.CENTER);

        JPanel raiz = new JPanel(new BorderLayout(0, 12));
        raiz.setBackground(est.fundo);
        raiz.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        raiz.add(topo, BorderLayout.NORTH);
        raiz.add(meio, BorderLayout.CENTER);
        raiz.add(rodape, BorderLayout.SOUTH);

        d.setContentPane(raiz);
        d.getRootPane().registerKeyboardAction(e -> d.dispose(), KeyStroke.getKeyStroke("ESCAPE"), JComponent.WHEN_IN_FOCUSED_WINDOW);
        carregar.run();
        btTodos.setForeground(new Color(239, 68, 68));
        d.setSize(780, 560);
        d.setLocationRelativeTo(dono);
        SwingUtilities.invokeLater(procurar::requestFocusInWindow);
        d.setVisible(true);
    }

    // aviso antes de apagar todos os históricos: "Cancelar" (por defeito) ou "Apagar tudo" (vermelho)
    private boolean confirmarApagarTudo(Window dono) {
        JDialog c = new JDialog(dono, t.get("calcHistClearAll"), Dialog.ModalityType.APPLICATION_MODAL);
        boolean[] sim = {false};
        JLabel icone = new JLabel(new IconeAviso());           // desenhado: a fonte do Windows não tem o ⚠
        icone.setVerticalAlignment(SwingConstants.TOP);
        JLabel titulo = new JLabel(t.get("calcHistClearAll"));
        titulo.setFont(new Font(est.fonte, Font.BOLD, est.tamanho + 3));
        titulo.setForeground(est.texto);
        JLabel msg = new JLabel("<html><div style='width:360px'>" + t.get("calcHistClearAllMsg") + "</div></html>");
        msg.setFont(new Font(est.fonte, Font.PLAIN, est.tamanho));
        msg.setForeground(misturar(est.texto, est.fundo, 0.15f));
        JPanel textos = new JPanel(new BorderLayout(0, 8));
        textos.setOpaque(false);
        textos.add(titulo, BorderLayout.NORTH);
        textos.add(msg, BorderLayout.CENTER);

        Botao cancelar = new Botao(true);
        cancelar.setText(t.get("cancel"));
        cancelar.addActionListener(e -> c.dispose());
        Botao apagar = new Botao(false);
        apagar.setText(t.get("calcHistClearAllOk"));
        apagar.addActionListener(e -> { sim[0] = true; c.dispose(); });
        for (Botao b : new Botao[]{cancelar, apagar}) {
            aplicarEstiloEm(b);
            b.setBorder(BorderFactory.createEmptyBorder(8, 18, 8, 18));
        }
        apagar.setBackground(new Color(220, 38, 38));
        apagar.setForeground(Color.WHITE);
        JPanel botoes = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        botoes.setOpaque(false);
        botoes.add(cancelar);
        botoes.add(apagar);

        JPanel raiz = new JPanel(new BorderLayout(16, 18));
        raiz.setBackground(est.cartao);
        raiz.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(est.borda),
                BorderFactory.createEmptyBorder(20, 20, 16, 20)));
        raiz.add(icone, BorderLayout.WEST);
        raiz.add(textos, BorderLayout.CENTER);
        raiz.add(botoes, BorderLayout.SOUTH);
        c.setContentPane(raiz);
        c.getRootPane().registerKeyboardAction(e -> c.dispose(), KeyStroke.getKeyStroke("ESCAPE"), JComponent.WHEN_IN_FOCUSED_WINDOW);
        c.getRootPane().setDefaultButton(cancelar);           // Enter = Cancelar (não apaga por engano)
        c.pack();
        c.setLocationRelativeTo(dono);
        c.setVisible(true);
        return sim[0];
    }

    private static final long LIMITE_BD = 200L * 1024 * 1024;     // 200 MB

    // bytes em B / KB / MB (como o Explorador do Windows: 1 KB = 1024 bytes)
    private static String tamanho(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format("%.1f KB", bytes / 1024.0);
        return String.format("%.2f MB", bytes / (1024.0 * 1024));
    }

    // põe o botão "Histórico" no cabeçalho de uma página (à esquerda do "Teclado", se houver)
    private JPanel comHistorico(JPanel pagina, String app) {
        JPanel cab = (JPanel) ((BorderLayout) pagina.getLayout()).getLayoutComponent(BorderLayout.NORTH);
        Component leste = ((BorderLayout) cab.getLayout()).getLayoutComponent(BorderLayout.EAST);
        Botao b = new Botao(true);
        b.setFocusable(false);
        b.addActionListener(e -> {
            if ("func".equals(app)) guardarFuncoes();       // o que está escrito agora também fica no histórico
            if ("xe".equals(app)) guardarXenon();
            abrirHistorico(app);
        });
        botoesHistorico.add(b);
        JPanel direita = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        direita.setOpaque(false);
        direita.add(b);
        if (leste != null) { cab.remove(leste); direita.add(leste); }
        cab.add(direita, BorderLayout.EAST);
        return pagina;
    }

    // guarda na base de dados sem atrasar o ecrã; uma gravação de cada vez, pela ordem
    private static final java.util.concurrent.ExecutorService GRAVAR = java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
        Thread th = new Thread(r, "guardar-calculos");
        th.setDaemon(true);
        return th;
    });

    private void guardarNaBD(String app, String expressao, String exato, String aproximado, String dados) {
        GRAVAR.execute(() -> {
            // não guarda duas vezes seguidas a mesma coisa (ex.: abrir o gráfico várias vezes)
            if (dados != null && dados.equals(Database.ultimosDados(app))) return;
            Database.guardarCalculo(app, expressao, exato, aproximado, dados);
        });
    }

    // Funções: guarda o texto de todas as caixas (por ordem, para f, g, h… manterem o nome)
    private void guardarFuncoes() {
        ArrayList<String> textos = new ArrayList<>();
        for (JTextField c : camposFuncao) textos.add(c.getText().trim());
        while (!textos.isEmpty() && textos.get(textos.size() - 1).isEmpty()) textos.remove(textos.size() - 1);
        if (textos.isEmpty()) return;
        StringBuilder mostrar = new StringBuilder();
        for (int i = 0; i < textos.size(); i++) {
            if (textos.get(i).isEmpty()) continue;
            if (mostrar.length() > 0) mostrar.append("   ·   ");
            mostrar.append(nomeFuncao(i)).append("(x) = ").append(textos.get(i));
        }
        guardarNaBD("func", mostrar.toString(), null, null, String.join("\n", textos));
    }

    // Equações: guarda as equações e as soluções (só se resolveu sem erro)
    private void guardarEquacoes(ArrayList<String> linhas) {
        ArrayList<String> eqs = new ArrayList<>();
        for (String s : textosEquacoes()) eqs.add(s.trim());
        if (eqs.stream().allMatch(String::isEmpty)) return;
        ArrayList<String> sol = new ArrayList<>();
        for (String l : linhas) {
            if (l.startsWith("!")) return;
            if (!l.startsWith("~")) sol.add(l);
        }
        if (sol.isEmpty()) return;
        String mostrar = String.join("   ;   ", eqs.stream().filter(x -> !x.isEmpty()).toArray(String[]::new));
        guardarNaBD("eq", mostrar, null, String.join("   ·   ", sol), String.join("\n", eqs));
    }

    // Xénon: guarda potência antes, depois e horas, com o resultado (agora / pico)
    private void guardarXenon() {
        if (campoXeAntes == null || lblXeErro.isVisible()) return;
        String a = campoXeAntes.getText().trim(), b = campoXeDepois.getText().trim(), h = campoXeHoras.getText().trim();
        if (a.isEmpty() || b.isEmpty() || h.isEmpty()) return;
        String mostrar = a + " → " + b + " MWt   ·   " + h + " h";
        String res = t.get("xeNow") + ": " + valoresXe[0].getText() + "   ·   " + t.get("xePeak") + ": " + valoresXe[1].getText();
        guardarNaBD("xe", mostrar, null, res, a + ";" + b + ";" + h);
    }

    // escolher um registo do histórico: volta tudo para os campos da aplicação
    private void usarRegisto(String app, String[] v) {
        String dados = v[5] != null ? v[5] : v[1];
        switch (app) {
            case "calc":
                entradaCalculo.setText(v[1]);
                entradaCalculo.requestFocusInWindow();
                break;
            case "func": {
                String[] linhas = dados.split("\n", -1);
                for (int i = 0; i < linhas.length; i++) {
                    if (i < camposFuncao.size()) camposFuncao.get(i).setText(linhas[i]);
                    else adicionarFuncao(linhas[i]);
                }
                for (int i = linhas.length; i < camposFuncao.size(); i++) camposFuncao.get(i).setText("");
                grafico.atualizar();
                mostrarVistaFuncoes(0);
                break;
            }
            case "eq": {
                String[] linhas = dados.split("\n", -1);
                for (int i = 0; i < 3; i++) camposEquacao[i].setText(i < linhas.length ? linhas[i] : "");
                resolver();
                camposEquacao[0].requestFocusInWindow();
                break;
            }
            case "xe": {
                String[] p = dados.split(";");
                if (p.length == 3) {
                    campoXeAntes.setText(p[0]);
                    campoXeDepois.setText(p[1]);
                    campoXeHoras.setText(p[2]);
                }
                campoXeAntes.requestFocusInWindow();
                break;
            }
            default:
        }
    }

    // ↑ e ↓ trazem para a caixa as contas anteriores
    private void navegarHistorico(int passo) {
        if (contas.isEmpty()) return;
        if (posHistorico == -1) posHistorico = contas.size();
        posHistorico = Math.max(0, Math.min(contas.size(), posHistorico + passo));
        entradaCalculo.setText(posHistorico == contas.size() ? "" : contas.get(posHistorico)[0]);
    }

    // true se a fração (ex.: "1/2") for exatamente igual ao decimal mostrado (ex.: "0.5")
    private static boolean decimalExato(String fracao, String decimal) {
        try {
            String[] p = fracao.replace('−', '-').split("/");
            java.math.BigDecimal valor = new java.math.BigDecimal(p[0].trim());
            if (p.length == 2) valor = valor.divide(new java.math.BigDecimal(p[1].trim()));   // dá erro se a dízima for infinita
            return valor.compareTo(new java.math.BigDecimal(decimal.replace('−', '-'))) == 0;
        } catch (RuntimeException e) {
            // formas com potências, como a decomposição de factor(360) = 2^3×3^2×5: faz a conta
            if (fracao.contains("^") || fracao.contains("*")) {
                try {
                    Calculadora.Resultado r = new Calculadora().calcular(fracao);
                    return r.exato == null ? r.aproximado.equals(decimal) : decimalExato(r.exato, decimal);
                } catch (Exception ignorado) {
                    return false;
                }
            }
            return false;
        }
    }

    private void atualizarListaContas() {
        if (listaContas == null || t == null) return;
        listaContas.removeAll();
        for (int i = 0; i < contas.size(); i++) {
            String[] c = contas.get(i);
            JPanel linha = new JPanel(new BorderLayout(10, 2));
            linha.setOpaque(true);
            linha.setBackground(i % 2 == 0 ? est.cartao : misturar(est.cartao, est.texto, 0.05f));
            linha.setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 14));

            // a conta e o resultado exato desenhados como no caderno (frações em pé, potências, raízes)
            Formula2D exp = new Formula2D(c[0], new Font(est.fonte, Font.PLAIN, est.tamanho + 1), est.texto, SwingConstants.LEFT);

            String texto;
            Color cor;
            if ("1".equals(c[3])) {
                texto = "syntax".equals(c[2]) ? t.get("calcSyntax") : t.get("calcMath");
                cor = new Color(239, 68, 68);
            } else {
                texto = c[2];
                cor = est.resultado;
            }
            JComponent res;
            Font fRes = new Font(est.fonte, Font.BOLD, est.tamanho + 3);
            if (!"1".equals(c[3]) && c[1] != null) {
                JPanel p = new JPanel();
                p.setLayout(new BoxLayout(p, BoxLayout.X_AXIS));
                p.setOpaque(false);
                Formula2D fr = new Formula2D(c[1], fRes, cor, SwingConstants.RIGHT);
                fr.setMaximumSize(fr.getPreferredSize());
                fr.setAlignmentY(0.5f);
                // como na NumWorks: "=" quando o decimal é o valor certo (1/2 = 0.5), "≈" quando é arredondado (1/3 ≈ 0.333…)
                JLabel aprox = new JLabel((decimalExato(c[1], c[2]) ? "   = " : "   ≈ ") + c[2]);
                aprox.setForeground(cor);
                aprox.setFont(fRes);
                aprox.setAlignmentY(0.5f);
                p.add(Box.createHorizontalGlue());
                p.add(fr);
                p.add(aprox);
                res = p;
            } else {
                JLabel l = new JLabel(texto, SwingConstants.RIGHT);
                l.setForeground(cor);
                l.setFont(fRes);
                res = l;
            }

            linha.add(exp, BorderLayout.NORTH);
            linha.add(res, BorderLayout.SOUTH);
            linha.setMaximumSize(new Dimension(Integer.MAX_VALUE, linha.getPreferredSize().height));
            listaContas.add(linha);
        }
        listaContas.revalidate();
        listaContas.repaint();
        SwingUtilities.invokeLater(() -> {
            JScrollBar b = scrollContas.getVerticalScrollBar();
            b.setValue(b.getMaximum());
        });
    }

    // ===================== FUNÇÕES =====================
    // como a NumWorks: três separadores, Expressões (as funções), Gráfico e Tabela
    private JPanel construirFuncoes() {
        grafico = new Grafico();

        // ---------- Expressões: lista de funções, quantas forem precisas ----------
        listaFuncoes = new JPanel();
        listaFuncoes.setLayout(new BoxLayout(listaFuncoes, BoxLayout.Y_AXIS));
        listaFuncoes.setOpaque(false);
        btnAdicionarFuncao = new Botao(true);
        btnAdicionarFuncao.setFocusable(false);
        btnAdicionarFuncao.addActionListener(e -> {
            JTextField c = adicionarFuncao("");
            c.requestFocusInWindow();
        });
        JPanel conteudoLista = new JPanel(new BorderLayout(0, 8));
        conteudoLista.setOpaque(false);
        conteudoLista.add(listaFuncoes, BorderLayout.NORTH);
        JPanel linhaBotao = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        linhaBotao.setOpaque(false);
        linhaBotao.add(btnAdicionarFuncao);
        conteudoLista.add(linhaBotao, BorderLayout.CENTER);
        JPanel envolve = new JPanel(new BorderLayout());
        envolve.setOpaque(false);
        envolve.add(conteudoLista, BorderLayout.NORTH);
        scrollFuncoes = new JScrollPane(envolve);
        scrollFuncoes.setOpaque(false);
        scrollFuncoes.getViewport().setOpaque(false);
        scrollFuncoes.setBorder(BorderFactory.createEmptyBorder());
        scrollFuncoes.getVerticalScrollBar().setUnitIncrement(16);
        scrollFuncoes.putClientProperty("semBorda", Boolean.TRUE);
        adicionarFuncao("");                   // começa com f(x) vazia

        // ---------- Gráfico ----------
        // barra por baixo do gráfico: ir para um x e cálculos sobre a curva (como o "Calcular" da NumWorks)
        JPanel barra = new JPanel();
        barra.setLayout(new BoxLayout(barra, BoxLayout.X_AXIS));
        barra.setOpaque(false);
        JLabel lblX = new JLabel("x =");
        campoIrX = new Campo();
        campoIrX.setColumns(7);
        campoIrX.setMaximumSize(new Dimension(150, 60));
        campoIrX.addActionListener(e -> grafico.irPara(campoIrX.getText()));
        campoIrX.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_UP) { grafico.requestFocusInWindow(); e.consume(); }
            }
        });
        // ao escrever um x aparece logo o valor da função (a do cursor, ou a primeira): f(x) = ...
        lblValorY = new JLabel(" ");
        lblValorY.putClientProperty("corFuncao", Boolean.TRUE);
        campoIrX.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { atualizarValorY(); }
            public void removeUpdate(DocumentEvent e) { atualizarValorY(); }
            public void changedUpdate(DocumentEvent e) { atualizarValorY(); }
        });
        barra.add(lblX);
        barra.add(Box.createHorizontalStrut(8));
        barra.add(campoIrX);
        btnFuncaoY = new Botao(true);
        btnFuncaoY.setFocusable(false);
        btnFuncaoY.putClientProperty("corFuncao", Boolean.TRUE);
        btnFuncaoY.addActionListener(e -> escolherFuncaoY());
        barra.add(Box.createHorizontalStrut(10));
        barra.add(btnFuncaoY);
        barra.add(Box.createHorizontalStrut(6));
        barra.add(lblValorY);
        barra.add(Box.createHorizontalStrut(14));
        for (int i = 0; i < 4; i++) {
            final int tipo = i;
            botoesCalculo[i] = new Botao(true);
            botoesCalculo[i].setFocusable(false);
            botoesCalculo[i].addActionListener(e -> grafico.calcular(tipo));
            barra.add(botoesCalculo[i]);
            barra.add(Box.createHorizontalStrut(6));
        }
        Botao btnAuto = new Botao(true);
        btnAuto.setText("Auto");
        btnAuto.setFocusable(false);
        btnAuto.addActionListener(e -> { grafico.autoAjustar(); grafico.requestFocusInWindow(); });
        barra.add(btnAuto);
        barra.add(Box.createHorizontalGlue());

        JPanel zonaGrafico = new JPanel(new BorderLayout(0, 8));
        zonaGrafico.setOpaque(false);
        zonaGrafico.add(grafico, BorderLayout.CENTER);
        zonaGrafico.add(barra, BorderLayout.SOUTH);

        vistasFuncoes = new JPanel(cartoesFuncoes);
        vistasFuncoes.setOpaque(false);
        vistasFuncoes.add(scrollFuncoes, "expressoes");
        vistasFuncoes.add(zonaGrafico, "grafico");
        vistasFuncoes.add(construirTabelaValores(), "tabela");

        JPanel teclado = criarTecladoPara(ultimoCampoFuncao,
                new String[][]{{"◀", "#esq"}, {"▶", "#dir"}, {"x", "x"}, {"x⁻¹", "^(-1)"}, {"∫Σ", "#ferramentas"}, {"deriv", "#modelo:d/dx(¦)"}},
                () -> mostrarVistaFuncoes(1));
        JPanel pag = pagina(vistasFuncoes, dica(), teclado);

        // no cabeçalho, ao lado do "Teclado": os três separadores
        btnVerExpressoes = new Botao(true);
        btnVerGrafico = new Botao(true);
        btnVerTabela = new Botao(true);
        Botao[] separadores = {btnVerExpressoes, btnVerGrafico, btnVerTabela};
        for (int i = 0; i < 3; i++) {
            final int v = i;
            separadores[i].setFocusable(false);
            separadores[i].addActionListener(e -> mostrarVistaFuncoes(v));
        }
        JPanel cab = (JPanel) ((BorderLayout) pag.getLayout()).getLayoutComponent(BorderLayout.NORTH);
        Component btnTeclado = ((BorderLayout) cab.getLayout()).getLayoutComponent(BorderLayout.EAST);
        JPanel direita = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        direita.setOpaque(false);
        for (Botao b : separadores) direita.add(b);
        direita.add(Box.createHorizontalStrut(10));
        direita.add(btnTeclado);
        cab.add(direita, BorderLayout.EAST);
        marcarVistaFuncoes();
        return pag;
    }

    // menu com as funções que têm expressão, cada uma com a sua cor
    private void escolherFuncaoY() {
        JPopupMenu menu = novoMenu();
        for (int k = 0; k < grafico.funcoes.size(); k++) {
            if (grafico.funcoes.get(k) == null) continue;
            final int n = k;
            JMenuItem item = itemTema(new JMenuItem(nomeFuncao(k) + "(x) = " + camposFuncao.get(k).getText().trim()));
            item.setForeground(corFuncao(k));
            item.setFont(new Font(est.fonte, Font.BOLD, est.tamanho));
            item.addActionListener(e -> {
                funcaoY = n;
                // o cursor do gráfico (e o tracejado) passa para a função escolhida
                if (grafico.cursorAtivo()) { grafico.curva = n; ultimaCurvaCursor = n; grafico.etiqueta = null; grafico.repaint(); }
                atualizarValorY();
                campoIrX.requestFocusInWindow();
            });
            menu.add(item);
        }
        if (menu.getComponentCount() > 0) menu.show(btnFuncaoY, 0, btnFuncaoY.getHeight());
    }

    // valor da função escolhida para o x escrito na caixa "x =" (aceita contas: pi/2, 2^3...)
    private void atualizarValorY() {
        if (lblValorY == null || grafico == null || btnFuncaoY == null) return;
        // a curva do cursor mudou (↑ ↓ ou clique no gráfico): o "f(x) =" passa para essa curva
        if (grafico.cursorAtivo() && grafico.curva >= 0 && grafico.curva != ultimaCurvaCursor) {
            ultimaCurvaCursor = grafico.curva;
            funcaoY = grafico.curva;
        }
        int i = funcaoY >= 0 && funcaoY < grafico.funcoes.size() && grafico.funcoes.get(funcaoY) != null ? funcaoY : -1;
        if (i < 0 && grafico.cursorAtivo()) i = grafico.curva;
        for (int k = 0; k < grafico.funcoes.size() && i < 0; k++) if (grafico.funcoes.get(k) != null) i = k;
        String texto = campoIrX.getText().trim();
        String novo;
        btnFuncaoY.setVisible(i >= 0);
        if (i < 0) {
            novo = " ";
        } else {
            String v = "…";
            if (!texto.isEmpty()) {
                try {
                    double x = motor.compilar(texto).valor(0, 0, 0);
                    double y = Double.isFinite(x) ? grafico.funcoes.get(i).valor(x) : Double.NaN;
                    v = valorTabela(y);
                } catch (Calculadora.ErroSintaxe e) {
                    v = "—";
                }
            }
            novo = "y = " + v;
            String nomeBtn = nomeFuncao(i) + "(x)";
            if (!nomeBtn.equals(btnFuncaoY.getText())) btnFuncaoY.setText(nomeBtn);
            btnFuncaoY.setForeground(corFuncao(i));
            lblValorY.setForeground(corFuncao(i));
        }
        if (!novo.equals(lblValorY.getText())) {
            lblValorY.setText(novo);
            lblValorY.revalidate();
        }
    }

    // junta uma linha "nome(x) = [campo] [✕]" com a derivada por baixo; devolve o campo
    private JTextField adicionarFuncao(String texto) {
        final int n = camposFuncao.size();
        JPanel linha = new JPanel(new BorderLayout(10, 2));
        linha.setOpaque(false);
        linha.setBorder(BorderFactory.createEmptyBorder(0, 0, 8, 0));
        JLabel nome = new JLabel(nomeFuncao(n) + "(x) =");
        nome.putClientProperty("corFuncao", Boolean.TRUE);
        nome.setForeground(corFuncao(n));
        Campo campo = new Campo();
        campo.setText(texto);
        Botao apagar = new Botao(true);
        apagar.setIcon(new IconeCruz());                       // desenhado: a fonte do Windows não tem o ✕
        apagar.setFocusable(false);
        if (t != null) apagar.setToolTipText(t.get("histDelete"));
        JLabel derivada = new JLabel(" ");
        derivada.putClientProperty("dica", Boolean.TRUE);

        campo.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { grafico.atualizar(); }
            public void removeUpdate(DocumentEvent e) { grafico.atualizar(); }
            public void changedUpdate(DocumentEvent e) { grafico.atualizar(); }
        });
        campo.addFocusListener(new FocusAdapter() {
            @Override public void focusGained(FocusEvent e) { ultimoCampoFuncao[0] = campo; }
        });
        campo.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                int i = camposFuncao.indexOf(campo);
                int k = e.getKeyCode();
                if (k == KeyEvent.VK_ENTER || k == KeyEvent.VK_DOWN) {
                    // Enter / ↓: função seguinte; na última, Enter abre o gráfico
                    if (i < camposFuncao.size() - 1) camposFuncao.get(i + 1).requestFocusInWindow();
                    else if (k == KeyEvent.VK_ENTER) mostrarVistaFuncoes(1);
                    e.consume();
                } else if (k == KeyEvent.VK_UP && i > 0) {
                    camposFuncao.get(i - 1).requestFocusInWindow();
                    e.consume();
                }
            }
        });
        apagar.addActionListener(e -> apagarFuncao(campo));

        JPanel centro = new JPanel(new BorderLayout(0, 2));
        centro.setOpaque(false);
        centro.add(campo, BorderLayout.CENTER);
        centro.add(derivada, BorderLayout.SOUTH);
        JPanel esquerda = new JPanel(new BorderLayout());
        esquerda.setOpaque(false);
        // o nome fica à altura da caixa de texto (e não da linha da derivada)
        nome.setPreferredSize(new Dimension(72, campo.getPreferredSize().height));
        esquerda.add(nome, BorderLayout.NORTH);
        JPanel fimLinha = new JPanel(new BorderLayout());
        fimLinha.setOpaque(false);
        fimLinha.add(apagar, BorderLayout.NORTH);
        linha.add(esquerda, BorderLayout.WEST);
        linha.add(centro, BorderLayout.CENTER);
        linha.add(fimLinha, BorderLayout.EAST);
        linha.setAlignmentX(Component.LEFT_ALIGNMENT);
        linha.setMaximumSize(new Dimension(Integer.MAX_VALUE, linha.getPreferredSize().height + 40));

        camposFuncao.add(campo);
        nomesFuncao.add(nome);
        derivadasFuncao.add(derivada);
        linhasFuncao.add(linha);
        listaFuncoes.add(linha);
        if (ultimoCampoFuncao[0] == null) ultimoCampoFuncao[0] = campo;
        if (est.cartao != null) aplicarEstiloEm(linha);
        listaFuncoes.revalidate();
        listaFuncoes.repaint();
        SwingUtilities.invokeLater(() -> {
            if (scrollFuncoes != null) linha.scrollRectToVisible(new Rectangle(0, 0, linha.getWidth(), linha.getHeight() + 60));
        });
        grafico.atualizar();
        return campo;
    }

    // tira uma função; as de baixo sobem e mudam de nome (como na NumWorks). Fica sempre pelo menos uma.
    private void apagarFuncao(JTextField campo) {
        int i = camposFuncao.indexOf(campo);
        if (i < 0) return;
        if (camposFuncao.size() == 1) { campo.setText(""); campo.requestFocusInWindow(); return; }
        listaFuncoes.remove(linhasFuncao.get(i));
        camposFuncao.remove(i);
        nomesFuncao.remove(i);
        derivadasFuncao.remove(i);
        linhasFuncao.remove(i);
        for (int j = 0; j < nomesFuncao.size(); j++) {
            nomesFuncao.get(j).setText(nomeFuncao(j) + "(x) =");
            nomesFuncao.get(j).setForeground(corFuncao(j));
        }
        if (ultimoCampoFuncao[0] == campo) ultimoCampoFuncao[0] = camposFuncao.get(Math.max(0, i - 1));
        if (grafico.curva == i) grafico.curva = -1;
        else if (grafico.curva > i) grafico.curva--;
        if (funcaoTabela >= i && funcaoTabela > 0) funcaoTabela--;
        if (funcaoY == i) funcaoY = -1;
        else if (funcaoY > i) funcaoY--;
        listaFuncoes.revalidate();
        listaFuncoes.repaint();
        grafico.atualizar();
        camposFuncao.get(Math.max(0, i - 1)).requestFocusInWindow();
    }

    // ===================== TABELA DE VALORES =====================
    // como a "Tabela" da NumWorks: x de 0 a 10 por defeito e uma linha em branco no fim
    // para o utilizador escrever o x que quiser (aceita contas, ex.: pi/2).
    // Mudar um x da tabela altera essa linha; apagar o x tira a linha.
    private JPanel construirTabelaValores() {
        for (int i = 0; i <= 10; i++) xsTabela.add((double) i);
        modeloValores = new ModeloValores();
        tabelaValores = new JTable(modeloValores);
        tabelaValores.setFillsViewportHeight(true);
        tabelaValores.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabelaValores.setCellSelectionEnabled(true);
        tabelaValores.getTableHeader().setReorderingAllowed(false);
        tabelaValores.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
        tabelaValores.setShowVerticalLines(true);
        tabelaValores.setShowHorizontalLines(false);
        tabelaValores.setIntercellSpacing(new Dimension(1, 0));
        tabelaValores.setDefaultRenderer(Object.class, new RenderValores());
        tabelaValores.getTableHeader().setDefaultRenderer(new RenderCabecalhoValores());

        // apagar uma linha com Delete
        tabelaValores.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), "apagarLinha");
        // no teclado do Mac a tecla "delete" é o Backspace
        if (Plataforma.MAC) tabelaValores.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_BACK_SPACE, 0), "apagarLinha");
        tabelaValores.getActionMap().put("apagarLinha", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                int r = tabelaValores.getSelectedRow();
                if (r >= 0 && r < xsTabela.size()) modeloValores.setValueAt("", r, 0);
            }
        });

        scrollValores = new JScrollPane(tabelaValores);
        scrollValores.getVerticalScrollBar().setUnitIncrement(16);
        estiloTabelaValores();

        // escolher a função a calcular: um botão por função (os botões refazem-se quando há funções novas)
        escolhaFuncaoTabela = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        escolhaFuncaoTabela.setOpaque(false);

        JPanel p = new JPanel(new BorderLayout(0, 8));
        p.setOpaque(false);
        p.add(escolhaFuncaoTabela, BorderLayout.NORTH);
        p.add(scrollValores, BorderLayout.CENTER);
        return p;
    }

    // botão da função escolhida pintado com a cor dela; funções vazias ficam desligadas
    private void marcarFuncaoTabela() {
        if (escolhaFuncaoTabela == null || grafico == null) return;
        // um botão por função
        while (botoesFuncaoTabela.size() < grafico.funcoes.size()) {
            final int n = botoesFuncaoTabela.size();
            Botao b = new Botao(true);
            b.setFocusable(false);
            b.addActionListener(e -> {
                funcaoTabela = n;
                modeloValores.atualizar();
                selecionarLinhaEmBranco();
            });
            botoesFuncaoTabela.add(b);
            escolhaFuncaoTabela.add(b);
        }
        while (botoesFuncaoTabela.size() > grafico.funcoes.size()) {
            escolhaFuncaoTabela.remove(botoesFuncaoTabela.remove(botoesFuncaoTabela.size() - 1));
        }
        escolhaFuncaoTabela.revalidate();
        if (est.cartao == null) return;
        for (int i = 0; i < botoesFuncaoTabela.size(); i++) {
            Botao b = botoesFuncaoTabela.get(i);
            b.setText(nomeFuncao(i) + "(x)");
            boolean existe = grafico.funcoes.get(i) != null;
            b.setEnabled(existe);
            b.setFont(new Font(est.fonte, Font.BOLD, est.tamanho));
            if (i == funcaoTabela && existe) {
                b.setBackground(corFuncao(i));
                b.setForeground(Color.WHITE);
            } else {
                b.setBackground(est.campo);
                b.setForeground(existe ? corFuncao(i) : misturar(est.texto, est.cartao, 0.6f));
            }
            b.repaint();
        }
    }

    // 0 = expressões, 1 = gráfico, 2 = tabela
    private void mostrarVistaFuncoes(int vista) {
        vistaFuncoes = vista;
        vendoTabela = vista == 2;
        cartoesFuncoes.show(vistasFuncoes, vista == 0 ? "expressoes" : vista == 1 ? "grafico" : "tabela");
        if (t != null) dicas.get(1).setText(t.get(vendoTabela ? "funcTableHint" : "funcHint"));
        marcarVistaFuncoes();
        if (vista == 2) {
            if (tabelaValores.isEditing()) tabelaValores.getCellEditor().stopCellEditing();
            modeloValores.atualizar();
            selecionarLinhaEmBranco();
        } else if (vista == 1) {
            guardarFuncoes();
            // como o "Auto" da NumWorks: ao abrir o gráfico com funções novas, a vista ajusta-se a elas
            if (grafico.precisaAuto) SwingUtilities.invokeLater(grafico::autoAjustar);
            grafico.requestFocusInWindow();
        } else {
            JTextField c = ultimoCampoFuncao[0] != null ? ultimoCampoFuncao[0] : camposFuncao.get(0);
            c.requestFocusInWindow();
        }
    }

    private void marcarVistaFuncoes() {
        Botao[] sep = {btnVerExpressoes, btnVerGrafico, btnVerTabela};
        for (int i = 0; i < 3; i++) {
            sep[i].putClientProperty("tecla", i == vistaFuncoes ? "ativo" : null);
            aplicarEstiloEm(sep[i]);
        }
    }

    // a linha em branco fica escolhida: é só escrever o x e carregar Enter
    private void selecionarLinhaEmBranco() {
        SwingUtilities.invokeLater(() -> {
            int r = xsTabela.size();
            tabelaValores.changeSelection(r, 0, false, false);
            tabelaValores.requestFocusInWindow();
        });
    }

    private void estiloTabelaValores() {
        if (tabelaValores == null || est.cartao == null) return;   // o tema ainda não chegou
        Font f = new Font(est.fonte, Font.PLAIN, est.tamanho);
        tabelaValores.setFont(f);
        tabelaValores.setRowHeight(est.tamanho + 16);
        tabelaValores.setBackground(est.cartao);
        tabelaValores.setForeground(est.texto);
        tabelaValores.setGridColor(misturar(est.cartao, est.texto, 0.12f));
        tabelaValores.getTableHeader().setFont(new Font(est.fonte, Font.BOLD, est.tamanho));
        tabelaValores.getTableHeader().setPreferredSize(new Dimension(10, est.tamanho + 18));
        JTextField editor = new JTextField();
        editor.setFont(f);
        editor.setHorizontalAlignment(JTextField.CENTER);
        editor.setBackground(est.campo);
        editor.setForeground(est.texto);
        editor.setCaretColor(est.texto);
        editor.setBorder(BorderFactory.createLineBorder(est.destaque, 2));
        DefaultCellEditor ed = new DefaultCellEditor(editor);
        ed.setClickCountToStart(1);
        tabelaValores.setDefaultEditor(Object.class, ed);
        if (scrollValores != null) {
            scrollValores.getViewport().setBackground(est.cartao);
            scrollValores.setBorder(BorderFactory.createLineBorder(est.borda));
        }
        tabelaValores.repaint();
    }

    // valor arredondado a 10 algarismos (como no resto da calculadora)
    private static String valorTabela(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return "—";
        if (v == 0) return "0";
        double r = new java.math.BigDecimal(v).round(new java.math.MathContext(10)).doubleValue();
        return Calculadora.formatar(Math.abs(r) < 1e-12 ? 0 : r);
    }

    private class ModeloValores extends AbstractTableModel {
        int[] colunas = new int[0];          // a função escolhida (vazio se nenhuma tiver texto)

        void atualizar() {
            // se a função escolhida ficou vazia, passa para a primeira que tiver texto
            java.util.List<Calculadora.Expressao> fs = grafico.funcoes;
            if (funcaoTabela >= fs.size()) funcaoTabela = 0;
            if (fs.isEmpty() || fs.get(funcaoTabela) == null) {
                for (int i = 0; i < fs.size(); i++) if (fs.get(i) != null) { funcaoTabela = i; break; }
            }
            int[] novas = funcaoTabela < fs.size() && fs.get(funcaoTabela) != null ? new int[]{funcaoTabela} : new int[0];
            marcarFuncaoTabela();
            if (!java.util.Arrays.equals(novas, colunas)) {
                colunas = novas;
                fireTableStructureChanged();
            } else {
                fireTableDataChanged();
            }
        }

        @Override public int getRowCount() { return xsTabela.size() + 1; }
        @Override public int getColumnCount() { return 1 + colunas.length; }
        @Override public String getColumnName(int c) { return c == 0 ? "x" : nomeFuncao(colunas[c - 1]) + "(x)"; }
        @Override public boolean isCellEditable(int r, int c) { return c == 0; }

        @Override
        public Object getValueAt(int r, int c) {
            if (r >= xsTabela.size()) return "";
            double x = xsTabela.get(r);
            if (c == 0) return valorTabela(x);
            Calculadora.Expressao f = colunas[c - 1] < grafico.funcoes.size() ? grafico.funcoes.get(colunas[c - 1]) : null;
            return f == null ? "" : valorTabela(f.valor(x));
        }

        @Override
        public void setValueAt(Object valor, int r, int c) {
            String s = valor == null ? "" : valor.toString().trim();
            if (s.isEmpty()) {
                if (r < xsTabela.size()) xsTabela.remove(r);
            } else {
                double x;
                try {
                    x = motor.compilar(s).valor(0, 0, 0);
                } catch (Calculadora.ErroSintaxe e) {
                    x = Double.NaN;
                }
                if (Double.isNaN(x) || Double.isInfinite(x)) {
                    Toolkit.getDefaultToolkit().beep();
                    return;
                }
                if (r < xsTabela.size()) xsTabela.set(r, x);
                else xsTabela.add(x);
            }
            // por ordem e sem repetidos
            java.util.TreeSet<Double> ordem = new java.util.TreeSet<>(xsTabela);
            xsTabela.clear();
            xsTabela.addAll(ordem);
            fireTableDataChanged();
            selecionarLinhaEmBranco();
        }
    }

    private class RenderValores extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foco, int r, int c) {
            super.getTableCellRendererComponent(t, v, sel, false, r, c);
            setHorizontalAlignment(CENTER);
            setFont(t.getFont());
            boolean branco = r >= xsTabela.size();
            if (sel && c == 0) {
                setBackground(est.destaque);
                setForeground(est.destaqueTexto);
            } else {
                setBackground(r % 2 == 0 ? est.cartao : misturar(est.cartao, est.texto, 0.05f));
                setForeground(c == 0 ? est.texto : misturar(est.texto, est.cartao, 0.1f));
            }
            if (branco && c == 0) {
                setText("x = …");
                if (!sel) setForeground(misturar(est.texto, est.cartao, 0.55f));
            }
            if (c == 0) setFont(t.getFont().deriveFont(Font.BOLD));
            setBorder(BorderFactory.createEmptyBorder(0, 6, 0, 6));
            return this;
        }
    }

    private class RenderCabecalhoValores extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foco, int r, int c) {
            super.getTableCellRendererComponent(t, v, false, false, r, c);
            setHorizontalAlignment(CENTER);
            setFont(t.getTableHeader().getFont());
            setOpaque(true);
            setBackground(est.campo);
            int m = t.convertColumnIndexToModel(c);
            setForeground(m == 0 ? est.texto : corFuncao(modeloValores.colunas[m - 1]));
            setBorder(BorderFactory.createMatteBorder(0, 0, 2, 0, est.borda));
            return this;
        }
    }

    // área do gráfico, com um cursor que segue as curvas (como o "traço" da NumWorks):
    //  ← →  movem o cursor ao longo da curva      ↑ ↓  passam para a curva de cima / de baixo
    //  Shift + setas  deslocam a vista             + − zoom, 0 repõe, Enter escreve um x
    //  clicar perto de uma curva põe lá o cursor; arrastar desloca; a roda faz zoom
    private class Grafico extends JComponent {
        double cx = 0, cy = 0, escala = 10;     // centro da vista e meia-largura em unidades
        Point rato, arrasto, carregou;
        final ArrayList<Calculadora.Expressao> funcoes = new ArrayList<>();
        double razao = 1;                       // unidades em y por unidade em x (o "Auto" pode esticar o eixo y)
        boolean precisaAuto = false;            // houve mudanças nas funções desde o último ajuste automático
        private String ultimoTexto = "";

        int curva = -1;                         // curva onde está o cursor (-1 = sem cursor)
        double cursorX = 0;
        String etiqueta = null;                 // resultado do último cálculo ("Mínimo", "Zero"...)
        boolean etiquetaErro = false;

        Grafico() {
            setFocusable(true);
            setPreferredSize(new Dimension(400, 300));
            addKeyListener(new KeyAdapter() {
                @Override
                public void keyPressed(KeyEvent e) {
                    double passo = escala * 0.1;
                    boolean shift = e.isShiftDown();
                    int k = e.getKeyCode();
                    boolean seta = k == KeyEvent.VK_LEFT || k == KeyEvent.VK_RIGHT || k == KeyEvent.VK_UP || k == KeyEvent.VK_DOWN;
                    if (seta && !shift && haCurvas()) {
                        if (!cursorAtivo()) {
                            ligarCursor(cx);
                        } else if (k == KeyEvent.VK_LEFT || k == KeyEvent.VK_RIGHT) {
                            double p = passoCursor();
                            double base = Math.rint(cursorX / p) * p;
                            if (Math.abs(base - cursorX) > p * 1e-6) {
                                // vindo de um cálculo (ex.: x = 1.4142…), cai na marca seguinte da grelha
                                cursorX = k == KeyEvent.VK_RIGHT ? Math.ceil(cursorX / p) * p : Math.floor(cursorX / p) * p;
                            } else {
                                cursorX = base + (k == KeyEvent.VK_RIGHT ? p : -p);
                            }
                            etiqueta = null;
                        } else {
                            trocarCurva(k == KeyEvent.VK_UP);
                        }
                        manterCursorVisivel();
                        e.consume();
                        repaint();
                        return;
                    }
                    switch (k) {
                        case KeyEvent.VK_LEFT:  cx -= passo; break;
                        case KeyEvent.VK_RIGHT: cx += passo; break;
                        case KeyEvent.VK_UP:    cy += passo; break;
                        case KeyEvent.VK_DOWN:  cy -= passo; break;
                        case KeyEvent.VK_PLUS:
                        case KeyEvent.VK_ADD:
                        case KeyEvent.VK_EQUALS: zoom(1 / 1.5); break;
                        case KeyEvent.VK_MINUS:
                        case KeyEvent.VK_SUBTRACT: zoom(1.5); break;
                        case KeyEvent.VK_0:
                        case KeyEvent.VK_NUMPAD0: cx = 0; cy = 0; escala = 10; razao = 1; break;
                        case KeyEvent.VK_ENTER:
                            campoIrX.setText(cursorAtivo() ? Calculadora.formatar(limpar(cursorX)) : "");
                            campoIrX.selectAll();
                            campoIrX.requestFocusInWindow();
                            e.consume();
                            return;
                        case KeyEvent.VK_TAB: return;
                        default:
                            // ao escrever, volta às expressões, para a última função usada
                            if (e.getKeyChar() != KeyEvent.CHAR_UNDEFINED && !Character.isISOControl(e.getKeyChar())) {
                                mostrarVistaFuncoes(0);
                            }
                            return;
                    }
                    escala = Math.max(1e-6, Math.min(1e6, escala));
                    repaint();
                }
            });
            MouseAdapter m = new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    requestFocusInWindow();
                    arrasto = e.getPoint();
                    carregou = e.getPoint();
                }
                @Override
                public void mouseReleased(MouseEvent e) {
                    // clique sem arrastar: põe o cursor na curva mais perto
                    if (carregou != null && carregou.distance(e.getPoint()) < 4) selecionarComRato(e.getPoint());
                    arrasto = null;
                    carregou = null;
                }
                @Override public void mouseMoved(MouseEvent e) { rato = e.getPoint(); repaint(); }
                @Override public void mouseExited(MouseEvent e) { rato = null; repaint(); }
                @Override
                public void mouseDragged(MouseEvent e) {
                    if (arrasto == null) return;
                    double u = unidadePorPixel();
                    cx -= (e.getX() - arrasto.x) * u;
                    cy += (e.getY() - arrasto.y) * u * razao;
                    arrasto = e.getPoint();
                    rato = e.getPoint();
                    repaint();
                }
                @Override
                public void mouseWheelMoved(MouseWheelEvent e) {
                    // zoom à volta do ponto onde está o rato
                    double antesX = paraX(e.getX()), antesY = paraY(e.getY());
                    escala *= e.getWheelRotation() > 0 ? 1.2 : 1 / 1.2;
                    escala = Math.max(1e-6, Math.min(1e6, escala));
                    cx += antesX - paraX(e.getX());
                    cy += antesY - paraY(e.getY());
                    repaint();
                }
            };
            addMouseListener(m);
            addMouseMotionListener(m);
            addMouseWheelListener(m);
            addFocusListener(new FocusAdapter() {
                @Override public void focusGained(FocusEvent e) { repaint(); }
                @Override public void focusLost(FocusEvent e) { repaint(); }
            });
        }

        void atualizar() {
            funcoes.clear();
            StringBuilder todos = new StringBuilder();
            // cada função pode usar as outras pelo nome: g(x) = d/dx(f(x)), h(x) = f(x) + g(x)
            java.util.Map<String, String> definidas = new java.util.HashMap<>();
            for (int i = 0; i < camposFuncao.size(); i++) definidas.put(nomeFuncao(i), camposFuncao.get(i).getText().trim());
            motor.definirFuncoes(definidas);
            for (int i = 0; i < camposFuncao.size(); i++) {
                String s = camposFuncao.get(i).getText().trim();
                Calculadora.Expressao f;
                try {
                    f = s.isEmpty() ? null : motor.compilar(s);
                } catch (Calculadora.ErroSintaxe e) {
                    f = null;
                }
                funcoes.add(f);
                todos.append(s).append('\n');
                // texto a vermelho se a função tiver um erro
                camposFuncao.get(i).setForeground(!s.isEmpty() && f == null ? new Color(239, 68, 68) : est.texto);
                // derivada por baixo, como a NumWorks: f′(x) = ...
                String d = f == null ? null : f.derivada();
                derivadasFuncao.get(i).setText(d == null ? " " : nomeFuncao(i) + "′(x) = " + d);
            }
            if (!todos.toString().equals(ultimoTexto)) { ultimoTexto = todos.toString(); precisaAuto = true; }
            atualizarBotaoIntersecao();
            if (curva >= funcoes.size() || (curva >= 0 && funcoes.get(curva) == null)) curva = -1;   // a curva do cursor foi apagada
            if (modeloValores != null) modeloValores.atualizar();
            etiqueta = null;
            atualizarValorY();
            repaint();
        }

        // zoom pelo teclado: à volta do cursor, se houver
        void zoom(double fator) {
            double fx = cursorAtivo() ? cursorX : cx;
            double fy = cursorAtivo() && finito(valorCursor()) ? valorCursor() : cy;
            cx = fx + (cx - fx) * fator;
            cy = fy + (cy - fy) * fator;
            escala *= fator;
        }

        int quantasCurvas() {
            int n = 0;
            for (Calculadora.Expressao f : funcoes) if (f != null) n++;
            return n;
        }

        // a interseção precisa de duas funções: com menos, o botão fica desligado e explica porquê
        void atualizarBotaoIntersecao() {
            JButton b = botoesCalculo[3];
            if (b == null) return;
            boolean pode = quantasCurvas() >= 2;
            b.setEnabled(pode);
            b.setToolTipText(pode || t == null ? null : t.getOrDefault("funcNeedTwo", "É preciso pelo menos duas funções"));
            b.setCursor(Cursor.getPredefinedCursor(pode ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
            b.repaint();
        }

        // ---------- ajuste automático da vista ("Auto" da NumWorks) ----------
        // procura os pontos interessantes (zeros, mínimos, máximos e onde corta o eixo y) entre -50 e 50
        // e escolhe uma janela que os mostre todos; o eixo y pode ter escala diferente do x.
        void autoAjustar() {
            precisaAuto = false;
            if (!haCurvas() || getWidth() == 0 || getHeight() == 0) return;
            double minX = Double.MAX_VALUE, maxX = -Double.MAX_VALUE;
            final int N = 4000;
            for (Calculadora.Expressao f : funcoes) {
                if (f == null) continue;
                // procura em janelas cada vez maiores (±50, ±500, ±5000): uma parábola com o vértice
                // em x = 55 também tem de aparecer (ex.: -0.025x^2+2.75x+7)
                ArrayList<Double> desta = new ArrayList<>();
                boolean muitos = false;
                for (double lim : new double[]{50, 500, 5000}) {
                    final double A = -lim, B = lim;
                    ArrayList<Double> nesta = new ArrayList<>();
                    double antY = Double.NaN, antD = Double.NaN;
                    for (int k = 0; k <= N; k++) {
                        double x = A + (B - A) * k / N;
                        double y = f.valor(x);
                        if (!finito(y)) { antY = Double.NaN; antD = Double.NaN; continue; }
                        boolean interessante = false;
                        if (Math.abs(x) < (B - A) / N / 2) interessante = true;                        // corta o eixo y
                        if (finito(antY) && (y == 0 || Math.signum(y) != Math.signum(antY)) && Math.abs(y - antY) < 1e6 * lim) interessante = true;   // zero
                        double d = finito(antY) ? y - antY : Double.NaN;
                        if (finito(antD) && finito(d) && Math.signum(d) != Math.signum(antD) && d != 0) interessante = true;       // extremo
                        if (interessante) nesta.add(x);
                        antY = y;
                        antD = d;
                    }
                    // funções periódicas (sin, cos...) têm pontos sem fim: fica-se pelos que estão perto da origem
                    if (nesta.size() > 8) {
                        // só conta como periódica se já na primeira janela houver pontos de sobra
                        if (desta.isEmpty()) { desta = nesta; muitos = true; }
                        break;
                    }
                    desta = nesta;                       // a janela maior também tem os pontos da menor
                }
                for (double x : desta) {
                    if (muitos && Math.abs(x) > 7) continue;
                    minX = Math.min(minX, x);
                    maxX = Math.max(maxX, x);
                }
            }
            if (minX > maxX) { minX = -10; maxX = 10; }
            double largura = Math.max(4, (maxX - minX) * 1.6);
            double meioX = (minX + maxX) / 2;
            // y: valores das curvas nessa janela, sem os extremos (assíntotas)
            ArrayList<Double> ys = new ArrayList<>();
            for (Calculadora.Expressao f : funcoes) {
                if (f == null) continue;
                for (int k = 0; k <= 400; k++) {
                    double y = f.valor(meioX - largura / 2 + largura * k / 400);
                    if (finito(y)) ys.add(y);
                }
            }
            if (ys.isEmpty()) return;
            java.util.Collections.sort(ys);
            double y0 = ys.get((int) (ys.size() * 0.03)), y1 = ys.get((int) Math.min(ys.size() - 1, ys.size() * 0.97));
            double altura = Math.max(2, (y1 - y0) * 1.3);
            double meioY = (y0 + y1) / 2;
            escala = largura / 2;
            cx = meioX;
            cy = meioY;
            // razão para que a altura caiba: unidades y por pixel = razao · unidades x por pixel
            double alturaComRazao1 = 2 * escala * getHeight() / (double) getWidth();
            razao = Math.max(1e-3, Math.min(1e3, altura / alturaComRazao1));
            if (Math.abs(razao - 1) < 0.15) razao = 1;
            etiqueta = null;
            repaint();
        }

        // ---------- cursor ----------
        boolean haCurvas() {
            for (Calculadora.Expressao f : funcoes) if (f != null) return true;
            return false;
        }

        boolean cursorAtivo() { return curva >= 0 && curva < funcoes.size() && funcoes.get(curva) != null; }

        double valorCursor() { return funcoes.get(curva).valor(cursorX); }

        final double H = 1e-5;
        double derivada(Calculadora.Expressao f, double x) {
            double h = H * Math.max(1, Math.abs(x));
            return (f.valor(x + h) - f.valor(x - h)) / (2 * h);
        }

        // passo do cursor: 1/20 da grelha (0.1 com a vista inicial)
        double passoCursor() { return passoGrelha() / 20; }

        // liga o cursor no x dado, na curva que tiver valor ali (a primeira, ou a que já estava)
        void ligarCursor(double x) {
            double p = passoCursor();
            cursorX = Math.rint(x / p) * p;
            if (!cursorAtivo()) {
                curva = -1;
                for (int i = 0; i < funcoes.size() && curva < 0; i++) if (funcoes.get(i) != null && finito(funcoes.get(i).valor(cursorX))) curva = i;
                for (int i = 0; i < funcoes.size() && curva < 0; i++) if (funcoes.get(i) != null) curva = i;
            }
            etiqueta = null;
        }

        // ↑ / ↓: curva imediatamente acima / abaixo no mesmo x; se não houver, a seguinte pela ordem f, g, h
        void trocarCurva(boolean paraCima) {
            double y0 = valorCursor();
            int melhor = -1;
            double melhorDist = Double.MAX_VALUE;
            if (finito(y0)) {
                for (int i = 0; i < funcoes.size(); i++) {
                    if (i == curva || funcoes.get(i) == null) continue;
                    double y = funcoes.get(i).valor(cursorX);
                    if (!finito(y)) continue;
                    double d = paraCima ? y - y0 : y0 - y;
                    if (d >= 0 && d < melhorDist) { melhorDist = d; melhor = i; }
                }
            }
            if (melhor < 0) {
                for (int n = 1; n < funcoes.size(); n++) {
                    int i = Math.floorMod(curva + (paraCima ? -n : n), funcoes.size());
                    if (funcoes.get(i) != null) { melhor = i; break; }
                }
            }
            if (melhor >= 0) { curva = melhor; etiqueta = null; }
        }

        void selecionarComRato(Point p) {
            if (!haCurvas()) return;
            double x = paraX(p.x);
            int melhor = -1;
            double melhorDist = Double.MAX_VALUE;
            for (int i = 0; i < funcoes.size(); i++) {
                if (funcoes.get(i) == null) continue;
                double y = funcoes.get(i).valor(x);
                if (!finito(y)) continue;
                double d = Math.abs(ecraY(y) - p.y);
                if (d < melhorDist) { melhorDist = d; melhor = i; }
            }
            if (melhor < 0) return;
            curva = melhor;
            // perto de uma marca redonda (0.1, 0.2...) fica nela; o cálculo exato é com os botões
            double passo = passoCursor();
            cursorX = Math.abs(ecraX(Math.rint(x / passo) * passo) - p.x) < 6 ? Math.rint(x / passo) * passo : x;
            etiqueta = null;
            repaint();
        }

        void irPara(String texto) {
            if (!haCurvas()) return;
            try {
                double x = motor.compilar(texto).valor(0, 0, 0);
                if (!finito(x)) return;
                if (!cursorAtivo()) ligarCursor(x);
                // vai para o x na função escolhida ao lado do "x =" (não na que o cursor tinha antes)
                if (funcaoY >= 0 && funcaoY < funcoes.size() && funcoes.get(funcaoY) != null) { curva = funcaoY; ultimaCurvaCursor = funcaoY; }
                cursorX = x;
                etiqueta = null;
                manterCursorVisivel();
                grafico.requestFocusInWindow();
                repaint();
            } catch (Calculadora.ErroSintaxe e) {
                Toolkit.getDefaultToolkit().beep();
            }
        }

        void manterCursorVisivel() {
            if (!cursorAtivo() || getWidth() == 0) return;
            double u = unidadePorPixel();
            double margem = 30 * u;
            double esq = paraX(0) + margem, dir = paraX(getWidth()) - margem;
            if (cursorX < esq) cx += cursorX - esq;
            if (cursorX > dir) cx += cursorX - dir;
            double y = valorCursor();
            if (finito(y)) {
                double baixo = paraY(getHeight()) + margem, cima = paraY(0) - margem;
                if (y < baixo) cy += y - baixo;
                if (y > cima) cy += y - cima;
            }
        }

        // ---------- cálculos: procura à direita do cursor, e depois no resto da vista ----------
        // tipo: 0 = zero, 1 = mínimo, 2 = máximo, 3 = interseção
        void calcular(int tipo) {
            requestFocusInWindow();
            if (!haCurvas()) return;
            if (tipo == 3 && quantasCurvas() < 2) {
                etiqueta = t.getOrDefault("funcNeedTwo", "É preciso pelo menos duas funções");
                etiquetaErro = true;
                repaint();
                return;
            }
            if (!cursorAtivo()) ligarCursor(cx);
            double u = unidadePorPixel();
            double esq = paraX(0), dir = paraX(getWidth());
            double inicio = Math.max(esq, Math.min(dir, cursorX));
            double[] r = procurar(tipo, inicio + u, dir);
            if (r == null) r = procurar(tipo, esq, inicio - u);
            if (r == null) r = procurar(tipo, inicio - 3 * u, inicio + 3 * u);   // o único é onde o cursor já está
            String[] nomes = {t.get("funcZero"), t.get("funcMin"), t.get("funcMax"), t.get("funcInter")};
            if (r == null) {
                etiqueta = t.get("funcNone");
                etiquetaErro = true;
            } else {
                cursorX = r[0];
                etiqueta = nomes[tipo] + (tipo == 3 ? " " + nomeFuncao(curva) + " ∩ " + nomeFuncao((int) r[1]) : "");
                etiquetaErro = false;
                manterCursorVisivel();
            }
            repaint();
        }

        // devolve {x, curva da interseção} do primeiro ponto em [a, b], ou null
        double[] procurar(int tipo, double a, double b) {
            if (!(b > a)) return null;
            Calculadora.Expressao f = funcoes.get(curva);
            if (tipo != 3) {
                double x = tipo == 0 ? primeiroZero(f::valor, a, b)
                                     : primeiroExtremo(tipo == 1 ? f::valor : x2 -> -f.valor(x2), a, b);
                return Double.isNaN(x) ? null : new double[]{x, curva};
            }
            double[] melhor = null;
            for (int j = 0; j < funcoes.size(); j++) {
                if (j == curva || funcoes.get(j) == null) continue;
                Calculadora.Expressao g = funcoes.get(j);
                double x = primeiroZero(x2 -> f.valor(x2) - g.valor(x2), a, b);
                if (!Double.isNaN(x) && (melhor == null || x < melhor[0])) melhor = new double[]{x, j};
            }
            return melhor;
        }

        final int AMOSTRAS = 2000;

        // primeiro zero: mudança de sinal (afinada por bissecção) ou ponto onde toca no eixo (ex.: x²)
        double primeiroZero(java.util.function.DoubleUnaryOperator f, double a, double b) {
            double tol = 1e-9 * Math.max(1, escala);
            double passo = (b - a) / AMOSTRAS;
            double xAnt = a, yAnt = f.applyAsDouble(a), yAntAnt = Double.NaN;
            if (yAnt == 0) return a;
            for (int i = 1; i <= AMOSTRAS; i++) {
                double x = a + i * passo, y = f.applyAsDouble(x);
                if (finito(y) && finito(yAnt)) {
                    if (y == 0) return x;
                    if (yAnt * y < 0) {
                        double r = bisseccao(f, xAnt, x);
                        if (Math.abs(f.applyAsDouble(r)) < 1e-6 * Math.max(1, escala)) return limpar(r);   // não é um salto (1/x)
                    } else if (finito(yAntAnt) && Math.abs(yAnt) <= Math.abs(yAntAnt) && Math.abs(yAnt) <= Math.abs(y)
                               && Math.signum(yAnt) == Math.signum(y)) {
                        // |f| tem um mínimo aqui: se chegar a 0, a curva toca no eixo
                        double r = minimoDourado(z -> Math.abs(f.applyAsDouble(z)), xAnt - passo, x);
                        if (Math.abs(f.applyAsDouble(r)) < tol) return limpar(r);
                    }
                }
                yAntAnt = yAnt;
                xAnt = x;
                yAnt = y;
            }
            return Double.NaN;
        }

        // primeiro mínimo local de f em ]a, b[ (para o máximo usa-se −f)
        double primeiroExtremo(java.util.function.DoubleUnaryOperator f, double a, double b) {
            double passo = (b - a) / AMOSTRAS;
            double y0 = f.applyAsDouble(a), y1 = f.applyAsDouble(a + passo);
            for (int i = 2; i <= AMOSTRAS; i++) {
                double x2 = a + i * passo, y2 = f.applyAsDouble(x2);
                if (finito(y0) && finito(y1) && finito(y2) && y1 <= y0 && y1 <= y2 && (y1 < y0 || y1 < y2)) {
                    double r = refinarExtremo(f, x2 - 2 * passo, x2);
                    double fr = f.applyAsDouble(r);
                    // descarta "mínimos" que são saltos (ex.: tan) ou pontas da janela de procura
                    if (finito(fr) && fr <= y1 + 1e-9 * Math.max(1, Math.abs(y1))) return limpar(r);
                }
                y0 = y1;
                y1 = y2;
            }
            return Double.NaN;
        }

        double bisseccao(java.util.function.DoubleUnaryOperator f, double a, double b) {
            double fa = f.applyAsDouble(a);
            for (int i = 0; i < 100; i++) {
                double m = (a + b) / 2, fm = f.applyAsDouble(m);
                if (fm == 0 || b - a < 1e-15 * Math.max(1, Math.abs(m))) return m;
                if (fa * fm < 0) b = m;
                else { a = m; fa = fm; }
            }
            return (a + b) / 2;
        }

        // afina um mínimo: onde a derivada passa de negativa a positiva (muito preciso);
        // se a função não tiver derivada ali (ex.: |x|), usa a secção dourada
        double refinarExtremo(java.util.function.DoubleUnaryOperator f, double a, double b) {
            java.util.function.DoubleUnaryOperator d = x -> {
                double h = 1e-6 * Math.max(1, Math.abs(x));
                return (f.applyAsDouble(x + h) - f.applyAsDouble(x - h)) / (2 * h);
            };
            double da = d.applyAsDouble(a), db = d.applyAsDouble(b);
            if (finito(da) && finito(db) && da < 0 && db > 0) {
                double r = bisseccao(d, a, b);
                double rd = minimoDourado(f, a, b);
                return f.applyAsDouble(r) <= f.applyAsDouble(rd) + 1e-12 * Math.max(1, Math.abs(f.applyAsDouble(rd))) ? r : rd;
            }
            return minimoDourado(f, a, b);
        }

        double minimoDourado(java.util.function.DoubleUnaryOperator f, double a, double b) {
            final double r = (Math.sqrt(5) - 1) / 2;
            double c = b - r * (b - a), d = a + r * (b - a);
            double fc = f.applyAsDouble(c), fd = f.applyAsDouble(d);
            for (int i = 0; i < 120; i++) {
                if (fc < fd) { b = d; d = c; fd = fc; c = b - r * (b - a); fc = f.applyAsDouble(c); }
                else         { a = c; c = d; fc = fd; d = a + r * (b - a); fd = f.applyAsDouble(d); }
            }
            return (a + b) / 2;
        }

        boolean finito(double v) { return !Double.isNaN(v) && !Double.isInfinite(v); }

        // tira o ruído dos últimos algarismos (1.41421356237 em vez de 1.4142135623730951)
        double limpar(double v) {
            if (v == 0 || !finito(v)) return v;
            double r = new java.math.BigDecimal(v).round(new java.math.MathContext(10)).doubleValue();
            return Math.abs(r) < 1e-12 * Math.max(1, escala) ? 0 : r;
        }

        double unidadePorPixel() { return 2 * escala / Math.max(1, getWidth()); }
        double paraX(int px) { return cx + (px - getWidth() / 2.0) * unidadePorPixel(); }
        double paraY(int py) { return cy - (py - getHeight() / 2.0) * unidadePorPixel() * razao; }
        double ecraX(double x) { return getWidth() / 2.0 + (x - cx) / unidadePorPixel(); }
        double ecraY(double y) { return getHeight() / 2.0 - (y - cy) / (unidadePorPixel() * razao); }

        // passo "redondo" para a grelha (1, 2, 5, 10, 20...)
        double passoGrelha() { return passoRedondo(escala / 5); }
        double passoGrelhaY() { return razao == 1 ? passoGrelha() : passoRedondo(escala / 5 * razao); }

        double passoRedondo(double bruto) {
            double p = Math.pow(10, Math.floor(Math.log10(bruto)));
            double n = bruto / p;
            return (n < 1.5 ? 1 : n < 3.5 ? 2 : n < 7.5 ? 5 : 10) * p;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();

            Shape fundo = new RoundRectangle2D.Float(0, 0, w - 1, h - 1, 16, 16);
            g2.setColor(est.cartao);
            g2.fill(fundo);
            g2.clip(fundo);

            // grelha
            double passo = passoGrelha();
            Color grelha = misturar(est.cartao, est.texto, 0.10f);
            Color eixo = misturar(est.cartao, est.texto, 0.55f);
            g2.setFont(new Font(est.fonte, Font.PLAIN, Math.max(11, est.tamanho - 4)));
            FontMetrics fm = g2.getFontMetrics();
            double x0 = Math.ceil(paraX(0) / passo) * passo;
            for (double x = x0; x <= paraX(w); x += passo) {
                int px = (int) Math.round(ecraX(x));
                g2.setColor(grelha);
                g2.drawLine(px, 0, px, h);
            }
            double passoY = passoGrelhaY();
            double y0 = Math.ceil(paraY(h) / passoY) * passoY;
            for (double y = y0; y <= paraY(0); y += passoY) {
                int py = (int) Math.round(ecraY(y));
                g2.setColor(grelha);
                g2.drawLine(0, py, w, py);
            }

            // eixos (presos à borda quando saem da vista) e números
            int ex = (int) Math.round(Math.max(0, Math.min(w - 1, ecraX(0))));
            int ey = (int) Math.round(Math.max(0, Math.min(h - 1, ecraY(0))));
            g2.setColor(eixo);
            g2.setStroke(new BasicStroke(1.5f));
            g2.drawLine(0, ey, w, ey);
            g2.drawLine(ex, 0, ex, h);
            g2.setColor(misturar(est.texto, est.cartao, 0.25f));
            for (double x = x0; x <= paraX(w); x += passo) {
                if (Math.abs(x) < passo / 2) continue;
                String s = Calculadora.formatar(Math.rint(x / passo) * passo);
                int px = (int) Math.round(ecraX(x));
                int ty = ey + fm.getAscent() + 3;
                if (ty > h - 2) ty = ey - 4;
                g2.drawString(s, px - fm.stringWidth(s) / 2, ty);
            }
            for (double y = y0; y <= paraY(0); y += passoY) {
                if (Math.abs(y) < passoY / 2) continue;
                String s = Calculadora.formatar(Math.rint(y / passoY) * passoY);
                int py = (int) Math.round(ecraY(y));
                int tx = ex + 5;
                if (tx + fm.stringWidth(s) > w - 2) tx = ex - fm.stringWidth(s) - 5;
                g2.drawString(s, tx, py + fm.getAscent() / 2 - 1);
            }

            // curvas: um ponto por pixel e mais pontos onde a curva é inclinada (para ficar lisa);
            // corta a linha nas descontinuidades (ex.: 1/x em 0)
            g2.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            ArrayList<double[]> pontos = new ArrayList<>();      // zeros, mínimos, máximos e corte no eixo y
            for (int i = 0; i < funcoes.size(); i++) {
                Calculadora.Expressao f = funcoes.get(i);
                if (f == null) continue;
                g2.setColor(corFuncao(i));
                Path2D caminho = new Path2D.Double();
                boolean aDesenhar = false;
                double ultimoY = 0, ultimoPx = 0, ultimoValor = Double.NaN, ultimaSubida = Double.NaN;
                for (int px = 0; px <= w; px++) {
                    double y = f.valor(paraX(px));
                    if (Double.isNaN(y) || Double.isInfinite(y)) { aDesenhar = false; ultimoValor = Double.NaN; ultimaSubida = Double.NaN; continue; }
                    double py = ecraY(y);
                    if (py < -h * 4 || py > h * 5) { aDesenhar = false; ultimoValor = Double.NaN; ultimaSubida = Double.NaN; continue; }
                    if (aDesenhar && Math.abs(py - ultimoY) > h * 1.5) aDesenhar = false;
                    if (aDesenhar) {
                        // troço inclinado: pontos intermédios para não aparecerem "bicos"
                        int partes = (int) Math.min(24, Math.abs(py - ultimoY) / 2);
                        for (int k = 1; k < partes; k++) {
                            double sx = ultimoPx + (px - ultimoPx) * (double) k / partes;
                            double sy = f.valor(paraX(0) + sx * unidadePorPixel());
                            if (finito(sy)) caminho.lineTo(sx, ecraY(sy));
                        }
                        caminho.lineTo(px, py);
                    } else {
                        caminho.moveTo(px, py);
                    }
                    // pontos especiais, marcados como na NumWorks
                    if (finito(ultimoValor)) {
                        if (y == 0 || (Math.signum(y) != Math.signum(ultimoValor) && Math.abs(py - ultimoY) < h)) {
                            double xz = paraX(px - 1) + unidadePorPixel() * Math.abs(ultimoValor) / Math.max(1e-300, Math.abs(ultimoValor) + Math.abs(y));
                            pontos.add(new double[]{ecraX(xz), ecraY(0), i});
                        }
                        double subida = y - ultimoValor;
                        if (finito(ultimaSubida) && subida != 0 && Math.signum(subida) != Math.signum(ultimaSubida)) {
                            pontos.add(new double[]{px - 1, ultimoY, i});
                        }
                        ultimaSubida = subida;
                    }
                    if (px == (int) Math.round(ecraX(0))) pontos.add(new double[]{px, py, i});
                    aDesenhar = true;
                    ultimoY = py;
                    ultimoPx = px;
                    ultimoValor = y;
                }
                g2.draw(caminho);
            }
            g2.setStroke(new BasicStroke(1.5f));
            // com muitos pontos (ex.: sin(x) com a vista afastada) as bolinhas atrapalham: só se mostram até 12 por curva
            int[] porCurva = new int[funcoes.size()];
            for (double[] pt : pontos) porCurva[(int) pt[2]]++;
            for (double[] pt : pontos) {
                if (porCurva[(int) pt[2]] > 12) continue;
                g2.setColor(est.cartao);
                g2.fill(new Ellipse2D.Double(pt[0] - 4.5, pt[1] - 4.5, 9, 9));
                g2.setColor(misturar(corFuncao((int) pt[2]), est.texto, 0.45f));
                g2.fill(new Ellipse2D.Double(pt[0] - 3.5, pt[1] - 3.5, 7, 7));
            }

            Font fonteInfo = new Font(est.fonte, Font.PLAIN, Math.max(12, est.tamanho - 2));
            g2.setFont(fonteInfo);
            fm = g2.getFontMetrics();

            // rato perto de uma curva: bolinha a mostrar onde o clique põe o cursor
            if (rato != null && arrasto == null) {
                double x = paraX(rato.x);
                for (int i = 0; i < funcoes.size(); i++) {
                    if (funcoes.get(i) == null) continue;
                    double y = funcoes.get(i).valor(x);
                    if (!finito(y) || Math.abs(ecraY(y) - rato.y) > 14) continue;
                    double py = ecraY(y);
                    g2.setStroke(new BasicStroke(2f));
                    g2.setColor(corFuncao(i));
                    g2.draw(new Ellipse2D.Double(rato.x - 5, py - 5, 10, 10));
                    break;
                }
            }

            // cursor na curva: linhas tracejadas até aos eixos e um ponto
            if (cursorAtivo()) {
                double y = valorCursor();
                Color cor = corFuncao(curva);
                double px = ecraX(cursorX);
                if (finito(y)) {
                    double py = ecraY(y);
                    g2.setColor(new Color(cor.getRed(), cor.getGreen(), cor.getBlue(), 150));
                    g2.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[]{5, 4}, 0));
                    g2.draw(new Line2D.Double(px, py, px, ey));
                    g2.draw(new Line2D.Double(px, py, ex, py));
                    g2.setColor(est.cartao);
                    g2.fill(new Ellipse2D.Double(px - 7, py - 7, 14, 14));
                    g2.setColor(cor);
                    g2.fill(new Ellipse2D.Double(px - 5, py - 5, 10, 10));
                } else {
                    g2.setColor(new Color(cor.getRed(), cor.getGreen(), cor.getBlue(), 150));
                    g2.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[]{5, 4}, 0));
                    g2.draw(new Line2D.Double(px, 0, px, h));
                }

                // caixa em baixo: nome da curva, x, y e o declive (f'(x)) nesse ponto
                String nome = nomeFuncao(curva) + "(x)";
                String yTxt = finito(y) ? Calculadora.formatar(limpar(y)) : "—";
                double dv = derivada(funcoes.get(curva), cursorX);
                String info = "x = " + Calculadora.formatar(limpar(cursorX)) + "    y = " + yTxt
                        + (finito(dv) ? "    " + nomeFuncao(curva) + "′(x) = " + Calculadora.formatar(limpar(dv)) : "");
                int largura = fm.stringWidth(nome) + 14 + fm.stringWidth(info) + 24;
                int alto = fm.getHeight() + 10;
                int bx = 8, by = h - alto - 8;
                g2.setColor(misturar(est.cartao, est.fundo, 0.35f));
                g2.fillRoundRect(bx, by, largura, alto, 10, 10);
                g2.setColor(cor);
                g2.setFont(fonteInfo.deriveFont(Font.BOLD));
                g2.drawString(nome, bx + 12, by + 5 + fm.getAscent());
                g2.setFont(fonteInfo);
                g2.setColor(est.texto);
                g2.drawString(info, bx + 12 + fm.stringWidth(nome) + 14, by + 5 + fm.getAscent());
            }

            // resultado do último cálculo (ou "nada encontrado"), por cima da caixa
            if (etiqueta != null) {
                int alto = fm.getHeight() + 8;
                int by = h - (fm.getHeight() + 10) - 8 - alto - 6;
                int largura = fm.stringWidth(etiqueta) + 20;
                g2.setColor(etiquetaErro ? new Color(239, 68, 68) : (cursorAtivo() ? corFuncao(curva) : est.destaque));
                g2.fillRoundRect(8, by, largura, alto, 10, 10);
                g2.setColor(Color.WHITE);
                g2.setFont(fonteInfo.deriveFont(Font.BOLD));
                g2.drawString(etiqueta, 18, by + 4 + fm.getAscent());
                g2.setFont(fonteInfo);
            }

            // coordenadas debaixo do rato (canto de cima)
            if (rato != null) {
                String s = "x = " + Calculadora.formatar(arred(paraX(rato.x))) + "   y = " + Calculadora.formatar(arred(paraY(rato.y)));
                g2.setColor(misturar(est.cartao, est.fundo, 0.3f));
                g2.fillRoundRect(8, 8, fm.stringWidth(s) + 16, fm.getHeight() + 6, 10, 10);
                g2.setColor(misturar(est.texto, est.cartao, 0.2f));
                g2.drawString(s, 16, 11 + fm.getAscent());
            }
            g2.dispose();

            // a curva do cursor pode ter mudado (setas ↑ ↓ ou clique): o "f(x) =" da barra acompanha
            SwingUtilities.invokeLater(PainelCalculadora.this::atualizarValorY);

            // contorno (mais forte com o foco do teclado)
            Graphics2D g3 = (Graphics2D) g.create();
            g3.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g3.setColor(isFocusOwner() ? est.destaque : est.borda);
            g3.setStroke(new BasicStroke(isFocusOwner() ? 2f : 1f));
            g3.draw(new RoundRectangle2D.Float(1, 1, w - 3, h - 3, 16, 16));
            g3.dispose();
        }

        // arredonda à precisão do ecrã para não mostrar 0.30000000004
        private double arred(double v) {
            double u = unidadePorPixel();
            double casas = Math.pow(10, Math.floor(Math.log10(u)));
            return Math.rint(v / casas) * casas;
        }
    }

    // ===================== EQUAÇÕES =====================
    private JPanel construirEquacoes() {
        JPanel campos = new JPanel(new GridLayout(3, 1, 0, 6));
        campos.setOpaque(false);
        String[] iniciais = {"", "", ""};
        for (int i = 0; i < 3; i++) {
            camposEquacao[i] = new Campo();
            camposEquacao[i].setText(iniciais[i]);
            final int n = i;
            camposEquacao[i].addActionListener(e -> resolver());
            camposEquacao[i].addKeyListener(new KeyAdapter() {
                @Override
                public void keyPressed(KeyEvent e) {
                    if (e.getKeyCode() == KeyEvent.VK_DOWN && n < 2) { camposEquacao[n + 1].requestFocusInWindow(); e.consume(); }
                    else if (e.getKeyCode() == KeyEvent.VK_UP && n > 0) { camposEquacao[n - 1].requestFocusInWindow(); e.consume(); }
                }
            });
            campos.add(camposEquacao[i]);
        }

        btnResolver = new Botao(false);
        btnResolver.setFocusable(false);
        btnResolver.addActionListener(e -> resolver());

        JPanel topo = new JPanel(new BorderLayout(10, 0));
        topo.setOpaque(false);
        topo.add(campos, BorderLayout.CENTER);
        JPanel b = new JPanel(new BorderLayout());
        b.setOpaque(false);
        b.add(btnResolver, BorderLayout.SOUTH);
        topo.add(b, BorderLayout.EAST);

        painelSolucoes = new JPanel();
        painelSolucoes.setLayout(new BoxLayout(painelSolucoes, BoxLayout.Y_AXIS));
        painelSolucoes.setOpaque(false);
        JPanel envolvente = new JPanel(new BorderLayout());
        envolvente.setOpaque(false);
        envolvente.add(painelSolucoes, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(envolvente);
        scroll.getVerticalScrollBar().setUnitIncrement(16);

        JPanel centro = new JPanel(new BorderLayout(0, 12));
        centro.setOpaque(false);
        centro.add(topo, BorderLayout.NORTH);
        centro.add(scroll, BorderLayout.CENTER);
        JPanel teclado = criarTeclado(camposEquacao,
                new String[][]{{"◀", "#esq"}, {"▶", "#dir"}, {"x", "x"}, {"y", "y"}, {"z", "z"}, {"=", "="}},
                this::resolver);
        return pagina(centro, dica(), teclado);
    }

    private void resolver() {
        ArrayList<String> linhas = new ArrayList<>();
        try {
            linhas = new SolucionadorEquacoes(motor).resolver(textosEquacoes(), t);
        } catch (Calculadora.ErroSintaxe e) {
            linhas.add("!" + t.get("calcSyntax"));
        }
        painelSolucoes.removeAll();
        for (String l : linhas) {
            boolean erro = l.startsWith("!"), nota = l.startsWith("~");
            JLabel lbl = new JLabel(erro || nota ? l.substring(1) : l);
            lbl.setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 14));
            lbl.setAlignmentX(Component.LEFT_ALIGNMENT);
            if (erro) {
                lbl.setForeground(new Color(239, 68, 68));
                lbl.setFont(new Font(est.fonte, Font.BOLD, est.tamanho + 1));
            } else if (nota) {
                lbl.setForeground(misturar(est.texto, est.fundo, 0.4f));
                lbl.setFont(new Font(est.fonte, Font.ITALIC, Math.max(12, est.tamanho - 2)));
            } else {
                lbl.setForeground(est.resultado);
                lbl.setFont(new Font(est.fonte, Font.BOLD, est.tamanho + 4));
            }
            painelSolucoes.add(lbl);
        }
        painelSolucoes.revalidate();
        painelSolucoes.repaint();
        guardarEquacoes(linhas);
    }

    private String[] textosEquacoes() {
        String[] r = new String[3];
        for (int i = 0; i < 3; i++) r[i] = camposEquacao[i].getText();
        return r;
    }

    // ===================== TABELA PERIÓDICA =====================
    // ===================== XÉNON =====================
    // simulação do iodo-135 e do xénon-135 num RBMK-1000, com os valores reais:
    //   dI/dt = γI·R − λI·I
    //   dX/dt = γX·R + λI·I − λX·X − σφ·X        (R e σφ proporcionais à potência)
    // começa em equilíbrio na "potência antes" e muda para a "potência depois" no instante 0.
    // 100 % = xénon de equilíbrio a 3200 MWt (o "normal" do reator a plena potência).
    private static final double XE_POTENCIA_NOMINAL = 3200;               // MWt
    private static final double XE_LAMBDA_I = Math.log(2) / 6.57;         // iodo-135: meia-vida 6,57 h
    private static final double XE_LAMBDA_X = Math.log(2) / 9.14;         // xénon-135: meia-vida 9,14 h
    private static final double XE_GAMA_I = 0.0639, XE_GAMA_X = 0.00237;  // rendimentos da fissão do U-235
    private static final double XE_QUEIMA = 0.29;                          // σ·φ a plena potência (por hora)
    private static final double XE_PASSO = 0.02;                           // passo da simulação (h)

    private Campo campoXeAntes, campoXeDepois, campoXeHoras;
    private JLabel lblXeAntes, lblXeDepois, lblXeHoras, lblXeErro;
    private final JLabel[] nomesXe = new JLabel[3], valoresXe = new JLabel[3];
    private JPanel cartaoXe;
    private GraficoXenon graficoXe;

    // xénon de equilíbrio (em % do normal) para uma fração da potência nominal
    private static double xenonEquilibrio(double p) {
        double x = (XE_GAMA_I + XE_GAMA_X) * p / (XE_LAMBDA_X + XE_QUEIMA * p);
        double normal = (XE_GAMA_I + XE_GAMA_X) / (XE_LAMBDA_X + XE_QUEIMA);
        return 100 * x / normal;
    }

    // curva do xénon (em %) de 0 até "horas", um ponto por cada passo
    private static double[] simularXenon(double p0, double p1, double horas) {
        double normal = (XE_GAMA_I + XE_GAMA_X) / (XE_LAMBDA_X + XE_QUEIMA);
        double iodo = XE_GAMA_I * p0 / XE_LAMBDA_I;
        double xe = (XE_GAMA_I + XE_GAMA_X) * p0 / (XE_LAMBDA_X + XE_QUEIMA * p0);
        int n = (int) Math.round(horas / XE_PASSO);
        double[] r = new double[n + 1];
        r[0] = 100 * xe / normal;
        for (int k = 1; k <= n; k++) {
            // Runge-Kutta de 4.ª ordem (com a potência já na "depois")
            double[] a = derivadas(iodo, xe, p1);
            double[] b = derivadas(iodo + a[0] * XE_PASSO / 2, xe + a[1] * XE_PASSO / 2, p1);
            double[] c = derivadas(iodo + b[0] * XE_PASSO / 2, xe + b[1] * XE_PASSO / 2, p1);
            double[] d = derivadas(iodo + c[0] * XE_PASSO, xe + c[1] * XE_PASSO, p1);
            iodo += XE_PASSO / 6 * (a[0] + 2 * b[0] + 2 * c[0] + d[0]);
            xe += XE_PASSO / 6 * (a[1] + 2 * b[1] + 2 * c[1] + d[1]);
            r[k] = 100 * xe / normal;
        }
        return r;
    }

    private static double[] derivadas(double iodo, double xe, double p) {
        return new double[]{
            XE_GAMA_I * p - XE_LAMBDA_I * iodo,
            XE_GAMA_X * p + XE_LAMBDA_I * iodo - XE_LAMBDA_X * xe - XE_QUEIMA * p * xe
        };
    }

    private JPanel construirXenon() {
        JPanel conteudo = new JPanel(new BorderLayout(0, 12));
        conteudo.setOpaque(false);

        // os 3 valores lado a lado
        JPanel campos = new JPanel(new GridLayout(2, 3, 12, 4));
        campos.setOpaque(false);
        lblXeAntes = new JLabel();
        lblXeDepois = new JLabel();
        lblXeHoras = new JLabel();
        campos.add(lblXeAntes);
        campos.add(lblXeDepois);
        campos.add(lblXeHoras);
        campoXeAntes = new Campo();
        campoXeDepois = new Campo();
        campoXeHoras = new Campo();
        campoXeAntes.setText("3200");
        campoXeDepois.setText("1600");
        campoXeHoras.setText("10");
        campos.add(campoXeAntes);
        campos.add(campoXeDepois);
        campos.add(campoXeHoras);

        JPanel topo = new JPanel(new BorderLayout(0, 8));
        topo.setOpaque(false);
        topo.add(campos, BorderLayout.NORTH);
        lblXeErro = new JLabel(" ");
        lblXeErro.setVisible(false);
        topo.add(lblXeErro, BorderLayout.CENTER);

        // resultados: xénon agora · pico · novo equilíbrio
        cartaoXe = new JPanel(new GridLayout(1, 3, 0, 0));
        for (int i = 0; i < 3; i++) {
            JPanel bloco = new JPanel(new GridLayout(2, 1));
            bloco.setOpaque(false);
            bloco.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
            nomesXe[i] = new JLabel();
            valoresXe[i] = new JLabel(" ");
            bloco.add(nomesXe[i]);
            bloco.add(valoresXe[i]);
            cartaoXe.add(bloco);
        }
        topo.add(cartaoXe, BorderLayout.SOUTH);
        conteudo.add(topo, BorderLayout.NORTH);

        graficoXe = new GraficoXenon();
        conteudo.add(graficoXe, BorderLayout.CENTER);

        DocumentListener ouvinte = new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { atualizarXenon(); }
            public void removeUpdate(DocumentEvent e) { atualizarXenon(); }
            public void changedUpdate(DocumentEvent e) { atualizarXenon(); }
        };
        for (Campo f : new Campo[]{campoXeAntes, campoXeDepois, campoXeHoras}) f.getDocument().addDocumentListener(ouvinte);
        campoXeAntes.addActionListener(e -> campoXeDepois.requestFocusInWindow());
        campoXeDepois.addActionListener(e -> campoXeHoras.requestFocusInWindow());
        campoXeHoras.addActionListener(e -> { guardarXenon(); campoXeAntes.requestFocusInWindow(); });
        return pagina(conteudo, dica());
    }

    private static double lerNumeroXe(String s) {
        try {
            return Double.parseDouble(s.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            return Double.NaN;
        }
    }

    private void atualizarXenon() {
        if (campoXeAntes == null || est == null || est.cartao == null || t == null) return;   // ainda sem tema ou textos
        // cores e letra
        cartaoXe.setOpaque(true);
        cartaoXe.setBackground(est.cartao);
        cartaoXe.setBorder(BorderFactory.createLineBorder(est.borda));
        Font nomeF = new Font(est.fonte, Font.PLAIN, Math.max(12, est.tamanho - 3));
        Font valorF = new Font(est.fonte, Font.BOLD, est.tamanho + 4);
        for (JLabel l : nomesXe) { l.setFont(nomeF); l.setForeground(misturar(est.texto, est.cartao, 0.35f)); }
        for (JLabel l : valoresXe) { l.setFont(valorF); l.setForeground(est.resultado); }
        lblXeErro.setForeground(new Color(239, 68, 68));
        lblXeErro.setFont(new Font(est.fonte, Font.BOLD, est.tamanho));

        double antes = lerNumeroXe(campoXeAntes.getText());
        double depois = lerNumeroXe(campoXeDepois.getText());
        double horas = lerNumeroXe(campoXeHoras.getText());
        boolean ok = antes >= 0 && antes <= XE_POTENCIA_NOMINAL && depois >= 0 && depois <= XE_POTENCIA_NOMINAL
                && horas >= 0 && horas <= 72;
        lblXeErro.setText(ok ? " " : t.get("xeInvalid"));
        lblXeErro.setVisible(!ok);
        if (!ok) {
            for (JLabel l : valoresXe) l.setText("—");
            graficoXe.definir(null, 0, 0, 0, -1);
            return;
        }

        double p0 = antes / XE_POTENCIA_NOMINAL, p1 = depois / XE_POTENCIA_NOMINAL;
        double fim = Math.max(48, Math.ceil((horas + 12) / 12) * 12);          // o gráfico mostra pelo menos 48 h
        double[] curva = simularXenon(p0, p1, fim);
        double eq = xenonEquilibrio(p1);
        double agora = curva[(int) Math.round(horas / XE_PASSO)];

        // pico: o máximo da curva, se ficar acima do início e do novo equilíbrio
        int iPico = 0;
        for (int k = 1; k < curva.length; k++) if (curva[k] > curva[iPico]) iPico = k;
        boolean temPico = iPico > 0 && curva[iPico] > Math.max(curva[0], eq) + 0.5;

        // quando chega ao novo equilíbrio (a menos de 2 pontos percentuais, até ao fim do gráfico)
        int iEq = -1;
        for (int k = curva.length - 1; k >= 0; k--) {
            if (Math.abs(curva[k] - eq) > 2) { iEq = k + 1; break; }
            if (k == 0) iEq = 0;
        }

        valoresXe[0].setText(String.format("%.0f %%", agora));
        valoresXe[1].setText(temPico ? String.format("%.0f %%  ·  %s h", curva[iPico], formatarHoras(iPico * XE_PASSO)) : t.get("xeNoPeak"));
        String quando = iEq >= 0 && iEq < curva.length ? "  ·  ≈ " + formatarHoras(iEq * XE_PASSO) + " h" : "";
        valoresXe[2].setText(String.format("%.0f %%", eq) + quando);
        valoresXe[1].setFont(temPico ? valoresXe[1].getFont() : new Font(est.fonte, Font.BOLD, est.tamanho - 1));
        graficoXe.definir(curva, fim, horas, eq, temPico ? iPico : -1);
    }

    private static String formatarHoras(double h) {
        return h < 10 ? String.format("%.1f", h).replace('.', ',') : String.valueOf(Math.round(h));
    }

    // gráfico do xénon (em % do normal) ao longo das horas
    private class GraficoXenon extends JComponent {
        private double[] curva;
        private double fim, agora, equilibrio;
        private int iPico = -1;

        GraficoXenon() {
            setPreferredSize(new Dimension(300, 220));
        }

        void definir(double[] curva, double fim, double agora, double equilibrio, int iPico) {
            this.curva = curva;
            this.fim = fim;
            this.agora = agora;
            this.equilibrio = equilibrio;
            this.iPico = iPico;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            g2.setColor(est.cartao);
            g2.fill(new RoundRectangle2D.Float(0, 0, w - 1, h - 1, 14, 14));
            g2.setColor(est.borda);
            g2.draw(new RoundRectangle2D.Float(0, 0, w - 1, h - 1, 14, 14));
            if (curva == null || t == null || est.cartao == null) { g2.dispose(); return; }

            Font pequena = new Font(est.fonte, Font.PLAIN, Math.max(11, est.tamanho - 4));
            g2.setFont(pequena);
            FontMetrics fm = g2.getFontMetrics();
            int esq = fm.stringWidth("000 %") + 16, dir = fm.stringWidth("72 h") / 2 + 10, cima = 16, baixo = fm.getHeight() + 14;
            int gw = w - esq - dir, gh = h - cima - baixo;
            if (gw < 40 || gh < 40) { g2.dispose(); return; }

            double max = 0;
            for (double v : curva) max = Math.max(max, v);
            max = Math.max(max, Math.max(equilibrio, 100));
            double passoY = max > 300 ? 100 : 50;
            double topo = Math.ceil(max * 1.05 / passoY) * passoY;

            // grelha e eixos
            Color grelha = misturar(est.borda, est.cartao, 0.4f);
            Color textoSuave = misturar(est.texto, est.cartao, 0.4f);
            for (double v = 0; v <= topo + 0.1; v += passoY) {
                int y = cima + (int) Math.round(gh * (1 - v / topo));
                g2.setColor(grelha);
                g2.drawLine(esq, y, esq + gw, y);
                g2.setColor(textoSuave);
                String s = Math.round(v) + " %";
                g2.drawString(s, esq - 8 - fm.stringWidth(s), y + fm.getAscent() / 2 - 2);
            }
            for (int hh = 0; hh <= fim + 0.01; hh += 12) {
                int x = esq + (int) Math.round(gw * hh / fim);
                g2.setColor(grelha);
                g2.drawLine(x, cima, x, cima + gh);
                g2.setColor(textoSuave);
                String s = hh + " h";
                g2.drawString(s, x - fm.stringWidth(s) / 2, cima + gh + fm.getAscent() + 6);
            }

            // novo equilíbrio (tracejado)
            int yEq = cima + (int) Math.round(gh * (1 - equilibrio / topo));
            g2.setColor(misturar(est.texto, est.cartao, 0.5f));
            g2.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[]{6, 5}, 0));
            g2.drawLine(esq, yEq, esq + gw, yEq);

            // curva do xénon
            Path2D c = new Path2D.Double();
            for (int k = 0; k < curva.length; k++) {
                double x = esq + gw * (k * XE_PASSO) / fim;
                double y = cima + gh * (1 - curva[k] / topo);
                if (k == 0) c.moveTo(x, y); else c.lineTo(x, y);
            }
            g2.setColor(est.destaque);
            g2.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.draw(c);

            // pico
            if (iPico >= 0) {
                double x = esq + gw * (iPico * XE_PASSO) / fim, y = cima + gh * (1 - curva[iPico] / topo);
                g2.setColor(est.destaque);
                g2.fill(new java.awt.geom.Ellipse2D.Double(x - 5, y - 5, 10, 10));
            }

            // agora (linha vertical e ponto)
            int ia = (int) Math.round(agora / XE_PASSO);
            double xa = esq + gw * agora / fim, ya = cima + gh * (1 - curva[ia] / topo);
            g2.setColor(est.resultado);
            g2.setStroke(new BasicStroke(1.5f));
            g2.drawLine((int) xa, cima, (int) xa, cima + gh);
            g2.fill(new java.awt.geom.Ellipse2D.Double(xa - 6, ya - 6, 12, 12));
            g2.setFont(new Font(est.fonte, Font.BOLD, Math.max(11, est.tamanho - 3)));
            String s = t.get("xeNowMark");
            int sx = (int) xa + 6;
            if (sx + g2.getFontMetrics().stringWidth(s) > esq + gw) sx = (int) xa - 6 - g2.getFontMetrics().stringWidth(s);
            g2.drawString(s, sx, cima + g2.getFontMetrics().getAscent());
            g2.dispose();
        }
    }

    private JPanel construirTabela() {
        tabela = new TabelaPeriodica();
        return pagina(tabela, dica());
    }

    // a tabela precisa das cores e do tipo de letra atuais
    class TabelaPeriodica extends TabelaPeriodicaBase {
        TabelaPeriodica() { super(); }
        @Override Estilo estilo() { return est; }
    }
}
