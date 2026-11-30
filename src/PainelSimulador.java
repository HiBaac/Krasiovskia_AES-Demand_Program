import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import javax.swing.*;

// ===================== SIMULADOR DE RELÉS =====================
// 0. alimentação elétrica da Unit 3 — o diagrama do jogo ("Normal power supply diagram"):
//    disjuntores que se abrem/fecham, rede, turbogeradores TG-5/TG-6 e diesel DG-1..3
// 1 a 4: como funcionam os relés de uma sala de controlo, com esquemas "em escada" (ladder):
// à esquerda a fase (+), à direita o neutro (−), e cada linha é um circuito.
// Onde passa corrente, o fio fica com a cor de destaque; onde não passa, fica cinzento.
//   1. relé simples      — a bobina K1 muda um contacto NA e um NF
//   2. auto-retenção     — START / STOP, como no arranque de uma bomba
//   3. lógica E / OU     — contactos em série e em paralelo (encravamentos)
//   4. proteção          — relé de sobrecorrente que dispara e fica disparado até ao RESET
// 5. turbogerador TG-5 (SimTurbina): arranque da turbina, excitação e sincronização com a rede
//    (aparece em 2.º lugar nos separadores, logo a seguir à alimentação)
public class PainelSimulador extends JPanel {

    private PainelCalculadora.Estilo est;
    private Map<String, String> t;
    private int cenario = 0;

    // ---------- estado dos circuitos ----------
    private boolean s1;                       // 1: interruptor S1
    private boolean start, stop, k1Ret;       // 2: botões (enquanto carregados) e K1 com auto-retenção
    private boolean a, b;                     // 3: interruptores A e B
    private boolean motor;                    // 4: interruptor do motor
    private int corrente = 60;                // 4: corrente do motor (% da nominal)
    private boolean disparo;                  // 4: o relé de proteção F disparou (fica até ao RESET)

    private final PainelCalculadora.Botao[] botoesCenario = new PainelCalculadora.Botao[6];
    private final Alimentacao alim = new Alimentacao();
    private final SimTurbina turbina = new SimTurbina(() -> { if (cenario == 5) this.esquema.repaint(); });
    private final PainelCalculadora.Botao btnEcraInteiro = new PainelCalculadora.Botao(true);
    private final PainelCalculadora.Botao btnAjuda = new PainelCalculadora.Botao(true);   // ℹ abre a explicação
    private final JPanel rodape = new JPanel(new BorderLayout(12, 0));                     // comandos + ℹ + ⛶
    private JDialog ecraInteiro;                  // o simulador em ecrã inteiro (null = fechado)
    private final JLabel lblTituloEcra = new JLabel();
    private final Esquema esquema = new Esquema();
    private final CardLayout cartoesControlos = new CardLayout();
    private final JPanel controlos = new JPanel(cartoesControlos);
    private final List<PainelCalculadora.Botao> botoesControlo = new ArrayList<>();
    private final JLabel lblCorrente = new JLabel();
    private final JSlider sliderCorrente = new JSlider(0, 150, 60);

    private static final String[] NOMES = {"simPower", "simBasic", "simLatch", "simLogic", "simProt", "simTurb"};
    private static final String[] TEXTOS = {"simPowerTxt", "simBasicTxt", "simLatchTxt", "simLogicTxt", "simProtTxt", "simTurbTxt"};
    // ordem dos separadores: alimentação, turbogerador e depois os relés
    private static final int[] ORDEM = {0, 5, 1, 2, 3, 4};

    public PainelSimulador() {
        super(new BorderLayout(0, 12));
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));

        // escolha da situação
        JPanel escolha = new JPanel(new GridLayout(1, 6, 8, 0));
        escolha.setOpaque(false);
        for (int i = 0; i < 6; i++) {
            final int n = ORDEM[i];
            botoesCenario[i] = new PainelCalculadora.Botao(true);
            botoesCenario[i].setFocusable(false);
            botoesCenario[i].addActionListener(e -> mudarCenario(n));
            escolha.add(botoesCenario[i]);
        }
        // ⛶ ecrã inteiro: o esquema e os comandos passam para uma janela do tamanho do monitor
        btnEcraInteiro.setFocusable(false);
        btnEcraInteiro.addActionListener(e -> alternarEcraInteiro());
        // ℹ a explicação de cada situação abre num balão (assim o esquema fica maior)
        btnAjuda.setFocusable(false);
        btnAjuda.addActionListener(e -> mostrarAjuda());
        // ℹ e ⛶ ficam ao lado dos separadores, só com o símbolo (o nome aparece ao passar o rato)
        JPanel extras = new JPanel(new GridLayout(1, 2, 8, 0));
        extras.setOpaque(false);
        extras.add(btnAjuda);
        extras.add(btnEcraInteiro);
        JPanel topo = new JPanel(new BorderLayout(8, 10));
        topo.setOpaque(false);
        topo.add(escolha, BorderLayout.CENTER);
        topo.add(extras, BorderLayout.EAST);
        add(topo, BorderLayout.NORTH);
        add(esquema, BorderLayout.CENTER);

        // controlos de cada situação
        controlos.setOpaque(false);
        controlos.add(alim.controlos(), "0");
        controlos.add(linhaControlos(interruptor("S1", () -> s1, v -> s1 = v)), "1");
        controlos.add(linhaControlos(pressao("START", v -> start = v), pressao("STOP", v -> stop = v)), "2");
        controlos.add(linhaControlos(interruptor("A", () -> a, v -> a = v), interruptor("B", () -> b, v -> b = v)), "3");
        PainelCalculadora.Botao reset = pressao("RESET", v -> { if (v && corrente <= 100) disparo = false; });
        sliderCorrente.setOpaque(false);
        sliderCorrente.addChangeListener(e -> { corrente = sliderCorrente.getValue(); atualizar(); });
        JPanel corrPainel = new JPanel(new BorderLayout(8, 0));
        corrPainel.setOpaque(false);
        lblCorrente.setPreferredSize(new Dimension(90, 20));
        corrPainel.add(lblCorrente, BorderLayout.WEST);
        corrPainel.add(sliderCorrente, BorderLayout.CENTER);
        JPanel prot = new JPanel(new BorderLayout(12, 0));
        prot.setOpaque(false);
        prot.add(linhaControlos(interruptor("S1", () -> motor, v -> motor = v), reset), BorderLayout.WEST);
        prot.add(corrPainel, BorderLayout.CENTER);
        controlos.add(prot, "4");
        controlos.add(turbina.controlos(), "5");
        rodape.setOpaque(false);
        rodape.add(controlos, BorderLayout.CENTER);
        add(rodape, BorderLayout.SOUTH);

        atualizar();
    }

    private JPanel linhaControlos(JComponent... cs) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        p.setOpaque(false);
        for (JComponent c : cs) p.add(c);
        return p;
    }

    // interruptor: cada clique liga / desliga
    private PainelCalculadora.Botao interruptor(String nome, BooleanSupplier estado, java.util.function.Consumer<Boolean> mudar) {
        PainelCalculadora.Botao bt = new PainelCalculadora.Botao(true);
        bt.setText(nome);
        bt.setFocusable(false);
        bt.putClientProperty("interruptor", estado);
        bt.addActionListener(e -> { mudar.accept(!estado.getAsBoolean()); atualizar(); });
        botoesControlo.add(bt);
        return bt;
    }

    // botão de pressão: só está "carregado" enquanto se mantém o rato em baixo (como um botão real)
    private PainelCalculadora.Botao pressao(String nome, java.util.function.Consumer<Boolean> mudar) {
        PainelCalculadora.Botao bt = new PainelCalculadora.Botao(true);
        bt.setText(nome);
        bt.setFocusable(false);
        bt.addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) { mudar.accept(true); atualizar(); }
            @Override public void mouseReleased(MouseEvent e) { mudar.accept(false); atualizar(); }
        });
        botoesControlo.add(bt);
        return bt;
    }

    private void mudarCenario(int n) {
        cenario = n;
        cartoesControlos.show(controlos, String.valueOf(n));
        atualizarTextos();
        atualizar();
    }

    // a lógica de cada circuito (o esquema só mostra o que aqui se decide)
    private void atualizar() {
        k1Ret = !stop && (start || k1Ret);                 // auto-retenção
        if (corrente > 100) disparo = true;                 // sobrecorrente: o relé F dispara e fica disparado
        lblCorrente.setText("I = " + corrente + " %");
        if (est != null) {
            lblCorrente.setForeground(corrente > 100 ? new Color(239, 68, 68) : est.texto);
            pintarControlos();
        }
        esquema.repaint();
    }

    // ===================== EXPLICAÇÃO (ℹ) =====================
    // balão com o texto da situação escolhida, por baixo do botão; fecha ao clicar fora ou com Esc
    private void mostrarAjuda() {
        if (t == null || est == null) return;
        JLabel texto = new JLabel("<html><div style='width:460px'>" + t.get(TEXTOS[cenario]) + "</div></html>");
        texto.setFont(new Font(est.fonte, Font.PLAIN, est.tamanho));
        texto.setForeground(est.texto);
        JLabel titulo = new JLabel(t.get(NOMES[cenario]), new Simbolo(Simbolo.INFO), SwingConstants.LEADING);
        titulo.setIconTextGap(8);
        titulo.setFont(new Font(est.fonte, Font.BOLD, est.tamanho + 2));
        titulo.setForeground(est.texto);
        JPanel caixa = new JPanel(new BorderLayout(0, 8));
        caixa.setBackground(est.cartao);
        caixa.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        caixa.add(titulo, BorderLayout.NORTH);
        caixa.add(texto, BorderLayout.CENTER);
        JPopupMenu balao = new JPopupMenu();
        balao.setBackground(est.cartao);
        balao.setBorder(BorderFactory.createLineBorder(est.destaque, 2));
        balao.add(caixa);
        Dimension d = balao.getPreferredSize();
        balao.show(btnAjuda, btnAjuda.getWidth() - d.width, btnAjuda.getHeight() + 6);   // por baixo do botão
    }

    // ===================== ECRÃ INTEIRO =====================
    // o esquema e os comandos mudam-se para uma janela sem bordas do tamanho do monitor;
    // Esc (ou o botão) fecha e eles voltam para o sítio
    private void alternarEcraInteiro() {
        if (ecraInteiro != null) { ecraInteiro.dispose(); return; }
        Window dono = SwingUtilities.getWindowAncestor(this);
        if (dono == null) return;
        JDialog d = new JDialog(dono, Dialog.ModalityType.MODELESS);
        d.setUndecorated(true);

        PainelCalculadora.Botao sair = new PainelCalculadora.Botao(true);
        sair.setFocusable(false);
        sair.setText(t == null ? null : t.get("simFullExit"));
        sair.setIcon(new Simbolo(Simbolo.FECHAR));
        sair.setIconTextGap(8);
        sair.addActionListener(e -> d.dispose());
        if (est != null) {
            sair.setFont(new Font(est.fonte, Font.BOLD, est.tamanho));
            sair.setBackground(PainelCalculadora.misturar(est.campo, est.texto, 0.10f));
            sair.setForeground(est.texto);
            sair.setBorder(BorderFactory.createEmptyBorder(7, 14, 7, 14));
        }
        JPanel barra = new JPanel(new BorderLayout());
        barra.setOpaque(false);
        barra.add(lblTituloEcra, BorderLayout.WEST);
        barra.add(sair, BorderLayout.EAST);

        JPanel raiz = new JPanel(new BorderLayout(0, 12));
        raiz.setBackground(est != null ? est.fundo : Color.DARK_GRAY);
        raiz.setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));
        remove(esquema);
        remove(rodape);
        raiz.add(barra, BorderLayout.NORTH);
        raiz.add(esquema, BorderLayout.CENTER);
        raiz.add(rodape, BorderLayout.SOUTH);
        d.setContentPane(raiz);
        d.getRootPane().registerKeyboardAction(e -> d.dispose(), KeyStroke.getKeyStroke("ESCAPE"), JComponent.WHEN_IN_FOCUSED_WINDOW);
        d.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override public void windowClosed(java.awt.event.WindowEvent e) {
                raiz.removeAll();
                add(esquema, BorderLayout.CENTER);
                add(rodape, BorderLayout.SOUTH);
                ecraInteiro = null;
                atualizarTextos();
                revalidate();
                repaint();
            }
        });
        GraphicsConfiguration gc = dono.getGraphicsConfiguration();
        d.setBounds(gc != null ? gc.getBounds() : dono.getBounds());
        ecraInteiro = d;
        atualizarTextos();
        revalidate();
        repaint();
        d.setVisible(true);
        d.toFront();
    }

    // ===================== CHAMADO PELA JANELA PRINCIPAL =====================
    public void setTextos(Map<String, String> t) {
        this.t = t;
        atualizarTextos();
    }

    private void atualizarTextos() {
        if (t == null) return;
        for (int i = 0; i < 6; i++) botoesCenario[i].setText(t.get(NOMES[ORDEM[i]]));
        alim.setTextos(t);
        turbina.setTextos(t);
        btnEcraInteiro.setText(null);
        btnEcraInteiro.setIcon(new Simbolo(ecraInteiro == null ? Simbolo.ECRA : Simbolo.FECHAR));
        btnEcraInteiro.setToolTipText(ecraInteiro == null ? t.get("simFull") : t.get("simFullExit"));
        btnAjuda.setText(null);
        btnAjuda.setIcon(new Simbolo(Simbolo.INFO));
        btnAjuda.setToolTipText(t.get("simHelp"));
        lblTituloEcra.setText(t.get(NOMES[cenario]));
        if (est != null) pintarControlos();
    }

    public void aplicarEstilo(PainelCalculadora.Estilo e) {
        this.est = e;
        lblCorrente.setFont(new Font(e.fonte, Font.BOLD, e.tamanho));
        pintarControlos();
        esquema.repaint();
    }

    private void pintarControlos() {
        Font negrito = new Font(est.fonte, Font.BOLD, est.tamanho);
        for (PainelCalculadora.Botao b : new PainelCalculadora.Botao[]{btnEcraInteiro, btnAjuda}) {
            b.setFont(new Font(est.fonte, Font.BOLD, est.tamanho + 3));
            b.setBackground(est.campo);
            b.setForeground(est.texto);
            b.setBorder(BorderFactory.createEmptyBorder(6, 14, 6, 14));
        }
        lblTituloEcra.setFont(new Font(est.fonte, Font.BOLD, est.tamanho + 4));
        lblTituloEcra.setForeground(est.texto);
        alim.pintar(negrito);
        turbina.pintar(negrito, est);
        for (int i = 0; i < 6; i++) {
            boolean sel = ORDEM[i] == cenario;
            botoesCenario[i].setBackground(sel ? est.destaque : est.campo);
            botoesCenario[i].setForeground(sel ? est.destaqueTexto : est.texto);
            botoesCenario[i].setFont(negrito);
            botoesCenario[i].setBorder(BorderFactory.createEmptyBorder(9, 4, 9, 4));   // menos margem: o nome cabe inteiro
        }
        for (PainelCalculadora.Botao bt : botoesControlo) {
            Object s = bt.getClientProperty("interruptor");
            boolean ligado = s instanceof BooleanSupplier && ((BooleanSupplier) s).getAsBoolean();
            bt.setBackground(ligado ? est.destaque : PainelCalculadora.misturar(est.campo, est.texto, 0.10f));
            bt.setForeground(ligado ? est.destaqueTexto : est.texto);
            bt.setFont(negrito);
            bt.setPreferredSize(new Dimension(Math.max(90, bt.getFontMetrics(negrito).stringWidth(bt.getText()) + 36), 40));
        }
    }


    // ===================== ALIMENTAÇÃO ELÉTRICA DA UNIT 3 =====================
    // segue o "Normal power supply diagram of the Chernobyl NPP Unit 3" do jogo:
    //  rede ── transformador da unidade ── TG-5 / TG-6 Main Bus ── (TG-5 / TG-6, pelos Aux Bus)
    //  TG-5 Aux Transf. ── 5PA (bombas MCP-11..14) e 5PB (SUZ)
    //  TG-6 Aux Transf. ── 6PA (bombas MCP-21..24) e 6PB (iluminação da sala de controlo)
    //  reserva: PWA-3 e PWB-3, alimentados pela rede (PWA-3 / PWB-3 Transf.) ou pelos diesel DG-1..3
    // A corrente chega a um barramento se houver um caminho de disjuntores fechados até uma fonte ligada.
    private final class Alimentacao {
        // ---- disjuntores: id, nome ----
        private final String[][] DISJ = {
            {"M5", "TG-5 Main Bus"}, {"A5", "TG-5 Aux Bus"}, {"M6", "TG-6 Main Bus"}, {"A6", "TG-6 Aux Bus"},
            {"5PA", "5PA"}, {"5PB", "5PB"}, {"6PA", "6PA"}, {"6PB", "6PB"},
            {"L5A", "PWA-3–5PA"}, {"L5B", "PWB-3–5PB"}, {"L6A", "PWA-3–6PA"}, {"L6B", "PWB-3–6PB"},
            {"RA", "PWA-3 Transf."}, {"RB", "PWB-3 Transf."}, {"D1", "DG-1"}, {"D2", "DG-2"}, {"D3", "DG-3"},
        };
        // ---- ligações entre nós: {nó A, nó B, disjuntor ou "" se for fixa} ----
        // cada diesel liga-se, pelo seu disjuntor, aos dois barramentos de reserva (PWA-3 e PWB-3)
        private final String[][] LIGA = {
            {"REDE", "UT", ""}, {"UT", "N5", "M5"}, {"UT", "N6", "M6"},
            {"G5", "N5", "A5"}, {"G6", "N6", "A6"}, {"N5", "X5", ""}, {"N6", "X6", ""},
            {"X5", "P5A", "5PA"}, {"X5", "P5B", "5PB"}, {"X6", "P6A", "6PA"}, {"X6", "P6B", "6PB"},
            {"PWA", "P5A", "L5A"}, {"PWB", "P5B", "L5B"}, {"PWA", "P6A", "L6A"}, {"PWB", "P6B", "L6B"},
            {"REDE", "PWA", "RA"}, {"REDE", "PWB", "RB"},
            {"DG1", "DB1", "D1"}, {"DB1", "PWA", ""}, {"DB1", "PWB", ""},
            {"DG2", "DB2", "D2"}, {"DB2", "PWA", ""}, {"DB2", "PWB", ""},
            {"DG3", "DB3", "D3"}, {"DB3", "PWA", ""}, {"DB3", "PWB", ""},
        };

        // ---- uma máquina (turbogerador ou diesel): arranca, roda, dispara e abranda por inércia ----
        private final class Maquina {
            static final int PARADA = 0, ARRANQUE = 1, NOMINAL = 2, ABRANDAR = 3;
            final String nome, no, disjuntor;
            final int rpmNominal;
            final long tempoArranque;          // ms até à rotação nominal
            final double inercia;              // constante de tempo do abrandamento (s)
            int estado = PARADA;
            long desde;                        // quando entrou no estado atual
            double fracaoInicial = 1;          // rotação (0..1) quando começou a abrandar
            boolean sincronizado;              // turbinas: só depois do SYNC ficam em fase com a rede

            Maquina(String nome, String no, String disjuntor, int rpm, long arranque, double inercia) {
                this.nome = nome; this.no = no; this.disjuntor = disjuntor;
                this.rpmNominal = rpm; this.tempoArranque = arranque; this.inercia = inercia;
            }

            double fracao() {                  // rotação em relação à nominal
                double t = (System.currentTimeMillis() - desde) / 1000.0;
                switch (estado) {
                    case ARRANQUE: return Math.min(1, t * 1000.0 / tempoArranque);
                    case NOMINAL:  return 1;
                    case ABRANDAR: return fracaoInicial * Math.exp(-t / inercia);
                    default:       return 0;
                }
            }

            // dá corrente enquanto roda a 70 % ou mais (abaixo disso a tensão e a frequência já não servem)
            boolean disponivel() { return (estado == NOMINAL || estado == ABRANDAR) && fracao() >= 0.70; }

            // sincronismo: a rede e as turbinas SINCRONIZADAS estão em fase; os diesel entre si;
            // uma turbina só a rodar (sem SYNC) ou a abrandar fica fora de fase com tudo o resto
            String grupo() {
                if (estado == ABRANDAR) return nome + "~";
                if (no.startsWith("G")) return sincronizado ? "SYS" : nome + "~";
                return "DG";
            }

            void arrancar() { if (estado == PARADA || estado == ABRANDAR) { estado = ARRANQUE; desde = System.currentTimeMillis(); } }
            void nominal()  { estado = NOMINAL; desde = System.currentTimeMillis(); }
            void sincronizar() { if (estado == NOMINAL) sincronizado = true; }
            void disparar() {
                if (estado == PARADA || estado == ABRANDAR) return;
                fracaoInicial = fracao();
                sincronizado = false;
                estado = ABRANDAR;
                desde = System.currentTimeMillis();
            }
            void parar() { estado = PARADA; sincronizado = false; }

            boolean passo() {                  // devolve true se mudou de estado
                if (estado == ARRANQUE && System.currentTimeMillis() - desde >= tempoArranque) { nominal(); return true; }
                if (estado == ABRANDAR && fracao() < 0.02) { parar(); return true; }
                return false;
            }

            boolean transitorio() { return estado == ARRANQUE || estado == ABRANDAR; }

            // versão curta, para os diesel (estão muito juntos): "13 s", "50 Hz"
            String legendaCurta() {
                if (estado == ARRANQUE) return ((tempoArranque - (System.currentTimeMillis() - desde) + 999) / 1000) + " s";
                return String.format("%.0f Hz", 50 * fracao());
            }

            String legenda() {
                int rpm = (int) Math.round(rpmNominal * fracao());
                double hz = 50 * fracao();
                switch (estado) {
                    case ARRANQUE: {
                        long falta = (tempoArranque - (System.currentTimeMillis() - desde) + 999) / 1000;
                        return (tx == null ? "" : tx.get("simStarting") + " ") + falta + " s";
                    }
                    case NOMINAL:  return rpm + " rpm · 50 Hz" + (no.startsWith("G")
                            ? " · " + (tx == null ? "" : tx.get(sincronizado ? "simSynced" : "simNotSynced")) : "");
                    case ABRANDAR: return (tx == null ? "" : tx.get("simCoast") + " ") + rpm + " rpm · " + String.format("%.0f", hz) + " Hz";
                    default:       return "0 rpm";
                }
            }
        }

        // turbinas: ~30 s até às 3000 rpm; ao disparar, abrandam devagar (dão corrente ~40 s, como no teste de 1986)
        private final Maquina tg5 = new Maquina("TG-5", "G5", "A5", 3000, 30000, 120);
        private final Maquina tg6 = new Maquina("TG-6", "G6", "A6", 3000, 30000, 120);
        // diesel: ~15 s até à rotação nominal; param depressa
        private final Maquina[] dg = {
            new Maquina("DG-1", "DG1", "D1", 1000, 15000, 4),
            new Maquina("DG-2", "DG2", "D2", 1000, 15000, 4),
            new Maquina("DG-3", "DG3", "D3", 1000, 15000, 4),
        };
        private final Maquina[] maquinas = {tg5, tg6, dg[0], dg[1], dg[2]};

        private final java.util.Map<String, Boolean> fechado = new java.util.HashMap<>();
        private boolean rede;                     // sem modo automático: o utilizador faz tudo à mão, como no jogo
        private final java.util.Set<String> comCorrente = new java.util.HashSet<>();
        private final java.util.Map<String, Integer> ilha = new java.util.HashMap<>();          // nó -> nº da "ilha" elétrica
        private final java.util.Map<Integer, java.util.Set<String>> gruposIlha = new java.util.HashMap<>();

        // aviso no topo do diagrama (conflito, perda de sincronismo)
        private String aviso;
        private boolean avisoGrave;
        private long avisoDesde;
        private final java.util.Set<String> disjuntorDisparado = new java.util.HashSet<>();   // piscam a vermelho durante uns segundos

        private final java.util.Map<String, Rectangle> zonas = new java.util.HashMap<>();   // onde está cada disjuntor no ecrã
        private final List<PainelCalculadora.Botao> botoes = new ArrayList<>();
        private PainelCalculadora.Botao btRede, btTg5, btTg6, btSync5, btSync6, btRepor, btInst;
        private boolean instantaneo;          // arranque instantâneo das turbinas (salta a subida de rotação)
        private final PainelCalculadora.Botao[] btDg = new PainelCalculadora.Botao[3];
        private Map<String, String> tx;

        Alimentacao() {
            repor();
            new Timer(250, e -> passo()).start();
        }

        // estado normal do diagrama: rede ligada, turbinas a 3000 rpm, diesel parados, reserva pela rede
        void repor() {
            for (String[] d : DISJ) fechado.put(d[0], true);
            for (String id : new String[]{"L5A", "L5B", "L6A", "L6B", "D1", "D2", "D3"}) fechado.put(id, false);
            rede = true;
            tg5.nominal();
            tg6.nominal();
            tg5.sincronizar();
            tg6.sincronizar();
            for (Maquina m : dg) m.parar();
            aviso = null;
            disjuntorDisparado.clear();
            calcular();
        }

        private String nomeDisjuntor(String id) {
            for (String[] d : DISJ) if (d[0].equals(id)) return d[1];
            return id;
        }

        private Maquina maquinaDoNo(String no) {
            for (Maquina m : maquinas) if (m.no.equals(no)) return m;
            return null;
        }

        private boolean fonteDisponivel(String no) {
            if (no.equals("REDE")) return rede;
            Maquina m = maquinaDoNo(no);
            return m == null || m.disponivel();
        }

        private String grupoDaFonte(String no) {
            if (no.equals("REDE")) return "SYS";
            return maquinaDoNo(no).grupo();
        }

        // divide o circuito em "ilhas" (partes ligadas por disjuntores fechados) e vê que fontes há em cada uma
        void calcular() {
            ilha.clear();
            gruposIlha.clear();
            comCorrente.clear();
            java.util.Set<String> nos = new java.util.LinkedHashSet<>();
            for (String[] l : LIGA) { nos.add(l[0]); nos.add(l[1]); }
            int n = 0;
            for (String inicio : nos) {
                if (ilha.containsKey(inicio) || !fonteDisponivel(inicio)) continue;
                java.util.ArrayDeque<String> fila = new java.util.ArrayDeque<>();
                fila.add(inicio);
                ilha.put(inicio, n);
                java.util.Set<String> grupos = new java.util.HashSet<>();
                while (!fila.isEmpty()) {
                    String a = fila.poll();
                    if (a.equals("REDE") || maquinaDoNo(a) != null) grupos.add(grupoDaFonte(a));
                    for (String[] l : LIGA) {
                        if (!conduz(l)) continue;
                        String b = l[0].equals(a) ? l[1] : l[1].equals(a) ? l[0] : null;
                        if (b == null || ilha.containsKey(b) || !fonteDisponivel(b)) continue;   // fontes paradas não conduzem
                        ilha.put(b, n);
                        fila.add(b);
                    }
                }
                gruposIlha.put(n, grupos);
                n++;
            }
            // a corrente só segue o sentido real: a turbina alimenta o Main Bus e o Aux Transf.,
            // mas a rede não volta para trás pelo Main Bus, nem a reserva sobe pelo Aux Transf.
            java.util.ArrayDeque<String> fila = new java.util.ArrayDeque<>();
            for (String no : nos) {
                if ((no.equals("REDE") || maquinaDoNo(no) != null) && fonteDisponivel(no)) { comCorrente.add(no); fila.add(no); }
            }
            while (!fila.isEmpty()) {
                String a = fila.poll();
                for (String[] l : LIGA) {
                    if (!conduz(l)) continue;
                    String b = l[0].equals(a) ? l[1] : l[1].equals(a) ? l[0] : null;
                    if (b == null || comCorrente.contains(b) || !fonteDisponivel(b)) continue;
                    if (soUmSentido(l) && !a.equals(l[1])) continue;          // Main Bus: só turbina -> rede
                    if (l[0].startsWith("N") && l[1].startsWith("X") && !a.equals(l[0])) continue;   // Aux Transf.: só para baixo
                    // a corrente só desce, num sentido (como no jogo):
                    //  - diesel → barramentos (não volta do PWA/PWB para o diesel nem passa de um barramento ao outro)
                    //  - rede → PWA-3 / PWB-3
                    //  - Aux Transf. (X) → secções 5PA/5PB/6PA/6PB, e reserva (PWA/PWB) → secções
                    //    (uma secção não alimenta a reserva nem a outra secção: a energia da TG-6 não sobe
                    //     pelo PWB-3–6PB para ir alimentar outras secções)
                    boolean umSentido = l[0].startsWith("DG") || l[0].startsWith("DB") || l[0].startsWith("X")
                            || l[0].startsWith("PW") || (l[0].equals("REDE") && l[1].startsWith("PW"));
                    if (umSentido && !a.equals(l[0])) continue;
                    comCorrente.add(b);
                    fila.add(b);
                }
            }
        }

        // um disjuntor fechado conduz; o Main Bus só liga a turbina à rede depois do SYNC
        // (no jogo, fechar o Aux Bus com o Main Bus fechado e a turbina sem SYNC não dá conflito)
        private boolean conduz(String[] l) {
            // ligação do diesel aos dois barramentos (DBi–PWA / DBi–PWB): só existe com o disjuntor Di fechado
            // (senão o PWA-3 e o PWB-3 ficavam sempre ligados entre si pelo ponto do diesel)
            if (l[0].startsWith("DB") && l[2].isEmpty()) return fechado.get("D" + l[0].substring(2));
            if (l[2].isEmpty()) return true;
            if (!fechado.get(l[2])) return false;
            if (l[2].equals("M5")) return tg5.sincronizado;
            if (l[2].equals("M6")) return tg6.sincronizado;
            return true;
        }

        // Main Bus: a corrente só passa do lado da turbina (2.º nó) para o transformador da unidade
        private boolean soUmSentido(String[] l) {
            return l[2].equals("M5") || l[2].equals("M6");
        }

        private void avisar(String texto, boolean grave, String... disjuntores) {
            aviso = texto;
            avisoGrave = grave;
            avisoDesde = System.currentTimeMillis();
            disjuntorDisparado.clear();
            disjuntorDisparado.addAll(java.util.Arrays.asList(disjuntores));
        }

        // relés de secção de cada turbina e a ligação dessa secção à reserva: {relé, ligação à reserva}
        private String[][] seccoes(Maquina tg) {
            return tg == tg5 ? new String[][]{{"5PA", "L5A"}, {"5PB", "L5B"}}
                             : new String[][]{{"6PA", "L6A"}, {"6PB", "L6B"}};
        }

        // conflito já existente (ex.: uma turbina disparou mas continua ligada à rede): a proteção separa-a
        private boolean resolverConflitos() {
            boolean mudou = false;
            for (java.util.Map.Entry<Integer, java.util.Set<String>> e : gruposIlha.entrySet()) {
                java.util.Set<String> gs = e.getValue();
                if (gs.size() <= 1) continue;
                String manter = gs.contains("SYS") ? "SYS" : gs.contains("DG") ? "DG" : gs.iterator().next();
                for (Maquina m : maquinas) {
                    Integer il = ilha.get(m.no);
                    if (il == null || !il.equals(e.getKey()) || m.grupo().equals(manter) || !fechado.get(m.disjuntor)) continue;
                    fechado.put(m.disjuntor, false);
                    List<String> abertos = new ArrayList<>();
                    abertos.add(m.disjuntor);
                    // como no jogo: com a turbina fora de fase, dispara o TG Aux Bus e também o relé da
                    // secção que estava ligada à reserva ao mesmo tempo (ex.: TG-6 Aux Bus + 6PA)
                    if (m == tg5 || m == tg6) {
                        for (String[] s : seccoes(m)) {
                            if (fechado.get(s[0]) && fechado.get(s[1])) { fechado.put(s[0], false); abertos.add(s[0]); }
                        }
                    }
                    List<String> nomes = new ArrayList<>();
                    for (String d : abertos) nomes.add(nomeDisjuntor(d));
                    String extra = "";
                    // e a turbina que estava fora de sincronismo dispara (fica a abrandar por inércia)
                    if (m == tg5 || m == tg6) {
                        m.disparar();
                        extra = "  ·  " + texto("simConflictTrip").replace("{0}", m.nome);
                    }
                    avisar(texto("simConflict") + " " + String.join(" + ", nomes) + extra, true, abertos.toArray(new String[0]));
                    mudou = true;
                }
            }
            if (mudou) calcular();
            return mudou;
        }

        private String texto(String chave) { return tx == null ? chave : tx.get(chave); }

        // perda da rede: as turbinas ligadas à rede perdem o sincronismo e disparam (abre-se o Main Bus)
        private void perdaDaRede() {
            List<String> nomes = new ArrayList<>();
            String ultimo = null;
            for (Maquina tg : new Maquina[]{tg5, tg6}) {
                String main = tg == tg5 ? "M5" : "M6";
                if (tg.estado == Maquina.NOMINAL && fechado.get(main)) {
                    tg.disparar();
                    fechado.put(main, false);
                    nomes.add(tg.nome);
                    ultimo = main;
                }
            }
            if (!nomes.isEmpty()) avisar(texto("simSyncLost") + " " + String.join(" + ", nomes), false, ultimo);
        }

        // a cada 0,25 s: máquinas e proteções
        void passo() {
            boolean mudou = false;
            long agora = System.currentTimeMillis();
            for (Maquina m : maquinas) { mudou |= m.passo(); mudou |= m.transitorio(); }
            calcular();
            mudou |= resolverConflitos();
            if (aviso != null && agora - avisoDesde > 7000) { aviso = null; disjuntorDisparado.clear(); }
            if (aviso != null) mudou = true;                       // o disjuntor disparado continua a piscar
            if (mudou) atualizar();
            dicas();
        }

        boolean clicar(int x, int y) {
            for (java.util.Map.Entry<String, Rectangle> z : zonas.entrySet()) {
                if (!z.getValue().contains(x, y)) continue;
                String id = z.getKey();
                // fecha (ou abre); se juntar fontes fora de sincronismo, a proteção dispara o disjuntor
                // da máquina que está fora de fase (ex.: turbina só a rodar -> TG Aux Bus)
                fechado.put(id, !fechado.get(id));
                // abrir o Main Bus (saída da turbina para a rede) com a turbina sincronizada: a turbina dispara
                if (!fechado.get(id) && (id.equals("M5") || id.equals("M6"))) {
                    Maquina tg = id.equals("M5") ? tg5 : tg6;
                    if (tg.estado == Maquina.NOMINAL && tg.sincronizado) {
                        tg.disparar();
                        avisar(texto("simMainOpen") + " " + tg.nome, false, id);
                    }
                }
                calcular();
                if (fechado.get(id) && !resolverConflitos()) {
                    // nenhuma máquina para separar (ex.: duas redes): abre-se o próprio disjuntor
                    boolean conflito = false;
                    for (java.util.Set<String> gs : gruposIlha.values()) conflito |= gs.size() > 1;
                    if (conflito) { fechado.put(id, false); avisar(texto("simConflict") + " " + nomeDisjuntor(id), true, id); calcular(); }
                }
                return true;
            }
            return false;
        }

        boolean sobreDisjuntor(int x, int y) {
            for (Rectangle r : zonas.values()) if (r.contains(x, y)) return true;
            return false;
        }

        // ---- botões por baixo do diagrama ----
        JPanel controlos() {
            btRede = botaoEstado(() -> { rede = !rede; if (!rede) perdaDaRede(); calcular(); });
            btTg5 = botaoEstado(() -> alternar(tg5));
            btTg6 = botaoEstado(() -> alternar(tg6));
            btTg5.setText("TG-5");
            btTg6.setText("TG-6");
            btSync5 = botaoEstado(() -> sincronizar(tg5, "M5"));
            btSync6 = botaoEstado(() -> sincronizar(tg6, "M6"));
            btSync5.setText("SYNC 5");
            btSync6.setText("SYNC 6");
            for (int i = 0; i < 3; i++) {
                final Maquina m = dg[i];
                btDg[i] = botaoEstado(() -> alternar(m));
                btDg[i].setText(m.nome);
            }
            btRepor = botaoEstado(this::repor);
            btInst = botaoEstado(() -> instantaneo = !instantaneo);
            JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
            p.setOpaque(false);
            for (PainelCalculadora.Botao b : new PainelCalculadora.Botao[]{btRede, btTg5, btSync5, btTg6, btSync6, btDg[0], btDg[1], btDg[2], btInst, btRepor}) p.add(b);
            return p;
        }

        // SYNC (liga/desliga): só dá para pôr a turbina em fase com a rede se houver rede e o Main Bus estiver fechado
        // (o sincronoscópio compara a turbina com a rede; sem rede não há com o que sincronizar)
        private void sincronizar(Maquina tg, String main) {
            if (tg.sincronizado) {
                // carregar outra vez desfaz a sincronização; se a turbina ainda estiver ligada à rede
                // fica fora de fase e a proteção separa-a (dispara o TG Aux Bus)
                tg.sincronizado = false;
                calcular();
                resolverConflitos();
                return;
            }
            if (tg.estado != Maquina.NOMINAL) return;
            if (!rede || !fechado.get(main)) {
                avisar(texto("simSyncNoGrid") + " " + tg.nome, false, main);
                return;
            }
            tg.sincronizar();
            calcular();
        }

        // parada ou a abrandar: arranca; a arrancar ou a rodar: dispara
        private void alternar(Maquina m) {
            if (m.estado == Maquina.PARADA || m.estado == Maquina.ABRANDAR) {
                m.arrancar();
                if (instantaneo && (m == tg5 || m == tg6)) m.nominal();
            } else m.disparar();
            calcular();
            resolverConflitos();
        }

        private PainelCalculadora.Botao botaoEstado(Runnable acao) {
            PainelCalculadora.Botao b = new PainelCalculadora.Botao(true);
            b.setFocusable(false);
            b.addActionListener(e -> { acao.run(); atualizar(); });
            botoes.add(b);
            return b;
        }

        void setTextos(Map<String, String> t) {
            this.tx = t;
            btRede.setText(t.get("simGrid"));
            btRepor.setText(t.get("simReset"));
            btInst.setText(t.get("simInstant"));
            btInst.setIcon(new Simbolo(Simbolo.RAIO));
            btInst.setIconTextGap(6);
            dicas();
        }

        // descrição interativa de cada botão: muda com o estado (rede, turbinas, diesel, sincronismo)
        private void dicas() {
            if (tx == null || btRede == null) return;
            dica(btRede, tx.get(rede ? "simTtGridOn" : "simTtGridOff"));
            dica(btTg5, dicaMaquina(tg5));
            dica(btTg6, dicaMaquina(tg6));
            dica(btSync5, dicaSync(tg5, "M5"));
            dica(btSync6, dicaSync(tg6, "M6"));
            for (int i = 0; i < 3; i++) dica(btDg[i], dicaMaquina(dg[i]));
            dica(btInst, tx.get(instantaneo ? "simTtInstOn" : "simTtInstOff"));
            dica(btRepor, tx.get("simTtReset"));
        }

        private String dicaMaquina(Maquina m) {
            switch (m.estado) {
                case Maquina.ARRANQUE: return tx.get("simTtStarting").replace("{0}", m.nome).replace("{1}", m.legendaCurta());
                case Maquina.NOMINAL:  return tx.get("simTtRunning").replace("{0}", m.nome);
                case Maquina.ABRANDAR: return tx.get("simTtCoast").replace("{0}", m.nome);
                default:               return tx.get("simTtStopped").replace("{0}", m.nome);
            }
        }

        private String dicaSync(Maquina tg, String main) {
            String k;
            if (tg.sincronizado) k = "simTtSynced";
            else if (tg.estado != Maquina.NOMINAL) k = "simTtSyncNotReady";
            else if (!rede || !fechado.get(main)) k = "simTtSyncNoGrid";
            else k = "simTtSyncReady";
            return tx.get(k).replace("{0}", tg.nome);
        }

        private static void dica(JComponent c, String texto) {
            String html = "<html><div style='width:260px'>" + texto + "</div></html>";
            if (!html.equals(c.getToolTipText())) c.setToolTipText(html);
        }

        void pintar(Font negrito) {
            if (btRede == null) return;
            boolean[] ligados = {rede, tg5.estado != Maquina.PARADA, tg5.sincronizado, tg6.estado != Maquina.PARADA, tg6.sincronizado,
                    dg[0].estado != Maquina.PARADA, dg[1].estado != Maquina.PARADA, dg[2].estado != Maquina.PARADA, instantaneo, false};
            PainelCalculadora.Botao[] bs = {btRede, btTg5, btSync5, btTg6, btSync6, btDg[0], btDg[1], btDg[2], btInst, btRepor};
            for (int i = 0; i < bs.length; i++) {
                bs[i].setBackground(ligados[i] ? est.destaque : PainelCalculadora.misturar(est.campo, est.texto, 0.10f));
                bs[i].setForeground(ligados[i] ? est.destaqueTexto : est.texto);
                bs[i].setFont(negrito);
                bs[i].setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 14));
            }
        }

        // ===================== DESENHO DO DIAGRAMA =====================
        private double esc, ox, oy;
        private Graphics2D g;

        private int X(double x) { return (int) Math.round(ox + (x - 95) * esc); }
        private int Y(double y) { return (int) Math.round(oy + (y - 10) * esc); }

        // ---- cores da consola do jogo: painel azul, linhas amarelas (geradores) e azul-escuras (auxiliares) ----
        private final Color PAINEL = new Color(58, 104, 146), PAINEL_ESCURO = new Color(44, 84, 122);
        private final Color AMARELO_ON = new Color(255, 214, 10), AMARELO_OFF = new Color(128, 118, 62);
        private final Color AZUL_ON = new Color(10, 44, 120), AZUL_OFF = new Color(70, 96, 128);
        private final Color PLACA = new Color(236, 236, 230), PLACA_TEXTO = new Color(30, 30, 34);

        // parte de cima (rede, transformador da unidade, TG-5/TG-6) a amarelo, o resto a azul-escuro
        private boolean amarelo(String no) {
            return no.equals("UT") || no.equals("N5") || no.equals("N6") || no.equals("G5") || no.equals("G6") || no.equals("REDE_CIMA");
        }

        private Color cor(String no, boolean on) {
            return amarelo(no) ? (on ? AMARELO_ON : AMARELO_OFF) : (on ? AZUL_ON : AZUL_OFF);
        }

        private boolean on(String no) {
            return comCorrente.contains(no.equals("REDE_CIMA") ? "REDE" : no);
        }

        private void linha(String no, double x1, double y1, double x2, double y2) {
            boolean ligado = on(no);
            g.setColor(cor(no, ligado));
            g.setStroke(new BasicStroke((float) Math.max(2, (ligado ? 4.5 : 3) * esc), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.drawLine(X(x1), Y(y1), X(x2), Y(y2));
        }

        private void barra(String no, double x1, double x2, double y) {
            boolean ligado = on(no);
            g.setColor(cor(no, ligado));
            g.setStroke(new BasicStroke((float) Math.max(3, 6 * esc), BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER));
            g.drawLine(X(x1), Y(y), X(x2), Y(y));
        }

        // etiqueta branca, como as placas coladas na consola
        private void placa(String s, int xx, int yy, boolean centro) {
            FontMetrics fm = g.getFontMetrics();
            int w = fm.stringWidth(s) + 8, h = fm.getAscent() + 4;
            int x0 = centro ? xx - w / 2 : xx;
            g.setColor(PLACA);
            g.fillRect(x0, yy - h / 2, w, h);
            g.setColor(PLACA_TEXTO);
            g.drawString(s, x0 + 4, yy + fm.getAscent() / 2 - 2);
        }

        private void texto(String s, double x, double y, boolean centro) {
            placa(s, X(x), Y(y), centro);
        }

        // gerador: círculo com "~", como no painel
        private void gerador(String no, String nome, double x, double y, String extra) {
            boolean ligado = on(no);
            int r = (int) Math.max(10, 20 * esc);
            g.setStroke(new BasicStroke((float) Math.max(2, 3.5 * esc)));
            g.setColor(cor(no, ligado));
            g.drawOval(X(x) - r, Y(y) - r, 2 * r, 2 * r);
            Font f = g.getFont();
            g.setFont(f.deriveFont(Font.BOLD, f.getSize2D() * 1.6f));
            FontMetrics fm = g.getFontMetrics();
            g.drawString("~", X(x) - fm.stringWidth("~") / 2, Y(y) + fm.getAscent() / 2 - 3);
            g.setFont(f);
            if (nome != null && !nome.isEmpty()) texto(nome, x + 28, y, false);
        }

        // transformador: dois círculos sobrepostos
        private void transformador(String de, String para, double x, double y, String nome) {
            int r = (int) Math.max(7, 13 * esc);
            g.setStroke(new BasicStroke((float) Math.max(2, 3 * esc)));
            g.setColor(cor(de, on(de)));
            g.drawOval(X(x) - r, Y(y - 8) - r, 2 * r, 2 * r);
            g.setColor(cor(para, on(para)));
            g.drawOval(X(x) - r, Y(y + 8) - r, 2 * r, 2 * r);
            if (nome != null) texto(nome, x + 22, y, false);
        }

        // disjuntor: manípulo preto rodável — na vertical está fechado, na horizontal está aberto;
        // a luz verde por cima acende quando passa corrente
        private void disjuntor(String id, String nome, double x, double y, boolean nomeEsquerda) {
            boolean f = fechado.get(id);
            int l = (int) Math.max(16, 26 * esc);
            int cx = X(x), cy = Y(y);
            Rectangle r = new Rectangle(cx - l / 2, cy - l / 2, l, l);
            zonas.put(id, new Rectangle(r.x - 4, r.y - 4, r.width + 8, r.height + 8));
            // base
            g.setColor(new Color(0, 0, 0, 70));
            g.fill(new RoundRectangle2D.Float(r.x + 2, r.y + 3, l, l, 6, 6));        // sombra
            g.setColor(new Color(28, 28, 30));
            g.fill(new RoundRectangle2D.Float(r.x, r.y, l, l, 6, 6));
            if (disjuntorDisparado.contains(id) && (System.currentTimeMillis() / 400) % 2 == 0) {   // disparou: pisca a vermelho
                g.setColor(new Color(239, 68, 68));
                g.setStroke(new BasicStroke(3f));
                g.draw(new RoundRectangle2D.Float(r.x - 3, r.y - 3, l + 6, l + 6, 8, 8));
            }
            g.setColor(new Color(70, 70, 74));
            g.setStroke(new BasicStroke(1f));
            g.draw(new RoundRectangle2D.Float(r.x, r.y, l, l, 6, 6));
            // manípulo
            g.setStroke(new BasicStroke(Math.max(4f, l / 4f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(new Color(12, 12, 12));
            int m = l / 2 - 3;
            if (f) g.drawLine(cx, cy - m, cx, cy + m);
            else g.drawLine(cx - m, cy, cx + m, cy);
            g.setColor(new Color(90, 90, 96));                                         // brilho do manípulo
            g.setStroke(new BasicStroke(1.2f));
            if (f) g.drawLine(cx - 1, cy - m + 2, cx - 1, cy - 2);
            else g.drawLine(cx - m + 2, cy - 1, cx - 2, cy - 1);
            // luz de sinalização
            boolean passa = f && algumLado(id);
            int lr = (int) Math.max(3, 4 * esc);
            g.setColor(passa ? new Color(60, 230, 90) : new Color(30, 60, 40));
            g.fillOval(cx + l / 2 + 2, cy - l / 2 - 1, lr * 2, lr * 2);
            // placa com o nome
            if (nome == null || nome.isEmpty()) return;
            FontMetrics fm = g.getFontMetrics();
            if (nomeEsquerda) placa(nome, r.x - 10 - fm.stringWidth(nome) - 8, cy, false);
            else placa(nome, r.x + l + 8 + lr * 2, cy, false);
        }

        private boolean algumLado(String id) {
            for (String[] l : LIGA) if (l[2].equals(id)) return comCorrente.contains(l[0]) || comCorrente.contains(l[1]);
            return false;
        }

        // carga: seta para baixo e a placa com o nome (com uma luz: verde com corrente, vermelha sem)
        private void carga(String no, String nome, double x, double y1, double y2) {
            linha(no, x, y1, x, y2);
            boolean ligado = on(no);
            int s = (int) Math.max(5, 8 * esc);
            g.drawLine(X(x) - s, Y(y2) - s, X(x), Y(y2));
            g.drawLine(X(x) + s, Y(y2) - s, X(x), Y(y2));
            texto(nome, x, y2 + 16, true);
            FontMetrics fm = g.getFontMetrics();
            int lr = (int) Math.max(3, 4 * esc);
            g.setColor(ligado ? new Color(60, 230, 90) : new Color(239, 68, 68));
            g.fillOval(X(x) + fm.stringWidth(nome) / 2 + 8, Y(y2 + 16) - lr, lr * 2, lr * 2);
        }

        void desenhar(Graphics2D g2, int w, int h) {
            this.g = g2;
            zonas.clear();
            // o diagrama original vai de x = 95 a 800 e de y = 10 a 760
            esc = Math.min((w - 20) / 720.0, (h - 20) / 760.0);
            ox = (w - 720 * esc) / 2;
            oy = (h - 760 * esc) / 2 + 6;
            g.setFont(new Font(est.fonte, Font.BOLD, (int) Math.max(9, Math.min(est.tamanho - 4, 12 * esc))));
            // a consola: painel azul com cantos redondos
            g.setPaint(new GradientPaint(0, 0, PAINEL, 0, h, PAINEL_ESCURO));
            g.fill(new RoundRectangle2D.Float(1, 1, w - 3, h - 3, 14, 14));

            // rede e transformador da unidade
            linha("REDE_CIMA", 285, 18, 285, 75);
            g.setColor(cor("REDE_CIMA", on("REDE")));
            g.drawLine(X(285) - 5, Y(26), X(285), Y(18));
            g.drawLine(X(285) + 5, Y(26), X(285), Y(18));
            g.setColor(est.texto);
            texto(tx == null ? "Grid" : tx.get("simGrid"), 296, 22, false);
            linha("UT", 285, 95, 125, 140);
            linha("UT", 285, 95, 445, 140);
            transformador("REDE_CIMA", "UT", 285, 90, "Unit Transformer");

            // TG-5 e TG-6
            for (int k = 0; k < 2; k++) {
                double x = k == 0 ? 125 : 445, xt = k == 0 ? 285 : 605;
                String n = k == 0 ? "N5" : "N6", gname = k == 0 ? "G5" : "G6", xa = k == 0 ? "X5" : "X6";
                linha(n, x, 140, x, 245);
                linha(n, x, 200, xt, 200);
                linha(n, xt, 200, xt, 335);
                linha(gname, x, 222, x, 250);
                disjuntor(k == 0 ? "M5" : "M6", k == 0 ? "TG-5 Main Bus" : "TG-6 Main Bus", x, 168, false);
                disjuntor(k == 0 ? "A5" : "A6", k == 0 ? "TG-5 Aux Bus" : "TG-6 Aux Bus", x, 225, false);
                gerador(gname, k == 0 ? "TG-5" : "TG-6", x, 272, null);
                transformador(n, xa, xt, 350, k == 0 ? "TG-5 Aux Transf." : "TG-6 Aux Transf.");
                // barramentos de secção
                String pa = k == 0 ? "P5A" : "P6A", pb = k == 0 ? "P5B" : "P6B";
                double xpa = k == 0 ? 240 : 562, xpb = k == 0 ? 330 : 652;
                linha(xa, xt, 365, xt, 380);
                linha(xa, xpa, 380, xpb, 380);
                linha(xa, xpa, 380, xpa, 390);
                linha(xa, xpb, 380, xpb, 390);
                linha(pa, xpa, 406, xpa, 423);
                linha(pb, xpb, 406, xpb, 423);
                barra(pa, xpa - 75, xpa + 20, 423);
                barra(pb, xpb - 18, xpb + 75, 423);
                disjuntor(k == 0 ? "5PA" : "6PA", k == 0 ? "5PA" : "6PA", xpa, 398, false);
                disjuntor(k == 0 ? "5PB" : "6PB", k == 0 ? "5PB" : "6PB", xpb, 398, false);
            }
            carga("P5A", "MCP-11..14", 183, 423, 462);
            carga("P5B", "SUZ", 388, 423, 462);
            carga("P6A", "MCP-21..24", 505, 423, 462);
            carga("P6B", "CR Lighting", 710, 423, 462);

            // ligações à reserva
            double[][] liga = {{212, 551}, {358, 586}, {535, 551}, {680, 586}};
            String[] lid = {"L5A", "L5B", "L6A", "L6B"}, de = {"P5A", "P5B", "P6A", "P6B"}, para = {"PWA", "PWB", "PWA", "PWB"};
            String[] lnome = {"PWA-3–5PA", "PWB-3–5PB", "PWA-3–6PA", "PWB-3–6PB"};
            double[] ly = {525, 507, 525, 507};
            for (int i = 0; i < 4; i++) {
                linha(de[i], liga[i][0], 423, liga[i][0], ly[i] - 10);
                linha(para[i], liga[i][0], ly[i] + 10, liga[i][0], liga[i][1]);
            }
            barra("PWA", 165, 757, 551);
            barra("PWB", 150, 742, 586);
            g.setColor(est.texto);
            texto("PWA-3", 765, 551, false);
            texto("PWB-3", 750, 586, false);
            for (int i = 0; i < 4; i++) disjuntor(lid[i], lnome[i], liga[i][0], ly[i], false);

            // transformadores de reserva (rede por baixo); o PWB-3 Transf. fica mais à direita para caber o nome do PWA-3 Transf.
            linha("PWA", 417, 551, 417, 610);
            linha("PWB", 590, 586, 590, 610);
            linha("REDE", 417, 690, 417, 705);
            linha("REDE", 590, 690, 590, 705);
            linha("REDE", 417, 705, 590, 705);
            linha("REDE", 503, 705, 503, 745);
            transformador("PWA", "REDE", 417, 670, null);
            transformador("PWB", "REDE", 590, 670, null);
            linha("PWA", 417, 630, 417, 655);
            linha("PWB", 590, 630, 590, 655);
            disjuntor("RA", "PWA-3 Transf.", 417, 620, false);   // nome à direita: à esquerda ficava por cima da linha do DG-3
            disjuntor("RB", "PWB-3 Transf.", 590, 620, false);
            g.setColor(est.texto);
            texto(tx == null ? "Grid" : tx.get("simGrid"), 516, 745, false);

            // geradores diesel: cada um, pelo seu disjuntor, liga-se ao PWB-3 e (com um ramo ao lado) ao PWA-3
            double[] xd = {167, 257, 345};
            for (int i = 0; i < 3; i++) {
                String db = "DB" + (i + 1);
                linha(db, xd[i], 651, xd[i], 600);
                linha(db, xd[i], 600, xd[i], 586);
                linha(db, xd[i], 600, xd[i] + 16, 600);
                linha(db, xd[i] + 16, 600, xd[i] + 16, 551);
                g.setColor(cor(db, on(db)));
                int pr = (int) Math.max(3, 4 * esc);
                g.fillOval(X(xd[i]) - pr, Y(586) - pr, pr * 2, pr * 2);            // pontos de ligação aos barramentos
                g.fillOval(X(xd[i] + 16) - pr, Y(551) - pr, pr * 2, pr * 2);
                linha("DG" + (i + 1), xd[i], 671, xd[i], 690);
                disjuntor("D" + (i + 1), "", xd[i], 661, false);
                gerador("DG" + (i + 1), "", xd[i], 710, null);
                texto("DG-" + (i + 1), xd[i], 742, true);
                legendaMaquina(dg[i], X(xd[i]), Y(683) - 2, true);
            }
            boolean aArrancar = false;
            for (Maquina m : dg) aArrancar |= m.estado == Maquina.ARRANQUE;
            if (aArrancar) {                                        // "a arrancar" uma só vez, ao lado dos diesel
                g.setColor(new Color(255, 214, 10));
                FontMetrics fm = g.getFontMetrics();
                String s = texto("simStarting") + "…";
                g.drawString(s, X(140) - fm.stringWidth(s), Y(710) + fm.getAscent() / 2);
            }
            // legenda das turbinas (rotação / arranque / a abrandar)
            legendaMaquina(tg5, X(125 + 28), Y(272) + 22, false);
            legendaMaquina(tg6, X(445 + 28), Y(272) + 22, false);

            // aviso: conflito de relés (vermelho) ou perda de sincronismo (laranja)
            if (aviso != null) {
                Font f = g.getFont();
                g.setFont(f.deriveFont(Font.BOLD, f.getSize2D() + 2));
                FontMetrics fm = g.getFontMetrics();
                int pw = fm.stringWidth(aviso) + 24, ph = fm.getHeight() + 12;
                int px = Math.max(8, (w - pw) / 2), py = 10;
                g.setColor(avisoGrave ? new Color(185, 28, 28) : new Color(194, 120, 3));
                g.fill(new RoundRectangle2D.Float(px, py, Math.min(pw, w - 16), ph, 10, 10));
                g.setColor(Color.WHITE);
                g.drawString(aviso, px + 12, py + 6 + fm.getAscent());
                g.setFont(f);
            }
        }

        // texto pequeno amarelo com o estado da máquina (por cima do diesel / por baixo da turbina)
        private void legendaMaquina(Maquina m, int x, int y, boolean centro) {
            if (m.estado == Maquina.PARADA) return;
            String s = centro ? m.legendaCurta() : m.legenda();
            FontMetrics fm = g.getFontMetrics();
            g.setColor(m.estado == Maquina.NOMINAL ? new Color(200, 255, 200) : new Color(255, 214, 10));
            g.drawString(s, centro ? x - fm.stringWidth(s) / 2 : x, y);
        }
    }

    // ===================== ELEMENTOS DO ESQUEMA =====================
    private abstract static class Elemento {
        final String nome;
        Elemento(String nome) { this.nome = nome; }
        abstract boolean conduz();
        int largura() { return 90; }
        int linhas() { return 1; }
    }

    // contacto NA (normalmente aberto) ou NF (normalmente fechado), mudado por um relé ou botão
    private static final class Contacto extends Elemento {
        final boolean nf;
        final BooleanSupplier atuado;
        Contacto(String nome, boolean nf, BooleanSupplier atuado) { super(nome); this.nf = nf; this.atuado = atuado; }
        boolean conduz() { return nf != atuado.getAsBoolean(); }
    }

    // carga no fim da linha: bobina de um relé ou lâmpada
    private static final class Carga extends Elemento {
        final boolean lampada;
        final Color cor;
        Carga(String nome, boolean lampada, Color cor) { super(nome); this.lampada = lampada; this.cor = cor; }
        boolean conduz() { return true; }
    }

    // ramos em paralelo: conduz se algum ramo conduzir
    private static final class Paralelo extends Elemento {
        final List<List<Elemento>> ramos;
        Paralelo(List<List<Elemento>> ramos) { super(""); this.ramos = ramos; }
        boolean conduz() {
            for (List<Elemento> r : ramos) if (serie(r)) return true;
            return false;
        }
        int largura() {
            int m = 0;
            for (List<Elemento> r : ramos) m = Math.max(m, larguraSerie(r));
            return m + 40;
        }
        int linhas() { return ramos.size(); }
    }

    private static boolean serie(List<Elemento> r) {
        for (Elemento e : r) if (!e.conduz()) return false;
        return true;
    }

    private static int larguraSerie(List<Elemento> r) {
        int w = 0;
        for (Elemento e : r) w += e.largura();
        return w;
    }

    private static final Color VERDE = new Color(34, 197, 94), VERMELHO = new Color(239, 68, 68), AMARELO = new Color(250, 204, 21);

    // as linhas (circuitos) de cada situação
    private List<List<Elemento>> circuitos() {
        List<List<Elemento>> c = new ArrayList<>();
        switch (cenario) {
            case 1:
                c.add(List.of(new Contacto("S1", false, () -> s1), new Carga("K1", false, null)));
                c.add(List.of(new Contacto("K1", false, () -> s1), new Carga("L1", true, VERDE)));
                c.add(List.of(new Contacto("K1", true, () -> s1), new Carga("L2", true, VERMELHO)));
                break;
            case 2:
                c.add(List.of(new Contacto("STOP", true, () -> stop),
                        new Paralelo(List.of(List.of(new Contacto("START", false, () -> start)),
                                             List.of(new Contacto("K1", false, () -> k1Ret)))),
                        new Carga("K1", false, null)));
                c.add(List.of(new Contacto("K1", false, () -> k1Ret), new Carga("M", true, VERDE)));
                break;
            case 3:
                c.add(List.of(new Contacto("A", false, () -> a), new Carga("KA", false, null)));
                c.add(List.of(new Contacto("B", false, () -> b), new Carga("KB", false, null)));
                c.add(List.of(new Contacto("KA", false, () -> a), new Contacto("KB", false, () -> b), new Carga("E", true, AMARELO)));
                c.add(List.of(new Paralelo(List.of(List.of(new Contacto("KA", false, () -> a)),
                                                   List.of(new Contacto("KB", false, () -> b)))),
                        new Carga("OU", true, AMARELO)));
                break;
            default:
                c.add(List.of(new Contacto("S1", false, () -> motor), new Contacto("F", true, () -> disparo), new Carga("KM", false, null)));
                c.add(List.of(new Contacto("KM", false, () -> motor && !disparo), new Carga("M", true, VERDE)));
                c.add(List.of(new Contacto("F", false, () -> disparo), new Carga("I>", true, VERMELHO)));
        }
        return c;
    }

    // ===================== DESENHO =====================
    private class Esquema extends JComponent {
        Esquema() {
            setPreferredSize(new Dimension(400, 300));
            addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) {
                    if (cenario == 0 && alim.clicar(e.getX(), e.getY())) atualizar();
                }
                // turbogerador: os manípulos rodam enquanto se mantém o rato carregado
                @Override public void mousePressed(MouseEvent e) {
                    if (cenario == 5) turbina.pressionar(e.getX(), e.getY());
                }
                @Override public void mouseReleased(MouseEvent e) {
                    if (cenario == 5) turbina.largar();
                }
            });
            addMouseMotionListener(new MouseAdapter() {
                @Override public void mouseMoved(MouseEvent e) {
                    setCursor(Cursor.getPredefinedCursor((cenario == 0 && alim.sobreDisjuntor(e.getX(), e.getY()))
                            || (cenario == 5 && turbina.sobre(e.getX(), e.getY()))
                            ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            if (est == null) return;
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            g2.setColor(est.cartao);
            g2.fill(new RoundRectangle2D.Float(0, 0, w - 1, h - 1, 14, 14));
            g2.setColor(est.borda);
            g2.draw(new RoundRectangle2D.Float(0, 0, w - 1, h - 1, 14, 14));

            if (cenario == 5) {                      // painéis da turbina e do gerador TG-5
                turbina.desenhar(g2, w, h);
                g2.dispose();
                return;
            }
            if (cenario == 0) {                      // diagrama de alimentação da Unit 3
                alim.desenhar(g2, w, h);
                g2.dispose();
                return;
            }
            List<List<Elemento>> linhas = circuitos();
            int total = 0;
            for (List<Elemento> l : linhas) total += alturaLinha(l);
            int passo = Math.max(56, Math.min(90, (h - 50) / Math.max(1, total)));
            int x0 = 40, x1 = w - 40;
            int y = 30 + Math.max(0, (h - 60 - passo * total) / 2) + passo / 2;

            // barras: fase (+) e neutro (−), sempre com corrente
            Color ativo = est.destaque, inativo = PainelCalculadora.misturar(est.texto, est.cartao, 0.65f);
            g2.setFont(new Font(est.fonte, Font.BOLD, est.tamanho));
            g2.setColor(ativo);
            g2.drawString("+", x0 - 5, 22);
            g2.setColor(inativo);
            g2.drawString("−", x1 - 5, 22);
            int yFim = y + passo * (total - 1) + 10;
            g2.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.setColor(ativo);
            g2.drawLine(x0, 28, x0, yFim);
            g2.setColor(inativo);
            g2.drawLine(x1, 28, x1, yFim);

            for (List<Elemento> l : linhas) {
                desenharLinha(g2, l, x0, x1, y, passo, ativo, inativo);
                y += passo * alturaLinha(l);
            }
            g2.dispose();
        }

        private int alturaLinha(List<Elemento> l) {
            int m = 1;
            for (Elemento e : l) m = Math.max(m, e.linhas());
            return m;
        }

        // desenha uma linha da esquerda para a direita; "passa" diz se há corrente até ali
        private void desenharLinha(Graphics2D g2, List<Elemento> l, int x0, int x1, int y, int passo, Color ativo, Color inativo) {
            Elemento carga = l.get(l.size() - 1);
            int x = x0;
            boolean passa = true;
            for (int i = 0; i < l.size() - 1; i++) {
                Elemento e = l.get(i);
                fio(g2, x, y, x + 16, y, passa, ativo, inativo);
                x += 16;
                if (e instanceof Paralelo) {
                    Paralelo p = (Paralelo) e;
                    int larg = p.largura() - 40, xs = x + 20;
                    boolean algum = false;
                    for (int r = 0; r < p.ramos.size(); r++) {
                        int yr = y + r * passo;
                        boolean pr = passa;
                        fio(g2, x, yr, xs, yr, passa, ativo, inativo);
                        int xr = xs;
                        for (Elemento er : p.ramos.get(r)) {
                            desenharContacto(g2, (Contacto) er, xr, yr, pr, ativo, inativo);
                            pr = pr && er.conduz();
                            xr += er.largura();
                        }
                        fio(g2, xr, yr, xs + larg + 20, yr, pr, ativo, inativo);
                        algum |= pr;
                        if (r > 0) {
                            fio(g2, x, y, x, yr, passa, ativo, inativo);
                        }
                    }
                    int xe = xs + larg + 20;
                    for (int r = 1; r < p.ramos.size(); r++) {
                        boolean pr = passa && serie(p.ramos.get(r));
                        fio(g2, xe, y + (r - 1) * passo, xe, y + r * passo, pr || algum, ativo, inativo);
                    }
                    passa = algum;
                    x = xe;
                } else {
                    desenharContacto(g2, (Contacto) e, x, y, passa, ativo, inativo);
                    passa = passa && e.conduz();
                    x += e.largura();
                }
            }
            // fio até à carga, encostada à direita
            int xc = x1 - 70;
            fio(g2, x, y, xc - 18, y, passa, ativo, inativo);
            desenharCarga(g2, (Carga) carga, xc, y, passa, ativo, inativo);
            fio(g2, xc + 18, y, x1, y, false, ativo, inativo);
        }

        private void fio(Graphics2D g2, int xa, int ya, int xb, int yb, boolean ligado, Color ativo, Color inativo) {
            g2.setStroke(new BasicStroke(ligado ? 3.5f : 2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.setColor(ligado ? ativo : inativo);
            g2.drawLine(xa, ya, xb, yb);
        }

        // contacto:  ──┤ ├──  (NA)   ou  ──┤/├──  (NF), com o nome por cima
        private void desenharContacto(Graphics2D g2, Contacto c, int x, int y, boolean entrada, Color ativo, Color inativo) {
            int meio = x + c.largura() / 2;
            boolean saida = entrada && c.conduz();
            fio(g2, x, y, meio - 10, y, entrada, ativo, inativo);
            fio(g2, meio + 10, y, x + c.largura(), y, saida, ativo, inativo);
            g2.setStroke(new BasicStroke(3f));
            g2.setColor(entrada ? ativo : inativo);
            g2.drawLine(meio - 10, y - 14, meio - 10, y + 14);
            g2.setColor(saida ? ativo : inativo);
            g2.drawLine(meio + 10, y - 14, meio + 10, y + 14);
            if (c.conduz()) {                                    // fechado: a ponte liga os dois lados
                g2.setColor(saida ? ativo : inativo);
                g2.setStroke(new BasicStroke(3f));
                g2.drawLine(meio - 10, y, meio + 10, y);
            }
            if (c.nf) {                                          // NF: a barra inclinada do símbolo
                g2.setColor(PainelCalculadora.misturar(est.texto, est.cartao, 0.3f));
                g2.setStroke(new BasicStroke(2f));
                g2.drawLine(meio - 14, y + 14, meio + 14, y - 14);
            }
            g2.setFont(new Font(est.fonte, Font.BOLD, Math.max(11, est.tamanho - 3)));
            FontMetrics fm = g2.getFontMetrics();
            g2.setColor(est.texto);
            g2.drawString(c.nome, meio - fm.stringWidth(c.nome) / 2, y - 20);
        }

        // bobina: círculo com o nome do relé;  lâmpada: círculo com ×, que se acende
        private void desenharCarga(Graphics2D g2, Carga c, int xc, int y, boolean ligado, Color ativo, Color inativo) {
            int r = 18;
            Ellipse2D circ = new Ellipse2D.Float(xc - r, y - r, r * 2, r * 2);
            if (c.lampada) {
                if (ligado) {
                    g2.setColor(new Color(c.cor.getRed(), c.cor.getGreen(), c.cor.getBlue(), 70));
                    g2.fill(new Ellipse2D.Float(xc - r - 8, y - r - 8, (r + 8) * 2, (r + 8) * 2));     // brilho
                    g2.setColor(c.cor);
                    g2.fill(circ);
                } else {
                    g2.setColor(est.cartao);
                    g2.fill(circ);
                }
                g2.setColor(ligado ? c.cor.darker() : inativo);
                g2.setStroke(new BasicStroke(2.5f));
                g2.draw(circ);
                int d = (int) (r * 0.7);
                g2.drawLine(xc - d, y - d, xc + d, y + d);
                g2.drawLine(xc - d, y + d, xc + d, y - d);
            } else {
                g2.setColor(ligado ? ativo : est.cartao);
                g2.fill(circ);
                g2.setColor(ligado ? ativo : inativo);
                g2.setStroke(new BasicStroke(2.5f));
                g2.draw(circ);
            }
            g2.setFont(new Font(est.fonte, Font.BOLD, Math.max(11, est.tamanho - 3)));
            FontMetrics fm = g2.getFontMetrics();
            if (c.lampada) {
                g2.setColor(est.texto);
                g2.drawString(c.nome, xc - fm.stringWidth(c.nome) / 2, y - r - 6);
            } else {
                g2.setColor(ligado ? est.destaqueTexto : est.texto);
                g2.drawString(c.nome, xc - fm.stringWidth(c.nome) / 2, y + fm.getAscent() / 2 - 2);
            }
        }
    }

    // símbolos desenhados à mão (a fonte do Windows não tem ℹ, ⛶ nem ⚡ e aparecia um quadrado)
    static final class Simbolo implements Icon {
        static final int INFO = 0, ECRA = 1, FECHAR = 2, RAIO = 3;
        private final int tipo;
        Simbolo(int tipo) { this.tipo = tipo; }
        @Override public int getIconWidth() { return 16; }
        @Override public int getIconHeight() { return 16; }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(c.getForeground());
            g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.translate(x, y);
            switch (tipo) {
                case INFO:
                    g2.draw(new Ellipse2D.Float(1, 1, 14, 14));
                    g2.fill(new Ellipse2D.Float(7, 3.6f, 2.2f, 2.2f));
                    g2.drawLine(8, 7, 8, 12);
                    break;
                case ECRA:   // quatro cantos
                    int[][] k = {{1, 5, 1, 1, 5, 1}, {11, 1, 15, 1, 15, 5}, {15, 11, 15, 15, 11, 15}, {5, 15, 1, 15, 1, 11}};
                    for (int[] a : k) g2.drawPolyline(new int[]{a[0], a[2], a[4]}, new int[]{a[1], a[3], a[5]}, 3);
                    break;
                case FECHAR:
                    g2.drawLine(3, 3, 13, 13);
                    g2.drawLine(13, 3, 3, 13);
                    break;
                default:     // raio
                    g2.fill(new Polygon(new int[]{10, 3, 8, 6, 13, 8}, new int[]{0, 9, 9, 16, 6, 6}, 6));
            }
            g2.dispose();
        }
    }
}
