import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

// ===================== GLOSSÁRIO DE SIGLAS =====================
// As siglas vêm do site (unifild.web.app), onde são editadas e sugeridas. A app guarda a última versão
// na base de dados (Database.guardarGlossario) e por isso funciona sem internet; ao abrir e no botão
// "Atualizar" vai buscar a versão mais recente. Se nunca tiver sido descarregado, mostra as siglas do manual.
public class PainelGlossario extends JPanel {

    private PainelCalculadora.Estilo est = estiloPadrao();     // até a janela mandar o do tema

    private static PainelCalculadora.Estilo estiloPadrao() {
        PainelCalculadora.Estilo e = new PainelCalculadora.Estilo();
        e.fundo = new Color(30, 30, 30); e.cartao = new Color(38, 38, 38); e.borda = new Color(70, 70, 70);
        e.campo = new Color(45, 45, 45); e.campoBorda = new Color(80, 80, 80); e.texto = Color.WHITE;
        e.destaque = new Color(0, 120, 255); e.destaqueTexto = Color.WHITE; e.resultado = new Color(0, 255, 140);
        return e;
    }
    private Map<String, String> t = Map.of();

    private String dica = "";                                // texto cinzento na caixa de pesquisa vazia
    private final PainelCalculadora.Campo pesquisa = new PainelCalculadora.Campo() {
        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (!getText().isEmpty() || dica.isEmpty()) return;
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setFont(getFont());
            g2.setColor(suave());
            Insets i = getInsets();
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(dica, i.left, (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
            g2.dispose();
        }
    };
    private final PainelCalculadora.Botao btnAtualizar = new PainelCalculadora.Botao(true);
    private final JPanel chips = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
    private final JLabel estado = new JLabel(" ");
    private final JLabel rodape = new JLabel(" ");
    private final Lista lista = new Lista();
    private final JScrollPane scroll = new JScrollPane(lista);

    private List<String[]> termos = new ArrayList<>();      // {termo, cirilico, descricao, original, categoria}
    private String categoria = null;                         // null = todas
    private boolean semLigacao = false, aAtualizar = false, daReserva = false;
    private String atualizadoEm = null;

    // as siglas da "List of accepted abbreviations" do Remaster Manual (só até chegar o glossário do site)
    private static final String[][] RESERVA = {
        {"AZ", "АЗ", "Emergency Protection [system]", "аварийная защита", "Systems & equipment"},
        {"AR", "АР", "Automatic Regulator", "Автоматический Регулятор", "Systems & equipment"},
        {"ARM", "АРМ", "Automatic Regulator in the Low Power Range", "Автоматический Регулятор Малой Мощности", "Systems & equipment"},
        {"AZS", "АЗС", "Automatic Reactor Period Protection", "Аварийная защита по скорости", "Systems & equipment"},
        {"AZM", "АЗМ", "Automatic Reactor Power Protection in the Operating Range", "Аварийная Защита по уровню Мощности", "Systems & equipment"},
        {"CR-O", "БЩУ-О", "Main Control Room", "Блочный Щит Управления Оперативный", "Systems & equipment"},
        {"ECCS / SAOR", "САОР", "Emergency Core Cooling System", "Система Аварийного Охлаждения Реактора", "Systems & equipment"},
        {"MCP", "ГЦН", "Main Circulation Pump", "Главный Циркуляционный Насос", "Systems & equipment"},
        {"MTK", "МТК", "Mnemonic Control Table / Cartogram", "МнемоТабло Контроля", "Systems & equipment"},
        {"MFCC", "КМПЦ", "Multiple Forced Circulation Circuit", "Контур Многократной Принудительной Циркуляции", "Systems & equipment"},
        {"SS", "БС", "Steam Separators", "Барабан-Сепаратор", "Systems & equipment"},
        {"TG", "ТГ", "TurboGenerator", "ТурбоГенератор", "Systems & equipment"},
        {"MW / MWt / MWe", "МВт / МВт(т) / МВт(э)", "Megawatt / Thermal / Electrical", "МегаВатт / Термальный / Электрика", "Units"},
        {"NSB", "НСБ", "Block Shift Supervisor", "Начальник Смены Блока", "Staff titles"},
        {"SIUR", "СИУР", "Senior Reactor Control Engineer", "Старший Инженер Управления Реактором", "Staff titles"},
        {"SIUB", "СИУБ", "Senior Block Control Engineer", "Старший Инженер Управления Блоком", "Staff titles"},
        {"SIUT", "СИУТ", "Senior Turbine Control Engineer", "Старший Инженер Управления Турбинами", "Staff titles"}
    };

    public PainelGlossario() {
        super(new BorderLayout(0, 12));
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(20, 24, 16, 24));

        JPanel topo = new JPanel(new BorderLayout(10, 0));
        topo.setOpaque(false);
        topo.add(pesquisa, BorderLayout.CENTER);
        topo.add(btnAtualizar, BorderLayout.EAST);

        JPanel cabecalho = new JPanel();
        cabecalho.setOpaque(false);
        cabecalho.setLayout(new BoxLayout(cabecalho, BoxLayout.Y_AXIS));
        for (JComponent c : new JComponent[]{topo, chips, estado}) {
            c.setAlignmentX(LEFT_ALIGNMENT);
            cabecalho.add(c);
            cabecalho.add(Box.createVerticalStrut(10));
        }
        chips.setOpaque(false);
        add(cabecalho, BorderLayout.NORTH);

        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        add(scroll, BorderLayout.CENTER);
        add(rodape, BorderLayout.SOUTH);

        pesquisa.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { desenharLista(); }
            @Override public void removeUpdate(DocumentEvent e) { desenharLista(); }
            @Override public void changedUpdate(DocumentEvent e) { desenharLista(); }
        });
        pesquisa.addActionListener(e -> desenharLista());
        btnAtualizar.addActionListener(e -> atualizar());

        carregarGuardado();
    }

    // ---------- textos e estilo (chamados pela janela principal) ----------
    public void setTextos(Map<String, String> textos) {
        this.t = textos;
        btnAtualizar.setText(tx("glossRefresh"));
        btnAtualizar.setToolTipText(tx("glossRefreshTip"));
        rodape.setText(tx("glossSite"));
        dica = tx("glossSearch") + "…";
        pesquisa.repaint();
        desenharChips();
        desenharEstado();
        desenharLista();
    }

    public void aplicarEstilo(PainelCalculadora.Estilo e) {
        this.est = e;
        Font normal = new Font(e.fonte, Font.PLAIN, e.tamanho), negrito = new Font(e.fonte, Font.BOLD, e.tamanho);
        pesquisa.setFont(normal);
        pesquisa.setBackground(e.campo);
        pesquisa.setForeground(e.texto);
        pesquisa.setCaretColor(e.texto);
        pesquisa.borda = e.campoBorda;
        pesquisa.foco = e.destaque;
        pesquisa.setSelectionColor(e.destaque);
        pesquisa.setSelectedTextColor(e.destaqueTexto);
        btnAtualizar.setFont(negrito);
        btnAtualizar.setBackground(e.campo);
        btnAtualizar.setForeground(e.texto);
        Font pequena = new Font(e.fonte, Font.PLAIN, Math.max(12, e.tamanho - 3));
        estado.setFont(pequena);
        rodape.setFont(pequena);
        estado.setForeground(suave());
        rodape.setForeground(suave());
        scroll.getVerticalScrollBar().setBackground(e.fundo);
        desenharChips();
        desenharLista();
        repaint();
    }

    private String tx(String k) {
        String v = t.get(k);
        return v != null ? v : k;
    }

    private Color suave() {
        return PainelCalculadora.misturar(est.texto, est.cartao, 0.4f);
    }

    // texto de pesquisa sem acentos nem maiúsculas ("reator" encontra "Reátor")
    private static String simples(String s) {
        if (s == null) return "";
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase();
    }

    // ---------- dados ----------
    private void carregarGuardado() {
        termos = Database.getGlossario();
        atualizadoEm = Database.glossarioAtualizadoEm();
        daReserva = termos.isEmpty();
        if (daReserva) {
            termos = new ArrayList<>();
            for (String[] r : RESERVA) termos.add(r.clone());
        }
        if (categoria != null && termos.stream().noneMatch(x -> categoria.equals(x[4]))) categoria = null;
    }

    public boolean aAtualizar() { return aAtualizar; }

    // vai buscar o glossário ao site e guarda-o (em segundo plano); sem internet fica a cópia guardada
    public void atualizar() {
        if (aAtualizar) return;
        aAtualizar = true;
        btnAtualizar.setEnabled(false);
        desenharEstado();
        new SwingWorker<Boolean, Void>() {
            @Override
            protected Boolean doInBackground() throws Exception {
                Map<String, String> cats = new java.util.HashMap<>();
                for (Map<String, Object> c : Nuvem.lerColecao("categorias")) cats.put(Nuvem.texto(c, "_id"), Nuvem.texto(c, "nome"));
                List<String[]> novos = new ArrayList<>();
                for (Map<String, Object> g : Nuvem.lerColecao("glossario")) {
                    String termo = Nuvem.texto(g, "termo").trim();
                    if (termo.isEmpty()) continue;
                    Object cid = g.get("categoriaId");
                    novos.add(new String[]{Nuvem.texto(g, "_id"), termo, Nuvem.texto(g, "cirilico"), Nuvem.texto(g, "descricao"),
                            Nuvem.texto(g, "original"), cid == null ? "" : cats.getOrDefault(String.valueOf(cid), "")});
                }
                // o site ainda sem siglas: não apaga a cópia que existir
                return !novos.isEmpty() && Database.guardarGlossario(novos);
            }

            @Override
            protected void done() {
                try {
                    get();
                    semLigacao = false;
                } catch (Exception ex) {
                    semLigacao = true;
                    System.out.println("Glossário sem ligação: " + ex.getMessage());
                }
                aAtualizar = false;
                btnAtualizar.setEnabled(true);
                carregarGuardado();
                desenharChips();
                desenharEstado();
                desenharLista();
            }
        }.execute();
    }

    // ---------- ecrã ----------
    private void desenharChips() {
        chips.removeAll();
        Set<String> cats = new LinkedHashSet<>();
        for (String[] x : termos) if (x[4] != null && !x[4].isBlank()) cats.add(x[4]);
        if (cats.isEmpty()) { chips.setVisible(false); chips.revalidate(); return; }
        chips.setVisible(true);
        List<String> nomes = new ArrayList<>(cats);
        nomes.sort(String.CASE_INSENSITIVE_ORDER);
        nomes.add(0, null);
        for (String c : nomes) {
            PainelCalculadora.Botao b = new PainelCalculadora.Botao(true);
            b.setText(c == null ? tx("glossAll") : c);
            boolean ativo = c == null ? categoria == null : c.equals(categoria);
            b.setFont(new Font(est.fonte, Font.BOLD, Math.max(12, est.tamanho - 2)));
            b.setBorder(BorderFactory.createEmptyBorder(5, 12, 5, 12));
            if (est.destaque != null) {
                b.setBackground(ativo ? est.destaque : est.campo);
                b.setForeground(ativo ? est.destaqueTexto : est.texto);
            }
            b.addActionListener(e -> { categoria = c; desenharChips(); desenharLista(); });
            chips.add(b);
        }
        chips.revalidate();
        chips.repaint();
    }

    private void desenharEstado() {
        String txt;
        if (aAtualizar) txt = tx("glossLoading");
        else if (daReserva) txt = tx(semLigacao ? "glossNeverOffline" : "glossNever");
        else if (semLigacao) txt = tx("glossOffline").replace("{0}", data(atualizadoEm));
        else txt = tx("glossUpdated").replace("{0}", data(atualizadoEm));
        estado.setText(txt + "  ·  " + tx("glossCount").replace("{0}", String.valueOf(termos.size())));
    }

    // "2026-11-23 21:40:00" -> "23/11/2026 21:40"
    private static String data(String s) {
        if (s == null || s.length() < 16) return "—";
        return s.substring(8, 10) + "/" + s.substring(5, 7) + "/" + s.substring(0, 4) + " " + s.substring(11, 16);
    }

    private void desenharLista() {
        lista.removeAll();
        String q = simples(pesquisa.getText().trim());
        int n = 0;
        for (String[] x : termos) {
            if (categoria != null && !categoria.equals(x[4])) continue;
            if (!q.isEmpty() && !(simples(x[0]).contains(q) || simples(x[1]).contains(q)
                    || simples(x[2]).contains(q) || simples(x[3]).contains(q))) continue;
            lista.add(new Item(x));
            lista.add(Box.createVerticalStrut(8));
            n++;
        }
        if (n == 0) {
            JLabel vazio = new JLabel(tx("glossEmpty"), SwingConstants.CENTER);
            vazio.setFont(new Font(est.fonte, Font.PLAIN, est.tamanho));
            vazio.setForeground(suave());
            vazio.setAlignmentX(LEFT_ALIGNMENT);
            vazio.setBorder(BorderFactory.createEmptyBorder(30, 0, 0, 0));
            lista.add(vazio);
        }
        lista.revalidate();
        lista.repaint();
        SwingUtilities.invokeLater(() -> scroll.getVerticalScrollBar().setValue(0));
    }

    // lista que acompanha a largura da janela (para o texto passar à linha seguinte)
    private static class Lista extends JPanel implements Scrollable {
        Lista() {
            setOpaque(false);
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        }
        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 18; }
        @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return r.height - 40; }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }

    // cartão de uma sigla: sigla + cirílico, significado, termo original e categoria
    private class Item extends JPanel {
        Item(String[] x) {
            super(new BorderLayout(0, 4));
            setOpaque(false);
            setAlignmentX(LEFT_ALIGNMENT);
            setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));

            JPanel linha = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
            linha.setOpaque(false);
            JLabel sigla = new JLabel(x[0]);
            sigla.setFont(new Font(est.fonte, Font.BOLD, est.tamanho + 3));
            sigla.setForeground(est.destaque != null ? est.destaque : Color.BLUE);
            linha.add(sigla);
            if (x[1] != null && !x[1].isBlank()) {
                JLabel cir = new JLabel("   " + x[1]);
                cir.setFont(fonteCom(x[1], Font.PLAIN, est.tamanho));
                cir.setForeground(suave());
                linha.add(cir);
            }
            JPanel topo = new JPanel(new BorderLayout());
            topo.setOpaque(false);
            topo.add(linha, BorderLayout.CENTER);
            if (x[4] != null && !x[4].isBlank()) {
                JLabel cat = new JLabel(x[4]);
                cat.setFont(new Font(est.fonte, Font.PLAIN, Math.max(11, est.tamanho - 4)));
                cat.setForeground(suave());
                topo.add(cat, BorderLayout.EAST);
            }
            add(topo, BorderLayout.NORTH);

            JPanel corpo = new JPanel();
            corpo.setOpaque(false);
            corpo.setLayout(new BoxLayout(corpo, BoxLayout.Y_AXIS));
            corpo.add(texto(x[2], Font.PLAIN, est.texto));
            if (x[3] != null && !x[3].isBlank()) corpo.add(texto(x[3], Font.ITALIC, suave()));
            add(corpo, BorderLayout.CENTER);
        }

        private JTextArea texto(String s, int estilo, Color cor) {
            JTextArea a = new JTextArea(s == null ? "" : s);
            a.setLineWrap(true);
            a.setWrapStyleWord(true);
            a.setEditable(false);
            a.setFocusable(false);
            a.setOpaque(false);
            a.setBorder(BorderFactory.createEmptyBorder(2, 0, 0, 0));
            a.setFont(fonteCom(a.getText(), estilo, estilo == Font.ITALIC ? Math.max(12, est.tamanho - 2) : est.tamanho));
            a.setForeground(cor);
            a.setAlignmentX(LEFT_ALIGNMENT);
            return a;
        }

        @Override
        public Dimension getMaximumSize() {
            return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(est.borda != null ? est.borda : Color.GRAY);
            g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 16, 16));
            g2.setColor(est.cartao != null ? est.cartao : Color.WHITE);
            g2.fill(new RoundRectangle2D.Float(1, 1, getWidth() - 2, getHeight() - 2, 15, 15));
            g2.dispose();
        }
    }

    // a fonte escolhida, ou "Dialog" se ela não tiver os caracteres (ex.: cirílico)
    private Font fonteCom(String s, int estilo, int tamanho) {
        Font f = new Font(est.fonte, estilo, tamanho);
        return s == null || f.canDisplayUpTo(s) == -1 ? f : new Font("Dialog", estilo, tamanho);
    }
}
